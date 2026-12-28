package com.fashionmall.brand.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 브랜드 관리자 센터 리뷰 관리 화면 값 */
public final class PartnerReviewView {

	private PartnerReviewView() {
	}

	/** @param total 지금 거르기에 맞는 수, {@code summary}는 거르기와 상관없는 맡은 브랜드 전체 */
	public record Page(Summary summary, int page, int totalPages, int total, List<Review> reviews) {
	}

	public record Summary(int count, int unanswered, double ratingAvg) {
	}

	/** @param body 작성 당시 체형 문장 (비공개면 null) */
	public record Review(String orderNo, int itemNo, String brandNameEn, String productCode, String productName, String option, String writer,
			int rating, String content, String sizeFitLabel, String widthFitLabel, String body, int helpfulCount, LocalDateTime createdAt,
			List<String> imageUrls, Reply reply) {
	}

	public record Reply(String content, String writer, LocalDateTime createdAt, boolean edited) {
	}

	/** 조회 줄 */
	public record Row(String orderNo, int itemNo, String brandNameEn, String productCode, String productName, String brandColorName,
			String sizeLabel, String memberId, int rating, String content, String sizeFitType, String widthFitType, Integer heightCm,
			Integer weightKg, String topSize, String isBodyPublic, int helpfulCount, LocalDateTime createdAt, String replyContent,
			String replyBy, LocalDateTime replyAt, LocalDateTime replyUpdatedAt) {
	}

	public record DraftRow(String productCode, String productName, String brandNameEn, int rating, String content, String sizeFitType, String widthFitType) {
	}

	public record ImageRow(String orderNo, int itemNo, String imageUrl) {
	}
}
