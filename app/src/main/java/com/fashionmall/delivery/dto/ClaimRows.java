package com.fashionmall.delivery.dto;

import java.time.LocalDateTime;

import com.fashionmall.delivery.domain.DeliveryClaim;

/** 반품·교환 조회 행 (매퍼 결과) */
public final class ClaimRows {

	private ClaimRows() {
	}

	/** 신청 + 브랜드 이름(주문 당시) + 회수 정보 + 배송비 결제 상태 */
	public static class ClaimRow extends DeliveryClaim {
		private String brandNameEn;
		private String pickupMethod;
		private String carrierCode;
		private String invoiceNo;
		/** 완료된 배송비 결제 금액 (없으면 0) */
		private long feePaid;
		/** 배송비 결제 취소(환불) 금액 (양수, 없으면 0) */
		private long feeRefunded;
		/** 반품 환불 금액 (반품 환불 결제 취소 행 합계, 양수) */
		private long refundAmount;

		public String getBrandNameEn() {
			return brandNameEn;
		}

		public void setBrandNameEn(String brandNameEn) {
			this.brandNameEn = brandNameEn;
		}

		public String getPickupMethod() {
			return pickupMethod;
		}

		public void setPickupMethod(String pickupMethod) {
			this.pickupMethod = pickupMethod;
		}

		public String getCarrierCode() {
			return carrierCode;
		}

		public void setCarrierCode(String carrierCode) {
			this.carrierCode = carrierCode;
		}

		public String getInvoiceNo() {
			return invoiceNo;
		}

		public void setInvoiceNo(String invoiceNo) {
			this.invoiceNo = invoiceNo;
		}

		public long getFeePaid() {
			return feePaid;
		}

		public void setFeePaid(long feePaid) {
			this.feePaid = feePaid;
		}

		public long getFeeRefunded() {
			return feeRefunded;
		}

		public void setFeeRefunded(long feeRefunded) {
			this.feeRefunded = feeRefunded;
		}

		public long getRefundAmount() {
			return refundAmount;
		}

		public void setRefundAmount(long refundAmount) {
			this.refundAmount = refundAmount;
		}
	}

	/** 신청 상세 줄 + 주문 상세 스냅샷 + 교환 옵션 이름 */
	public record LineRow(String orderNo, int claimNo, int itemNo, String productCode, String productName, String brandColorName,
			String sizeLabel, int quantity, Integer acceptedQuantity, String exchangeColorName, String exchangeSizeLabel) {
	}

	/** 처리 이력 한 줄 */
	public record StepRow(String orderNo, int claimNo, int historyNo, String prevStatus, String status, String actorType, String reason,
			LocalDateTime createdAt) {
	}

	/** 교환할 수 있는 옵션 (같은 상품, 추가 금액이 같고 판매 중) */
	public record OptionRow(int optionNo, String brandColorName, String sizeLabel, int stockQty) {
	}

	/** 주문 취소 신청 + 브랜드 이름 */
	public record CancelRow(String orderNo, int cancelRequestNo, String brandNameEn, String cancelReasonType, String cancelReason,
			String status, String rejectReason, LocalDateTime createdAt, LocalDateTime closedAt, long refundAmount, long pointRefund) {
	}

	/** 주문 취소 신청 상세 줄 */
	public record CancelLineRow(String orderNo, int cancelRequestNo, int itemNo, String productCode, String productName,
			String brandColorName, String sizeLabel, int quantity) {
	}
}
