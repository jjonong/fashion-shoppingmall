package com.fashionmall.brand.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 브랜드 관리자 센터 반품·교환 화면 값 */
public final class PartnerClaimView {

	private PartnerClaimView() {
	}

	public record Page(String type, String status, int page, int totalPages, int total, List<Claim> claims, List<PartnerView.Carrier> carriers) {
	}

	/**
	 * 신청 한 건
	 *
	 * @param feeWaiting  고객이 교환 배송비를 아직 결제하지 않아 승인할 수 없음
	 * @param outOfStock  교환 옵션 재고가 신청 수량보다 적어 승인할 수 없음 (반품으로 바꾸거나 거부)
	 * @param reship      교환 재배송 출고 (없으면 null)
	 */
	public record Claim(String orderNo, int claimNo, String brandNameEn, String claimType, String typeName, String status, String statusName,
			LocalDateTime createdAt, boolean member, String reasonName, String reason, String faultType, String feeText, boolean feeWaiting,
			boolean outOfStock, String pickupMethod, String pickupMethodName, String pickupName, String pickupPhone, String pickupCarrierCode,
			String pickupCarrierName, String pickupInvoiceNo, String rejectReason, LocalDateTime closedAt, long refundAmount, List<Line> lines,
			List<Step> steps, Reship reship) {
	}

	/** @param exchangeStock 교환 옵션의 지금 판매 가능 재고 (반품이면 null, 승인한 뒤에는 이미 확보한 수량을 뺀 값)
	 * @param confirmed 고객이 구매 확정한 상품 (판매자 사유만, 고객 귀책으로 변경할 수 없음) */
	public record Line(int itemNo, String productCode, String productName, String option, int quantity, Integer acceptedQuantity,
			Integer restockQty, long unitPrice, String exchangeOption, Integer exchangeStock, boolean confirmed) {
	}

	public record Step(LocalDateTime at, String statusName, String actorName, String reason) {
	}

	public record Reship(int shipmentNo, String status, String statusName, String carrierCode, String carrierName, String invoiceNo) {
	}

	/** 회수지 연락처·주소 (열면 접속 기록 VIEW) */
	public record Pickup(String name, String phone, String zipcode, String address1, String address2) {
	}

	/** 검수 입력. faultType이 신청과 다르면 귀책 변경(사유 필수), 일부만 승인해도 사유 필수 */
	public record Inspect(List<InspectLine> lines, String faultType, String reason) {
	}

	public record InspectLine(Integer itemNo, Integer acceptedQuantity, Integer restockQty) {
	}

	/**
	 * 반품 환불 미리 계산
	 *
	 * @param accountProblem 고객 환불 계좌가 없어 지금 환불할 수 없는 이유 (없으면 null)
	 */
	public record Refund(long productAmount, long discountAmount, long pointRefund, long returnFee, long shippingDeduct, long couponDeduct,
			long shippingRefund, long refundAmount, String accountProblem) {
	}

	/** 처리 결과 문장 */
	public record Done(String message) {
	}
}
