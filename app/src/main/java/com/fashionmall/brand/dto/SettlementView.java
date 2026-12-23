package com.fashionmall.brand.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** 브랜드 관리자 센터 정산 화면 값 */
public final class SettlementView {

	private SettlementView() {
	}

	/**
	 * @param months  정산 월 (최근 순, 맨 앞은 아직 저장하지 않은 이번 달 예상)
	 * @param sheet   고른 달 (정산하지 않는 입점사면 null)
	 * @param settled 정산하는 입점사 (자체 브랜드만 있는 플랫폼 운영사면 false)
	 */
	public record Page(boolean settled, List<Month> months, Sheet sheet, Account account, List<SettlementRows.Commission> commissions) {
	}

	public record Month(String ym, String statusName) {
	}

	/** @param status 저장하지 않은 이번 달이면 OPEN(집계 중) */
	public record Sheet(String ym, String status, String statusName, long productAmount, long brandBurdenAmount, long commissionAmount,
			long commissionVatAmount, long shippingFee, long adjustAmount, long settleAmount, LocalDateTime confirmedAt, String holdReason,
			LocalDate payDueDate, LocalDateTime payoutAt, String payoutAccount, String taxInvoiceNo, List<Line> lines) {
	}

	/** @param target 주문 번호-주문 상세 번호 (배송비는 주문 번호, 반품·교환 배송비는 주문 번호 + 신청 번호) */
	public record Line(int no, String type, String typeName, String brandId, String brandNameEn, String target, String productName,
			Integer quantity, BigDecimal commissionRate, long productAmount, long brandBurdenAmount, long commissionAmount,
			long commissionVatAmount, long shippingFee, long adjustAmount, long settleAmount, String reason) {
	}

	/** 정산 계좌 (계좌번호는 뒤 4자리만) */
	public record Account(String bankName, String accountNo, String holder, LocalDateTime verifiedAt) {
	}
}
