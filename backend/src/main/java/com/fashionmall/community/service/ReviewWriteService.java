package com.fashionmall.community.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import com.fashionmall.benefit.service.CouponIssueService;
import com.fashionmall.benefit.service.PointService;
import com.fashionmall.member.mapper.MemberInfoMapper;
import com.fashionmall.common.photo.DemoPhotos;
import com.fashionmall.common.upload.ReviewPhotoStore;
import com.fashionmall.community.domain.ProductReview;
import com.fashionmall.community.domain.ProductReviewImage;
import com.fashionmall.community.dto.ReviewRows;
import com.fashionmall.community.dto.ReviewWriteRequest;
import com.fashionmall.community.dto.ReviewWriteView;
import com.fashionmall.community.mapper.ReviewWriteMapper;
import com.fashionmall.member.domain.MemberBody;
import com.fashionmall.member.mapper.MemberMapper;
import com.fashionmall.order.service.MyOrderService;

/**
 * 리뷰 쓰기·고치기·지우기 (회원 본인).
 * <ul>
 * <li>구매 확정한 주문 상세 1줄에 리뷰 1개, 배송 완료 후 90일까지. 지운 리뷰는 다시 쓸 수 없음(주문 상세마다 리뷰 행이 하나라)
 * <li>별점 1~5, 내용 20~2,000자, 사이즈 평가는 의류·신발, 발볼 평가는 신발만(그 밖의 품목은 받지 않음), 사진 최대 5장
 * <li>작성 당시 회원 체형을 복사해 저장(회원 체형이 바뀌어도 리뷰는 그대로), 체형 공개 기본값은 회원 체형의 리뷰 공개 기본 여부
 * <li>상품 집계(리뷰 수·별점 합계·평균·사이즈 평가 수)를 리뷰와 같은 트랜잭션에서 ± (게시 상태 리뷰만 집계)
 * <li>사진 파일은 DB보다 먼저 저장하고, 트랜잭션이 롤백되면 지움. 고칠 때 뺀 사진 파일은 커밋 뒤에 지움
 * </ul>
 */
@Service
public class ReviewWriteService {

	public static final int DAYS = 90;
	public static final int MAX_IMAGES = 5;
	public static final int MIN_CONTENT = 20;
	public static final int MAX_CONTENT = 2000;
	static final Map<String, String> SIZE_FIT = new LinkedHashMap<>();
	static final Map<String, String> WIDTH_FIT = new LinkedHashMap<>();
	static {
		SIZE_FIT.put("SMALL", "작아요");
		SIZE_FIT.put("TRUE_TO_SIZE", "정사이즈");
		SIZE_FIT.put("LARGE", "커요");
		WIDTH_FIT.put("NARROW", "발볼 좁아요");
		WIDTH_FIT.put("NORMAL", "발볼 보통이에요");
		WIDTH_FIT.put("WIDE", "발볼 넓어요");
	}

	private final ReviewWriteMapper mapper;
	private final MemberMapper memberMapper;
	private final MyOrderService myOrderService;
	private final ReviewPhotoStore store;
	private final DemoPhotos photos;
	private final Clock clock;
	private final MemberInfoMapper infoMapper;
	private final PointService pointService;
	private final CouponIssueService couponService;
	private final int textPoint;
	private final int photoPoint;

	public ReviewWriteService(ReviewWriteMapper mapper, MemberMapper memberMapper, MyOrderService myOrderService, ReviewPhotoStore store,
			DemoPhotos photos, Clock clock, MemberInfoMapper infoMapper, PointService pointService, CouponIssueService couponService,
			@Value("${fashionmall.review.text-point:0}") int textPoint, @Value("${fashionmall.review.photo-point:0}") int photoPoint) {
		this.mapper = mapper;
		this.memberMapper = memberMapper;
		this.myOrderService = myOrderService;
		this.store = store;
		this.photos = photos;
		this.clock = clock;
		this.infoMapper = infoMapper;
		this.pointService = pointService;
		this.couponService = couponService;
		this.textPoint = textPoint;
		this.photoPoint = photoPoint;
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock).withNano(0);
	}

	// ---------------------------------------------------------------- 화면

	/** 쓰기 화면 (이미 쓴 게시 리뷰면 고치기 화면) */
	@Transactional(readOnly = true)
	public ReviewWriteView.Form form(String memberId, String orderNo, int itemNo) {
		ReviewRows.Target t = own(memberId, orderNo, itemNo);
		ReviewWriteView.Current current = null;
		if (t.getReviewStatus() != null) {
			ProductReview r = mapper.findReview(orderNo, itemNo);
			requireEditable(r);
			current = new ReviewWriteView.Current(r.getRating(), r.getContent(), r.getSizeFitType(), r.getWidthFitType(),
					"Y".equals(r.getIsBodyPublic()), mapper.findImages(orderNo, itemNo).stream()
							.map(i -> new ReviewWriteView.Image(i.getImageNo(), imageUrl(i.getImageUrl(), t.getProductCode(), i.getImageNo())))
							.toList());
		} else {
			requireWritable(t);
		}
		MemberBody body = memberMapper.findBody(memberId);
		boolean askSize = askSize(t);
		return new ReviewWriteView.Form(myOrderService.summary(memberId), item(t), deadline(t), askSize ? codes(SIZE_FIT) : List.of(),
				askWidth(t) ? codes(WIDTH_FIT) : List.of(), bodyText(body), body == null || !"N".equals(body.getIsReviewPublic()), MAX_IMAGES,
				MIN_CONTENT, MAX_CONTENT, textPoint, photoPoint, current);
	}

	/** 내 리뷰: 쓸 수 있는 리뷰(기한 안) + 내가 쓴 리뷰 */
	@Transactional(readOnly = true)
	public ReviewWriteView.Mine mine(String memberId) {
		LocalDateTime now = now();
		List<ReviewWriteView.Writable> writable = mapper.findUnreviewed(memberId).stream()
				.filter(t -> t.deliveredOrConfirmed() != null && !now.toLocalDate().isAfter(deadline(t)))
				.map(t -> new ReviewWriteView.Writable(item(t), deadline(t))).toList();
		Map<String, ReviewRows.Target> targets = new HashMap<>();
		mapper.findTargetsOfMine(memberId).forEach(t -> targets.put(key(t.getOrderNo(), t.getItemNo()), t));
		Map<String, List<ProductReviewImage>> images = mapper.findImagesOfMine(memberId).stream()
				.collect(Collectors.groupingBy(i -> key(i.getOrderNo(), i.getItemNo())));
		List<ReviewWriteView.Written> written = new ArrayList<>();
		for (ProductReview r : mapper.findMine(memberId)) {
			ReviewRows.Target t = targets.get(key(r.getOrderNo(), r.getItemNo()));
			if (t == null) {
				continue;
			}
			List<String> urls = images.getOrDefault(key(r.getOrderNo(), r.getItemNo()), List.of()).stream()
					.map(i -> imageUrl(i.getImageUrl(), r.getProductCode(), i.getImageNo())).toList();
			written.add(new ReviewWriteView.Written(item(t), r.getRating(), r.getContent(),
					r.getSizeFitType() == null ? null : SIZE_FIT.get(r.getSizeFitType()),
					r.getWidthFitType() == null ? null : WIDTH_FIT.get(r.getWidthFitType()), snapshotText(r), "Y".equals(r.getIsBodyPublic()),
					urls, r.getHelpfulCount() == null ? 0 : r.getHelpfulCount(), r.getStatus(),
					"HIDDEN".equals(r.getStatus()) ? "숨김(운영자)" : "게시 중", r.getHideReason(), r.getCreatedAt(),
					memberId.equals(r.getUpdatedBy()) && r.getUpdatedAt() != null && r.getCreatedAt() != null
							&& r.getUpdatedAt().isAfter(r.getCreatedAt()))); // 운영자의 숨김·다시 게시는 고침이 아님
		}
		return new ReviewWriteView.Mine(myOrderService.summary(memberId), writable, written);
	}

	// ---------------------------------------------------------------- 쓰기·고치기·지우기

	@Transactional
	public ReviewWriteView.Saved write(String memberId, ReviewWriteRequest req, List<MultipartFile> files) {
		if (req == null || req.orderNo() == null || req.itemNo() == null) {
			throw new ReviewWriteException("리뷰를 쓸 상품을 찾을 수 없습니다.");
		}
		ReviewRows.Target t = own(memberId, req.orderNo(), req.itemNo());
		requireWritable(t);
		Fields f = fields(t, req);
		List<MultipartFile> uploads = uploads(files);
		if (uploads.size() > MAX_IMAGES) {
			throw new ReviewWriteException("사진은 " + MAX_IMAGES + "장까지 올릴 수 있습니다.");
		}
		LocalDateTime now = now();
		MemberBody body = memberMapper.findBody(memberId);
		List<String> urls = save(uploads, now);
		infoMapper.lockAccount(memberId); // 리뷰 쿠폰·포인트를 한 회원씩 차례로

		ProductReview r = new ProductReview();
		r.setOrderNo(t.getOrderNo());
		r.setItemNo(t.getItemNo());
		r.setMemberId(memberId);
		r.setProductCode(t.getProductCode());
		r.setRating(f.rating);
		r.setContent(f.content);
		r.setSizeFitType(f.sizeFit);
		r.setWidthFitType(f.widthFit);
		boolean hasBody = body != null && (body.getHeightCm() != null || body.getWeightKg() != null || body.getTopSize() != null
				|| body.getBottomSize() != null || body.getShoeSizeMm() != null);
		if (hasBody) {
			r.setHeightCm(body.getHeightCm());
			r.setWeightKg(body.getWeightKg());
			r.setTopSize(body.getTopSize());
			r.setBottomSize(body.getBottomSize());
			r.setShoeSizeMm(body.getShoeSizeMm());
		}
		r.setIsBodyPublic(hasBody && f.bodyPublic ? "Y" : "N");
		r.setIsPhotoReview(urls.isEmpty() ? "N" : "Y");
		r.setCreatedBy(memberId);
		r.setUpdatedBy(memberId);
		r.setCreatedAt(now);
		try {
			mapper.insertReview(r);
		} catch (DuplicateKeyException e) {
			throw new ReviewWriteException("이미 리뷰를 쓴 상품입니다.");
		}
		for (int k = 0; k < urls.size(); k++) {
			mapper.insertImage(image(t.getOrderNo(), t.getItemNo(), urls.get(k), k, memberId));
		}
		mapper.addStat(t.getProductCode(), 1, f.rating, fit(f.sizeFit, "SMALL"), fit(f.sizeFit, "TRUE_TO_SIZE"), fit(f.sizeFit, "LARGE"),
				memberId);
		int coupons = couponService.issueAuto(memberId, CouponIssueService.AUTO_REVIEW, null, now);
		int point = urls.isEmpty() ? textPoint : photoPoint;
		pointService.earnReview(memberId, point, t.getOrderNo(), t.getItemNo(), urls.isEmpty() ? null : "포토 리뷰", now);
		return new ReviewWriteView.Saved(t.getOrderNo(), t.getItemNo(), t.getProductCode(), point, coupons);
	}

	@Transactional
	public ReviewWriteView.Saved edit(String memberId, String orderNo, int itemNo, ReviewWriteRequest req, List<MultipartFile> files) {
		ReviewRows.Target t = own(memberId, orderNo, itemNo);
		ProductReview r = mapper.lockReview(orderNo, itemNo);
		requireEditable(r);
		Fields f = fields(t, req);
		List<ProductReviewImage> before = mapper.findImages(orderNo, itemNo);
		Map<Integer, ProductReviewImage> byNo = new LinkedHashMap<>();
		before.forEach(i -> byNo.put(i.getImageNo(), i));
		List<Integer> keep = new ArrayList<>();
		for (Integer n : req.keepImages() == null ? List.<Integer>of() : req.keepImages()) {
			if (n == null || !byNo.containsKey(n)) {
				throw new ReviewWriteException("남길 사진을 찾을 수 없습니다. 화면을 새로 고쳐 주세요.");
			}
			if (!keep.contains(n)) {
				keep.add(n);
			}
		}
		List<MultipartFile> uploads = uploads(files);
		if (keep.size() + uploads.size() > MAX_IMAGES) {
			throw new ReviewWriteException("사진은 " + MAX_IMAGES + "장까지 올릴 수 있습니다.");
		}
		LocalDateTime now = now();
		List<String> urls = save(uploads, now);

		List<String> removed = new ArrayList<>();
		for (ProductReviewImage i : before) {
			if (!keep.contains(i.getImageNo())) {
				mapper.deleteImage(orderNo, itemNo, i.getImageNo());
				removed.add(i.getImageUrl());
			}
		}
		for (int k = 0; k < keep.size(); k++) {
			mapper.updateImageOrder(orderNo, itemNo, keep.get(k), k, memberId);
		}
		for (int k = 0; k < urls.size(); k++) {
			mapper.insertImage(image(orderNo, itemNo, urls.get(k), keep.size() + k, memberId));
		}
		afterCommit(() -> removed.forEach(store::delete));

		boolean hasBody = r.getHeightCm() != null || r.getWeightKg() != null || r.getTopSize() != null || r.getBottomSize() != null
				|| r.getShoeSizeMm() != null;
		int oldRating = r.getRating();
		String oldFit = r.getSizeFitType();
		r.setRating(f.rating);
		r.setContent(f.content);
		r.setSizeFitType(f.sizeFit);
		r.setWidthFitType(f.widthFit);
		r.setIsBodyPublic(hasBody && f.bodyPublic ? "Y" : "N");
		r.setIsPhotoReview(keep.size() + urls.size() > 0 ? "Y" : "N");
		r.setUpdatedBy(memberId);
		r.setUpdatedAt(now);
		mapper.updateReview(r);
		mapper.addStat(t.getProductCode(), 0, f.rating - oldRating, fit(f.sizeFit, "SMALL") - fit(oldFit, "SMALL"),
				fit(f.sizeFit, "TRUE_TO_SIZE") - fit(oldFit, "TRUE_TO_SIZE"), fit(f.sizeFit, "LARGE") - fit(oldFit, "LARGE"), memberId);
		return new ReviewWriteView.Saved(orderNo, itemNo, t.getProductCode(), 0, 0);
	}

	/** 지우기 (다시 쓸 수 없음). 게시 중이던 리뷰면 상품 집계에서 빼고, 이 리뷰로 적립한 포인트를 회수 */
	@Transactional
	public void delete(String memberId, String orderNo, int itemNo) {
		ReviewRows.Target t = own(memberId, orderNo, itemNo);
		ProductReview r = mapper.lockReview(orderNo, itemNo);
		if (r == null || "DELETED".equals(r.getStatus())) {
			throw new ReviewNotFoundException();
		}
		mapper.markDeleted(orderNo, itemNo, now(), memberId);
		pointService.cancelReview(memberId, orderNo, itemNo, now());
		if ("ACTIVE".equals(r.getStatus())) {
			String fit = r.getSizeFitType();
			mapper.addStat(t.getProductCode(), -1, -r.getRating(), -fit(fit, "SMALL"), -fit(fit, "TRUE_TO_SIZE"), -fit(fit, "LARGE"),
					memberId);
		}
	}

	/** 사진 보기: 게시 중인 리뷰의 사진이거나 내 리뷰 사진 */
	@Transactional(readOnly = true)
	public boolean canView(String imageUrl, String memberId) {
		ReviewRows.ImageOwner o = mapper.findImageOwner(imageUrl);
		return o != null && ("ACTIVE".equals(o.status()) || (memberId != null && memberId.equals(o.memberId()) && !"DELETED".equals(o.status())));
	}

	// ---------------------------------------------------------------- 검사

	private record Fields(int rating, String content, String sizeFit, String widthFit, boolean bodyPublic) {
	}

	private static Fields fields(ReviewRows.Target t, ReviewWriteRequest req) {
		if (req == null || req.rating() == null || req.rating() < 1 || req.rating() > 5) {
			throw new ReviewWriteException("별점을 골라 주세요.");
		}
		String content = req.content() == null ? "" : req.content().strip();
		if (content.codePointCount(0, content.length()) < MIN_CONTENT) {
			throw new ReviewWriteException("리뷰 내용을 " + MIN_CONTENT + "자 이상 써 주세요.");
		}
		if (content.codePointCount(0, content.length()) > MAX_CONTENT) {
			throw new ReviewWriteException("리뷰 내용은 " + String.format("%,d", MAX_CONTENT) + "자까지 쓸 수 있습니다.");
		}
		String size = null;
		if (askSize(t)) {
			if (req.sizeFitType() == null || !SIZE_FIT.containsKey(req.sizeFitType())) {
				throw new ReviewWriteException("사이즈는 어땠는지 골라 주세요.");
			}
			size = req.sizeFitType();
		}
		String width = null;
		if (askWidth(t)) {
			if (req.widthFitType() == null || !WIDTH_FIT.containsKey(req.widthFitType())) {
				throw new ReviewWriteException("발볼은 어땠는지 골라 주세요.");
			}
			width = req.widthFitType();
		}
		return new Fields(req.rating(), content, size, width, !Boolean.FALSE.equals(req.bodyPublic()));
	}

	private ReviewRows.Target own(String memberId, String orderNo, int itemNo) {
		ReviewRows.Target t = orderNo == null ? null : mapper.findTarget(orderNo, itemNo);
		if (t == null || memberId == null || !memberId.equals(t.getMemberId())) {
			throw new ReviewNotFoundException();
		}
		return t;
	}

	private void requireWritable(ReviewRows.Target t) {
		if (t.getReviewStatus() != null) {
			throw new ReviewWriteException("DELETED".equals(t.getReviewStatus()) ? "지운 리뷰는 다시 쓸 수 없습니다." : "이미 리뷰를 쓴 상품입니다.");
		}
		if (!"CONFIRMED".equals(t.getStatus())) {
			throw new ReviewWriteException("구매 확정한 상품만 리뷰를 쓸 수 있습니다.");
		}
		if (t.deliveredOrConfirmed() == null || LocalDate.now(clock).isAfter(deadline(t))) {
			throw new ReviewWriteException("리뷰는 배송 완료 후 " + DAYS + "일까지 쓸 수 있습니다.");
		}
	}

	private static void requireEditable(ProductReview r) {
		if (r == null || "DELETED".equals(r.getStatus())) {
			throw new ReviewNotFoundException();
		}
		if ("HIDDEN".equals(r.getStatus())) {
			throw new ReviewWriteException("운영자가 숨긴 리뷰는 고칠 수 없습니다. 지우고 다시 쓸 수도 없습니다.");
		}
	}

	private static boolean askSize(ReviewRows.Target t) {
		return "CLOTHING".equals(t.getItemType()) || "SHOES".equals(t.getItemType());
	}

	private static boolean askWidth(ReviewRows.Target t) {
		return "SHOES".equals(t.getItemType());
	}

	private static LocalDate deadline(ReviewRows.Target t) {
		LocalDateTime from = t.deliveredOrConfirmed();
		return from == null ? null : from.toLocalDate().plusDays(DAYS);
	}

	// ---------------------------------------------------------------- 사진

	private static List<MultipartFile> uploads(List<MultipartFile> files) {
		return files == null ? List.of() : files.stream().filter(f -> f != null && !f.isEmpty()).toList();
	}

	/** 사진 저장 (실패하면 앞서 저장한 사진도 지움), 트랜잭션이 롤백되면 지움 */
	private List<String> save(List<MultipartFile> uploads, LocalDateTime now) {
		List<String> urls = new ArrayList<>();
		try {
			for (MultipartFile f : uploads) {
				urls.add(store.save(f, YearMonth.from(now)));
			}
		} catch (RuntimeException e) {
			urls.forEach(store::delete);
			throw e;
		}
		if (!urls.isEmpty() && TransactionSynchronizationManager.isSynchronizationActive()) {
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void afterCompletion(int status) {
					if (status != STATUS_COMMITTED) {
						urls.forEach(store::delete);
					}
				}
			});
		}
		return urls;
	}

	private static void afterCommit(Runnable r) {
		if (TransactionSynchronizationManager.isSynchronizationActive()) {
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void afterCommit() {
					r.run();
				}
			});
		}
	}

	private static ProductReviewImage image(String orderNo, int itemNo, String url, int sort, String actor) {
		ProductReviewImage i = new ProductReviewImage();
		i.setOrderNo(orderNo);
		i.setItemNo(itemNo);
		i.setImageUrl(url);
		i.setSortOrder(sort);
		i.setCreatedBy(actor);
		i.setUpdatedBy(actor);
		return i;
	}

	/** 저장된 주소: 올린 사진이면 그대로, 기초 데이터의 가짜 주소면 예시 사진 */
	String imageUrl(String stored, String productCode, int k) {
		return stored != null && stored.startsWith(ReviewPhotoStore.URL_PREFIX) ? stored : photos.review(productCode, k, 240, 240);
	}

	// ---------------------------------------------------------------- 표시

	private ReviewWriteView.Item item(ReviewRows.Target t) {
		long unit = t.getSalePrice() + t.getExtraPrice();
		return new ReviewWriteView.Item(t.getOrderNo(), t.getItemNo(), t.getBrandNameEn(), t.getProductCode(), t.getProductName(),
				t.getBrandColorName() + " / " + t.getSizeLabel(), t.getQuantity(), (t.getListPrice() + t.getExtraPrice()) * t.getQuantity(),
				unit * t.getQuantity(), photos.product(t.getProductCode(), 0, 180, 240));
	}

	private static List<ReviewWriteView.Code> codes(Map<String, String> m) {
		return m.entrySet().stream().map(e -> new ReviewWriteView.Code(e.getKey(), e.getValue())).toList();
	}

	static String bodyText(MemberBody b) {
		if (b == null) {
			return null;
		}
		String s = body(b.getHeightCm(), b.getWeightKg(), b.getTopSize(), b.getBottomSize(), b.getShoeSizeMm());
		return s.isEmpty() ? null : s;
	}

	private static String snapshotText(ProductReview r) {
		String s = body(r.getHeightCm(), r.getWeightKg(), r.getTopSize(), r.getBottomSize(), r.getShoeSizeMm());
		return s.isEmpty() ? null : s;
	}

	private static String body(Integer h, Integer w, String top, String bottom, Integer shoe) {
		List<String> p = new ArrayList<>();
		if (h != null) {
			p.add(h + "cm");
		}
		if (w != null) {
			p.add(w + "kg");
		}
		if (top != null) {
			p.add("평소 상의 " + top);
		}
		if (bottom != null) {
			p.add("하의 " + bottom);
		}
		if (shoe != null) {
			p.add("신발 " + shoe + "mm");
		}
		return String.join(" · ", p);
	}

	private static int fit(String value, String code) {
		return code.equals(value) ? 1 : 0;
	}

	private static String key(String orderNo, int itemNo) {
		return orderNo + "-" + itemNo;
	}

}
