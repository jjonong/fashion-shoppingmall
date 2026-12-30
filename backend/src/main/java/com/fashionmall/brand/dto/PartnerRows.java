package com.fashionmall.brand.dto;

import java.time.LocalDateTime;

/** 브랜드 관리자 센터 조회 줄 (resources/mapper/brand/PartnerMapper.xml) */
public final class PartnerRows {

	private PartnerRows() {
	}

	/** 대시보드 그래프의 하루: 결제 완료 주문 수·판매 금액(할인 전 상품 금액)·판매 수량·찜 */
	public record DayStat(java.time.LocalDate date, long paidOrders, long salesAmount, long quantity, long likes) {
	}

	/** 대시보드 숫자 */
	public record Counts(int newOrders, int ready, int invoiced, int shipping, int delivered, int cancelRequests, int claimRequests,
			int unansweredReviews, int unansweredQuestions) {
	}

	/** 지급 전 최근 정산 (대표 관리자만) */
	public record Settle(String settleYm, String status, long settleAmount, java.time.LocalDate payDueDate) {
	}

	/** 주문 상세 한 줄 (최근 주문·주문 목록·취소 신청) */
	public record ItemLine(String orderNo, int itemNo, String brandId, String brandNameEn, String productCode, String productName,
			String brandColorName, String sizeLabel, long salePrice, long extraPrice, int quantity, int cancelledQty, int requestedQty,
			int shippedQty, String status, LocalDateTime orderedAt) {

		/** 취소·출고하고 남은 수량 */
		public int remain() {
			return quantity - cancelledQty;
		}
	}

	/** 주문 목록 한 줄 = 주문 브랜드 (이 주문 안의 브랜드별 묶음) */
	public record OrderBrandRow(String orderNo, String brandId, String brandNameEn, boolean member, String orderStatus,
			LocalDateTime orderedAt, LocalDateTime paidAt, long productAmount, long shippingFee, String recipientName, String recipientPhoneEnc,
			LocalDateTime addressChangedAt) {
	}

	/** 출고 한 건 */
	public record ShipmentRow(String orderNo, int shipmentNo, String brandId, Integer claimNo, String status, String carrierCode,
			String carrierName, String invoiceNo, LocalDateTime invoicedAt, LocalDateTime shippedAt, LocalDateTime deliveredAt) {
	}

	/** 출고 상세 한 줄 */
	public record ShipmentItem(String orderNo, int shipmentNo, int itemNo, int quantity) {
	}

	/** 받는 분 (열람하면 접속 기록) */
	public record Receiver(String ordererName, String recipientName, String recipientPhoneEnc, String zipcode, String address1,
			String address2, String deliveryRequest) {
	}

	/** 취소 신청 한 건 */
	public record CancelRow(String orderNo, int cancelRequestNo, String brandId, String brandNameEn, String requesterType,
			String cancelReasonType, String cancelReason, String isApprovalRequired, String status, String rejectReason,
			LocalDateTime createdAt, LocalDateTime closedAt) {
	}

	/** 취소 신청 상품 한 줄 */
	public record CancelItem(String orderNo, int cancelRequestNo, int itemNo, String productName, String brandColorName, String sizeLabel,
			long salePrice, long extraPrice, int quantity, String itemStatus) {
	}
}
