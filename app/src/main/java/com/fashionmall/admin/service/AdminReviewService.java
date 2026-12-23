package com.fashionmall.admin.service;

import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.admin.dto.AdminReviewView;
import com.fashionmall.admin.mapper.AdminReviewMapper;
import com.fashionmall.admin.web.AdminPrincipal;
import com.fashionmall.common.photo.DemoPhotos;
import com.fashionmall.common.upload.ReviewPhotoStore;
import com.fashionmall.community.domain.ProductReview;
import com.fashionmall.community.mapper.ReviewWriteMapper;

/**
 * 리뷰 숨김(욕설·광고·개인정보 노출 등)과 다시 게시. 숨기면 상품 상세와 별점 집계에서 바로 빠지고 작성자에게는 사유가 보인다.
 * 리뷰 이력 표가 없어 처리마다 접속 기록에 남긴다. 적립한 리뷰 포인트는 회수하지 않는다(작성자가 지울 때만 회수).
 */
@Service
public class AdminReviewService {

	private static final int PAGE_SIZE = 20;
	/** 운영자 화면에서 숨긴 리뷰의 사진도 볼 수 있게 따로 둔 주소 */
	public static final String PHOTO_URL = "/api/admin/reviews/photos/";

	private final AdminReviewMapper mapper;
	private final ReviewWriteMapper reviewMapper;
	private final AdminLoginService loginService;
	private final ReviewPhotoStore store;
	private final DemoPhotos photos;
	private final Clock clock;

	public AdminReviewService(AdminReviewMapper mapper, ReviewWriteMapper reviewMapper, AdminLoginService loginService, ReviewPhotoStore store,
			DemoPhotos photos, Clock clock) {
		this.mapper = mapper;
		this.reviewMapper = reviewMapper;
		this.loginService = loginService;
		this.store = store;
		this.photos = photos;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public AdminReviewView.Page reviews(AdminPrincipal me, String status, Integer rating, boolean photo, String q, int page) {
		String st = status != null && Set.of("ACTIVE", "HIDDEN").contains(status) ? status : null;
		Integer rt = rating != null && rating >= 1 && rating <= 5 ? rating : null;
		String query = q == null || q.isBlank() ? null : q.strip();
		int total = mapper.count(st, rt, photo, query);
		int pages = Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
		int p = Math.min(Math.max(page, 1), pages);
		boolean members = me.can("MEMBER_VIEW");
		return new AdminReviewView.Page(mapper.find(st, rt, photo, query, PAGE_SIZE, (p - 1) * PAGE_SIZE).stream().map(r -> item(r, members)).toList(),
				total, p, pages);
	}

	private AdminReviewView.Item item(AdminReviewView.Row r, boolean members) {
		List<String> urls = reviewMapper.findImages(r.orderNo(), r.itemNo()).stream()
				.map(i -> i.getImageUrl().startsWith(ReviewPhotoStore.URL_PREFIX) ? PHOTO_URL + i.getImageUrl().substring(ReviewPhotoStore.URL_PREFIX.length())
						: photos.review(r.productCode(), i.getImageNo(), 240, 240))
				.toList();
		boolean hidden = "HIDDEN".equals(r.status());
		return new AdminReviewView.Item(r.orderNo(), r.itemNo(), members ? r.memberId() : r.memberId().substring(0, 2) + "***",
				members ? r.memberId() : null, r.productCode(), r.productName(), r.brandNameEn(), r.brandColorName() + " / " + r.sizeLabel(), r.rating(),
				r.content(), urls, r.helpfulCount(), r.status(), r.hideReason(), r.hiddenAt(), hidden ? r.updatedBy() : null, r.createdAt(), r.reply());
	}

	/** @param reason 작성자에게 보임 */
	@Transactional
	public String hide(AdminPrincipal me, String orderNo, int itemNo, String reason) {
		String why = AdminAccountService.text(reason, 200, "숨김 사유");
		ProductReview r = lock(orderNo, itemNo);
		if (mapper.hide(orderNo, itemNo, why, LocalDateTime.now(clock).withNano(0), me.actor()) == 0) {
			throw new AdminException("이미 숨긴 리뷰입니다.");
		}
		stat(r, -1, me);
		loginService.logAccess(me, "UPDATE", r.getMemberId(), orderNo, "리뷰 숨김(상품 " + r.getProductCode() + "). 사유: " + why);
		return "리뷰를 숨겼습니다.";
	}

	@Transactional
	public String show(AdminPrincipal me, String orderNo, int itemNo, String reason) {
		String why = AdminAccountService.text(reason, 200, "다시 게시하는 사유");
		ProductReview r = lock(orderNo, itemNo);
		if (mapper.show(orderNo, itemNo, me.actor()) == 0) {
			throw new AdminException("이미 게시 중인 리뷰입니다.");
		}
		stat(r, 1, me);
		loginService.logAccess(me, "UPDATE", r.getMemberId(), orderNo, "리뷰 다시 게시(상품 " + r.getProductCode() + "). 사유: " + why);
		return "리뷰를 다시 게시했습니다.";
	}

	/** 숨긴 리뷰 포함, 작성자가 지운 리뷰의 사진은 볼 수 없음 */
	@Transactional(readOnly = true)
	public Optional<Path> photo(String folder, String name) {
		var owner = reviewMapper.findImageOwner(ReviewPhotoStore.URL_PREFIX + folder + "/" + name);
		return owner == null || "DELETED".equals(owner.status()) ? Optional.empty() : store.find(folder, name);
	}

	private ProductReview lock(String orderNo, int itemNo) {
		ProductReview r = reviewMapper.lockReview(orderNo, itemNo);
		if (r == null || "DELETED".equals(r.getStatus())) {
			throw new AdminException.NotFound();
		}
		return r;
	}

	/** 게시 중인 리뷰만 상품 집계에 들어감 */
	private void stat(ProductReview r, int sign, AdminPrincipal me) {
		String fit = r.getSizeFitType();
		reviewMapper.addStat(r.getProductCode(), sign, sign * r.getRating(), "SMALL".equals(fit) ? sign : 0, "TRUE_TO_SIZE".equals(fit) ? sign : 0,
				"LARGE".equals(fit) ? sign : 0, me.actor());
	}
}
