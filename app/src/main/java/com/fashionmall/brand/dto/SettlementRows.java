package com.fashionmall.brand.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** 정산 조회·집계 줄 (resources/mapper/brand/SettlementMapper.xml) */
public final class SettlementRows {

	private SettlementRows() {
	}

	/** 정산서 한 장 */
	public record Sheet(String sellerId, String settleYm, long productAmount, long brandBurdenAmount, long commissionAmount,
			long commissionVatAmount, long shippingFee, long adjustAmount, long settleAmount, String status, LocalDateTime settleConfirmedAt,
			String holdReason, LocalDate payDueDate, LocalDateTime payoutAt, String bankCode, String settleAccountNoEnc,
			String settleAccountHolder, String taxInvoiceNo) {
	}

	/** 정산 상세 줄 (집계한 줄 또는 저장된 줄) */
	public record Line(String settleItemType, String brandId, String brandNameEn, String orderNo, Integer itemNo, Integer claimNo,
			Integer cancelPaymentNo, String productName, Integer quantity, BigDecimal commissionRate, long productAmount, long brandBurdenAmount,
			long commissionAmount, long commissionVatAmount, long shippingFee, long adjustAmount, long settleAmount, String reason) {
	}

	/** 구매 확정된 주문 상세 (아직 정산하지 않음) */
	public record Sale(String orderNo, int itemNo, String brandId, String brandNameEn, String productName, long unitPrice, int quantity,
			int cancelledQty, BigDecimal commissionRate, long burden) {
	}

	/** 배송비 또는 반품·교환 배송비 */
	public record Fee(String orderNo, String brandId, String brandNameEn, Integer claimNo, long amount) {
	}

	public record Commission(LocalDate appliedFrom, BigDecimal commissionRate, String reason) {
	}

	public record Account(String bankCode, String settleAccountNoEnc, String settleAccountHolder, LocalDateTime settleHolderVerifiedAt) {
	}
}
