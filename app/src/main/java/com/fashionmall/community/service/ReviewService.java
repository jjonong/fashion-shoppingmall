package com.fashionmall.community.service;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.common.photo.DemoPhotos;
import com.fashionmall.community.domain.ProductReviewImage;
import com.fashionmall.community.domain.ProductReviewReply;
import com.fashionmall.community.dto.ReviewSection;
import com.fashionmall.community.dto.ReviewView;
import com.fashionmall.community.mapper.ReviewMapper;
import com.fashionmall.member.domain.MemberBody;
import com.fashionmall.member.mapper.MemberMapper;

/**
 * 상품 상세의 리뷰 영역. 거르기(포토 리뷰·나와 비슷한 체형)는 매퍼 SQL이 하고, 여기서는 화면 글자만 붙인다.
 */
@Service
public class ReviewService {

	private static final Map<String, String> SIZE_FIT = Map.of("SMALL", "작아요", "TRUE_TO_SIZE", "정사이즈", "LARGE", "커요");
	private static final Map<String, String> WIDTH_FIT = Map.of("NARROW", "발볼 좁아요", "NORMAL", "발볼 보통이에요", "WIDE", "발볼 넓어요");

	private final ReviewMapper reviewMapper;
	private final MemberMapper memberMapper;
	private final DemoPhotos photos;
	private final int range;

	public ReviewService(ReviewMapper reviewMapper, MemberMapper memberMapper, DemoPhotos photos,
			@Value("${fashionmall.review.similar-range:3}") int range) {
		this.reviewMapper = reviewMapper;
		this.memberMapper = memberMapper;
		this.photos = photos;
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
		int photoNo = 0;
		for (ReviewView v : reviews) {
			var r = v.getReview();
			String key = key(r.getOrderNo(), r.getItemNo());
			String id = r.getMemberId();
			v.setWriter(id.substring(0, Math.min(3, id.length())) + "***");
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
			for (int k = 0; k < images.getOrDefault(key, List.of()).size(); k++) {
				v.getImageUrls().add(photos.review(productCode, photoNo++, 240, 240)); // 저장된 주소가 가짜라 예시 사진
			}
			v.setReply(replies.get(key));
		}
		s.setReviews(reviews);
		return s;
	}

	private static String key(String orderNo, Integer itemNo) {
		return orderNo + "-" + itemNo;
	}
}
