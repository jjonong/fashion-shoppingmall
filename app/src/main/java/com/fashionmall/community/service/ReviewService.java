package com.fashionmall.community.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.fashionmall.common.photo.DemoPhotos;
import com.fashionmall.community.domain.ProductReview;
import com.fashionmall.community.domain.ProductReviewImage;
import com.fashionmall.community.domain.ProductReviewReply;
import com.fashionmall.community.dto.ReviewSection;
import com.fashionmall.community.dto.ReviewView;
import com.fashionmall.community.repository.ReviewRepository;
import com.fashionmall.member.domain.MemberBody;
import com.fashionmall.member.repository.MemberRepository;
import com.fashionmall.order.domain.OrderItem;

/**
 * 상품 상세의 리뷰 영역.
 * 포토 리뷰만 = 포토 리뷰 여부 Y, 나와 비슷한 체형 = 보는 회원의 회원 체형 기준 키·몸무게 ±범위(앱 설정) + 체형을 공개한 리뷰만.
 */
@Service
public class ReviewService {

	private static final Map<String, String> SIZE_FIT = Map.of("SMALL", "작아요", "TRUE_TO_SIZE", "정사이즈", "LARGE", "커요");
	private static final Map<String, String> WIDTH_FIT = Map.of("NARROW", "발볼 좁아요", "NORMAL", "발볼 보통이에요", "WIDE", "발볼 넓어요");

	private final ReviewRepository reviewRepository;
	private final MemberRepository memberRepository;
	private final DemoPhotos photos;
	private final int range;

	public ReviewService(ReviewRepository reviewRepository, MemberRepository memberRepository, DemoPhotos photos,
			@Value("${fashionmall.review.similar-range:3}") int range) {
		this.reviewRepository = reviewRepository;
		this.memberRepository = memberRepository;
		this.photos = photos;
		this.range = range;
	}

	/**
	 * @param memberId 로그인 회원 아이디(비회원이면 null): 체형이 있어야 비슷한 체형으로 거를 수 있음
	 */
	public ReviewSection section(String productCode, boolean photo, boolean similar, String memberId) {
		List<ProductReview> all = reviewRepository.findActiveByProduct(productCode);
		MemberBody me = memberId == null ? null : memberRepository.findBody(memberId)
				.filter(b -> b.getHeightCm() != null && b.getWeightKg() != null).orElse(null);
		Map<String, List<ProductReviewImage>> images = reviewRepository.findImagesByProduct(productCode).stream()
				.collect(Collectors.groupingBy(i -> key(i.getOrderNo(), i.getItemNo())));
		Map<String, ProductReviewReply> replies = reviewRepository.findRepliesByProduct(productCode).stream()
				.collect(Collectors.toMap(r -> key(r.getOrderNo(), r.getItemNo()), Function.identity()));
		Map<String, OrderItem> items = reviewRepository.findReviewedItems(productCode).stream()
				.collect(Collectors.toMap(i -> key(i.getOrderNo(), i.getItemNo()), Function.identity()));

		ReviewSection s = new ReviewSection();
		s.setMe(me);
		s.setRange(range);
		s.setPhoto(photo);
		s.setSimilar(similar && me != null);
		s.setTotal(all.size());
		List<ReviewView> shown = new ArrayList<>();
		for (int i = 0; i < all.size(); i++) {
			ProductReview r = all.get(i);
			boolean isPhoto = "Y".equals(r.getIsPhotoReview());
			boolean isSim = isSimilar(r, me);
			s.setPhotoCount(s.getPhotoCount() + (isPhoto ? 1 : 0));
			s.setSimilarCount(s.getSimilarCount() + (isSim ? 1 : 0));
			s.setBothCount(s.getBothCount() + (isPhoto && isSim ? 1 : 0));
			if ((s.isPhoto() && !isPhoto) || (s.isSimilar() && !isSim)) {
				continue;
			}
			String key = key(r.getOrderNo(), r.getItemNo());
			ReviewView v = new ReviewView();
			v.setReview(r);
			v.setWriter(r.getMemberId().substring(0, Math.min(3, r.getMemberId().length())) + "***");
			OrderItem oi = items.get(key);
			v.setOptionLabel(oi == null ? null : oi.getBrandColorName() + " / " + oi.getSizeLabel());
			v.setSizeFitLabel(r.getSizeFitType() == null ? null : SIZE_FIT.get(r.getSizeFitType()));
			v.setWidthFitLabel(r.getWidthFitType() == null ? null : WIDTH_FIT.get(r.getWidthFitType()));
			v.setSimilar(isSim);
			List<ProductReviewImage> ims = images.getOrDefault(key, List.of());
			for (int k = 0; k < ims.size(); k++) {
				v.getImageUrls().add(photos.review(productCode, i + k, 240, 240)); // 예시 사진(저장된 주소는 가짜)
			}
			v.setReply(replies.get(key));
			shown.add(v);
		}
		s.setReviews(shown);
		return s;
	}

	private boolean isSimilar(ProductReview r, MemberBody me) {
		return me != null && "Y".equals(r.getIsBodyPublic()) && r.getHeightCm() != null && r.getWeightKg() != null
				&& Math.abs(r.getHeightCm() - me.getHeightCm()) <= range && Math.abs(r.getWeightKg() - me.getWeightKg()) <= range;
	}

	private static String key(String orderNo, Integer itemNo) {
		return orderNo + "-" + itemNo;
	}
}
