package com.fashionmall.admin.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

import com.fashionmall.brand.dto.SettlementRows;
import com.fashionmall.brand.dto.SettlementView;

/** 운영자 입점사·정산 화면 응답과 조회 행 */
public final class AdminSellerView {

	private AdminSellerView() {
	}

	/** @param accountState NONE(계좌 없음)·UNVERIFIED(예금주 확인 전)·VERIFIED */
	public record SellerRow(String sellerId, String sellerName, String status, int brandCount, int userCount, BigDecimal commissionRate,
			String accountState, LocalDate contractStartDate) {
	}

	/** 목록에 보여 줄 브랜드 로고 하나 */
	public record BrandMark(String sellerId, String brandId, String brandNameEn, String logoUrl) {
	}

	/** 입점사 목록 한 줄: {@link SellerRow}의 칸들 + 브랜드 로고 */
	public record SellerItem(@JsonUnwrapped SellerRow row, List<BrandMark> brands) {
	}

	public record Seller(String sellerId, String sellerName, String ceoName, String bizRegNo, String mailOrderNo, String taxType, String bizZipcode,
			String bizAddress1, String bizAddress2, String csPhone, String csEmail, LocalDate contractStartDate, String status,
			LocalDateTime terminatedAt) {
	}

	/**
	 * @param settled 정산하는 입점사 (자체 브랜드만 있으면 false)
	 * @param banks   은행 코드 → 이름 (계좌 등록 폼)
	 * @param unfinished 끝나지 않은 주문 상품·반품·교환 수: 0이어야 계약을 해지할 수 있음
	 */
	public record Detail(Seller seller, boolean settled, List<Brand> brands, List<User> users, List<SettlementRows.Commission> commissions,
			SettlementView.Account account, List<History> histories, List<SheetRow> sheets, Map<String, String> banks, int unfinished) {
	}

	public record Brand(String brandId, String brandNameEn, String brandNameKo, String brandType, String status, int productCount, int unfinished,
			String logoUrl) {
	}

	/** 브랜드 관리자 (이메일은 가림) */
	public record User(String brandUserId, String brandUserName, String email, String roleType, String status, LocalDateTime lastLoginAt) {
	}

	/** @param brandName 브랜드 상태 이력이면 브랜드 영문명, 입점사 상태 이력이면 null */
	public record History(String brandName, String prevStatus, String status, String reason, String createdBy, LocalDateTime createdAt) {
	}

	public record SheetRow(String sellerId, String sellerName, String settleYm, String status, long productAmount, long commissionAmount,
			long settleAmount, LocalDate payDueDate, LocalDateTime payoutAt, String holdReason, String taxInvoiceNo) {
	}

	/** @param total 거른 정산서의 정산 금액 합계 */
	public record SettlementPage(List<SheetRow> rows, int count, long total, int page, int pages, List<String> months, LocalDate today) {
	}

	public record SettlementDetail(Seller seller, SettlementView.Page data, List<Brand> brands, String updatedBy, LocalDateTime updatedAt) {
	}

	public record LastChange(String updatedBy, LocalDateTime updatedAt) {
	}

	public record SheetSum(int count, long total) {
	}
}
