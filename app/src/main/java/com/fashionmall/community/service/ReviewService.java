package com.fashionmall.community.service;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.common.crypto.PersonalDataCrypto;
import com.fashionmall.common.photo.DemoPhotos;
import com.fashionmall.community.domain.ProductReview;
import com.fashionmall.community.domain.ProductReviewImage;
import com.fashionmall.community.domain.ProductReviewReply;
import com.fashionmall.community.dto.HelpfulResult;
import com.fashionmall.community.dto.ReviewSection;
import com.fashionmall.community.dto.ReviewView;
import com.fashionmall.community.mapper.ReviewMapper;
import com.fashionmall.member.domain.MemberBody;
import com.fashionmall.member.mapper.MemberMapper;

/**
 * 상품 상세의 리뷰 영역과 리뷰 도움돼요. 거르기(포토 리뷰·나와 비슷한 체형)는 매퍼 SQL이 하고, 여기서는 화면 글자만 붙인다.
 * <p>
 * 화면에는 리뷰의 주문 번호를 보내지 않으므로, 도움돼요를 누를 리뷰는 리뷰 키(주문 번호·주문 상세 번호의 HMAC 앞 20자, 서버 비밀 키라
 * 화면에서 주문 번호를 알아낼 수 없음)로 가리킨다.
 */
@Service
public class ReviewService {

	public static final Map<String, String> SIZE_FIT = Map.of("SMALL", "작아요", "TRUE_TO_SIZE", "정사이즈", "LARGE", "커요");
	public static final Map<String, String> WIDTH_FIT = Map.of("NARROW", "발볼 좁아요", "NORMAL", "발볼 보통이에요", "WIDE", "발볼 넓어요");

	private final ReviewMapper reviewMapper;
	private final MemberMapper memberMapper;
	private final DemoPhotos photos;
	private final PersonalDataCrypto crypto;
	private final int range;

	public ReviewService(ReviewMapper reviewMapper, MemberMapper memberMapper, DemoPhotos photos,
			PersonalDataCrypto crypto, @Value("${fashionmall.review.similar-range:3}") int range) {
		this.reviewMapper = reviewMapper;
		this.memberMapper = memberMapper;
		this.photos = photos;
		this.crypto = crypto;
		this.range = range;
	}

	/**
	 * @param memberId 보는 회원 (비회원이면 null). 회원 체형에 키·몸무게가 있어야 비슷한 체형으로 거를 수 있다.
	 */
	@Transactional(readOnly = true)
	public ReviewSection section(String productCode, boolean photo, boolean similar, String memberId) {
		MemberBody me = memberId == null ? null : memberMapper.findBody(memberId);
		if (me != null && (me.getHeightCm() == null || me.getWeightKg() == null)) {
			me = null;
		}
		boolean bySimilar = similar && me != null;

		ReviewSection s = reviewMapper.countReviews(productCode, me, range);
		s.setMe(me);
		s.setRange(range);
		s.setPhoto(photo);
		s.setSimilar(bySimilar);

		List<ReviewView> reviews = reviewMapper.findReviews(productCode, photo, bySimilar, me, range);
		Map<String, List<ProductReviewImage>> images = reviewMapper.findImages(productCode).stream()
				.collect(Collectors.groupingBy(i -> key(i.getOrderNo(), i.getItemNo())));
		Map<String, ProductReviewReply> replies = reviewMapper.findReplies(productCode).stream()
				.collect(Collectors.toMap(r -> key(r.getOrderNo(), r.getItemNo()), Function.identity()));
		Set<String> helpful = memberId == null ? Set.of()
				: reviewMapper.findHelpfulKeys(productCode, memberId).stream().map(h -> key(h.getOrderNo(), h.getItemNo()))
						.collect(Collectors.toSet());
		int photoNo = 0;
		for (ReviewView v : reviews) {
			var r = v.getReview();
			String key = key(r.getOrderNo(), r.getItemNo());
			String id = r.getMemberId();
			v.setWriter(maskWriter(id));
			v.setReviewKey(reviewKey(key));
			v.setMine(id.equals(memberId));
			v.setHelpfulByMe(helpful.contains(key));
			if (!"Y".equals(r.getIsBodyPublic())) {
				// 체형 비공개: 작성 당시 체형 값은 화면으로 보내지 않음 (JSON이라 숨긴 칸도 브라우저에서 보이기 때문)
				r.setHeightCm(null);
				r.setWeightKg(null);
				r.setTopSize(null);
				r.setBottomSize(null);
				r.setShoeSizeMm(null);
			}
			v.setSizeFitLabel(r.getSizeFitType() == null ? null : SIZE_FIT.get(r.getSizeFitType()));
			v.setWidthFitLabel(r.getWidthFitType() == null ? null : WIDTH_FIT.get(r.getWidthFitType()));
			for (ProductReviewImage im : images.getOrDefault(key, List.of())) {
				// 고객이 올린 사진은 그대로, 기초 데이터는 저장된 주소가 가짜라 예시 사진
				String url = im.getImageUrl();
				v.getImageUrls().add(url != null && url.startsWith(com.fashionmall.common.upload.ReviewPhotoStore.URL_PREFIX) ? url
						: photos.review(productCode, photoNo++, 240, 240));
			}
			v.setReply(replies.get(key));
		}
		s.setReviews(reviews);
		return s;
	}

	// ---------------------------------------------------------------- 도움돼요

	/**
	 * 도움돼요 누름(true)·취소(false). 누를 때마다 뒤집지 않고 상태를 맞춘다(두 번 눌려도 수가 어긋나지 않음).
	 * 도움돼요 행과 리뷰의 도움돼요 수를 한 트랜잭션에서 바꾼다.
	 *
	 * @return 이 상품의 게시 리뷰가 아니면(키가 틀림·숨김·삭제) 빈 값
	 * @throws ReviewHelpfulException 내가 쓴 리뷰
	 */
	@Transactional
	public Optional<HelpfulResult> setHelpful(String memberId, String productCode, String reviewKey, boolean helpful) {
		ProductReview r = reviewMapper.findReviewKeys(productCode).stream()
				.filter(x -> reviewKey(key(x.getOrderNo(), x.getItemNo())).equals(reviewKey)).findFirst().orElse(null);
		if (r == null) {
			return Optional.empty();
		}
		if (r.getMemberId().equals(memberId)) {
			throw new ReviewHelpfulException("내가 쓴 리뷰에는 도움돼요를 누를 수 없습니다.");
		}
		String o = r.getOrderNo();
		int i = r.getItemNo();
		if (helpful) {
			try {
				reviewMapper.insertHelpful(o, i, memberId);
				reviewMapper.addHelpfulCount(o, i, 1);
			} catch (DuplicateKeyException alreadyPressed) {
				// 이미 누름: 그대로
			}
		} else if (reviewMapper.deleteHelpful(o, i, memberId) > 0) {
			reviewMapper.addHelpfulCount(o, i, -1);
		}
		return Optional.of(new HelpfulResult(helpful, reviewMapper.findHelpfulCount(o, i)));
	}

	private String reviewKey(String key) {
		return crypto.hmac("review:" + key).substring(0, 20);
	}

	/** 작성자 표시: 아이디 앞 3자 + *** */
	public static String maskWriter(String memberId) {
		return memberId.substring(0, Math.min(3, memberId.length())) + "***";
	}

	private static String key(String orderNo, Integer itemNo) {
		return orderNo + "-" + itemNo;
	}
}
