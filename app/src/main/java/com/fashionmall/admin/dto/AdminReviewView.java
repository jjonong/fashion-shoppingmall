package com.fashionmall.admin.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 운영자 리뷰 관리 화면 값 */
public final class AdminReviewView {

	private AdminReviewView() {
	}

	/** 매퍼가 채우는 한 줄 */
	public record Row(String orderNo, int itemNo, String memberId, String productCode, String productName, String brandNameEn, String brandColorName,
			String sizeLabel, int rating, String content, int helpfulCount, String status, String hideReason, LocalDateTime hiddenAt,
			String updatedBy, LocalDateTime createdAt, String reply) {
	}

	/** @param writer 회원 조회 권한이 없으면 아이디를 가림
	 *  @param memberId 회원 조회 권한이 있을 때만 (회원 화면으로 가는 값) */
	public record Item(String orderNo, int itemNo, String writer, String memberId, String productCode, String productName, String brandNameEn,
			String option, int rating, String content, List<String> imageUrls, int helpfulCount, String status, String hideReason,
			LocalDateTime hiddenAt, String hiddenBy, LocalDateTime createdAt, String reply) {
	}

	public record Page(List<Item> reviews, int total, int page, int pages) {
	}
}
