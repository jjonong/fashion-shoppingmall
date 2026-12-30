package com.fashionmall.brand.service;

import java.util.HashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.brand.dto.PartnerClaimView;
import com.fashionmall.brand.dto.PartnerReviewView;
import com.fashionmall.brand.mapper.PartnerReviewMapper;
import com.fashionmall.brand.web.PartnerUser;
import com.fashionmall.common.photo.DemoPhotos;
import com.fashionmall.common.upload.ReviewPhotoStore;
import com.fashionmall.community.service.ReviewService;

/**
 * 브랜드 관리자 센터: 맡은 브랜드 상품의 리뷰 보기와 답글(리뷰마다 1개, 고객에게 보임).
 * 리뷰 숨김·삭제는 브랜드가 할 수 없음(숨김은 운영자, 삭제는 작성자).
 */
@Service
public class PartnerReviewService {

	public static final int PAGE_SIZE = 20;
	public static final int MAX_REPLY = 1000;

	private final PartnerReviewMapper mapper;
	private final DemoPhotos photos;

	private final PartnerLoginService loginService;

	public PartnerReviewService(PartnerReviewMapper mapper, DemoPhotos photos, PartnerLoginService loginService) {
		this.loginService = loginService;
		this.mapper = mapper;
		this.photos = photos;
	}

	@Transactional(readOnly = true)
	public PartnerReviewView.Page reviews(PartnerUser user, String brandId, String reply, Integer rating, String q, int page) {
		Set<String> scope = user.scope(brandId);
		String rp = "Y".equals(reply) || "N".equals(reply) ? reply : null;
		Integer rt = rating != null && rating >= 1 && rating <= 5 ? rating : null;
		String word = q == null || q.isBlank() ? null : q.strip().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
		int total = mapper.count(scope, rp, rt, word);
		int pages = Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
		int p = Math.min(Math.max(page, 1), pages);
		List<PartnerReviewView.Row> rows = mapper.find(scope, rp, rt, word, (p - 1) * PAGE_SIZE, PAGE_SIZE);

		Map<String, List<String>> images = new HashMap<>();
		if (!rows.isEmpty()) {
			for (PartnerReviewView.ImageRow im : mapper.findImages(rows)) {
				images.computeIfAbsent(im.orderNo() + "-" + im.itemNo(), k -> new ArrayList<>()).add(im.imageUrl());
			}
		}
		List<PartnerReviewView.Review> out = new ArrayList<>();
		int photoNo = 0;
		for (PartnerReviewView.Row r : rows) {
			List<String> urls = new ArrayList<>();
			for (String url : images.getOrDefault(r.orderNo() + "-" + r.itemNo(), List.of())) {
				// 고객이 올린 사진은 그대로, 기초 데이터의 가짜 주소는 예시 사진
				urls.add(url.startsWith(ReviewPhotoStore.URL_PREFIX) ? url : photos.review(r.productCode(), photoNo++, 240, 240));
			}
			out.add(new PartnerReviewView.Review(r.orderNo(), r.itemNo(), r.brandNameEn(), r.productCode(), r.productName(),
					PartnerOrderService.option(r.brandColorName(), r.sizeLabel()), ReviewService.maskWriter(r.memberId()), r.rating(), r.content(),
					r.sizeFitType() == null ? null : ReviewService.SIZE_FIT.get(r.sizeFitType()),
					r.widthFitType() == null ? null : ReviewService.WIDTH_FIT.get(r.widthFitType()), body(r), r.helpfulCount(), r.createdAt(), urls,
					r.replyContent() == null ? null
							: new PartnerReviewView.Reply(r.replyContent(), r.replyBy(), r.replyAt(), r.replyUpdatedAt().isAfter(r.replyAt()))));
		}
		return new PartnerReviewView.Page(mapper.summary(scope), p, pages, total, out);
	}

	/** 고객이 체형을 공개한 리뷰만 */
	private static String body(PartnerReviewView.Row r) {
		if (!"Y".equals(r.isBodyPublic()) || r.heightCm() == null || r.weightKg() == null) {
			return null;
		}
		return r.heightCm() + "cm · " + r.weightKg() + "kg" + (r.topSize() == null ? "" : " · 평소 상의 " + r.topSize());
	}

	/** 답글 쓰기·고치기 */
	@Transactional
	public PartnerClaimView.Done saveReply(PartnerUser user, String orderNo, int itemNo, String content) {
		String text = content == null ? "" : content.strip();
		if (text.isEmpty()) {
			throw new PartnerException("답글을 입력해 주십시오.");
		}
		if (text.length() > MAX_REPLY) {
			throw new PartnerException("답글은 " + String.format("%,d", MAX_REPLY) + "자까지 입력할 수 있습니다.");
		}
		lock(user, orderNo, itemNo);
		loginService.logUpdate(user, orderNo, "리뷰 답글 저장");
		if (mapper.updateReply(orderNo, itemNo, text, user.actor()) > 0) {
			return new PartnerClaimView.Done("답글을 수정했습니다.");
		}
		mapper.insertReply(orderNo, itemNo, text, user.actor());
		return new PartnerClaimView.Done("답글을 등록했습니다. 상품 상세 페이지의 해당 리뷰 하단에 표시됩니다.");
	}

	@Transactional
	public PartnerClaimView.Done deleteReply(PartnerUser user, String orderNo, int itemNo) {
		lock(user, orderNo, itemNo);
		loginService.logUpdate(user, orderNo, "리뷰 답글 지우기");
		if (mapper.deleteReply(orderNo, itemNo) == 0) {
			throw new PartnerException("이미 삭제된 답글입니다.");
		}
		return new PartnerClaimView.Done("답글을 삭제했습니다.");
	}

	private void lock(PartnerUser user, String orderNo, int itemNo) {
		String brandId = mapper.lockActiveBrand(orderNo, itemNo);
		if (brandId == null || !user.brandIds().contains(brandId)) {
			throw new PartnerException.NotFound();
		}
	}
}
