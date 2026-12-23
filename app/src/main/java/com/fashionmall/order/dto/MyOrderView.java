package com.fashionmall.order.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 마이페이지 화면 데이터: 왼쪽 메뉴 요약, 주문 내역(한 쪽), 주문 상세 */
public final class MyOrderView {

	private MyOrderView() {
	}

	/** 왼쪽 메뉴 위: 닉네임·등급·포인트·쓸 수 있는 쿠폰 수 */
	public record Summary(String nickname, String gradeCode, String gradeName, String gradeSlogan, int pointBalance, int couponCount) {
	}

	/**
	 * 주문 상세 한 줄 (화면용).
	 *
	 * @param statusText  상태 글 (결제 대기·주문 취소면 주문 상태로)
	 * @param note        상태 아래 작은 글 (확정일, 취소 수량·환불액, 반품·교환 진행)
	 * @param canConfirm  [구매 확정] (배송 완료 + 진행 중 반품·교환 없음)
	 * @param canReview   [리뷰 쓰기] (구매 확정 + 리뷰 없음)
	 * @param hasReview   [리뷰 보기]
	 * @param canClaim    [반품·교환 신청] (배송 완료, 신청 화면은 다음 단계)
	 */
	public record Item(int itemNo, String brandId, String brandNameEn, String productCode, String productName, String option,
			int quantity, long listAmount, long amount, String imageUrl, String status, String statusText, String note,
			boolean canConfirm, boolean canReview, boolean hasReview, boolean canClaim, boolean canCancel) {
	}

	/** 주문 내역의 주문 한 건 */
	public record Order(String orderNo, LocalDateTime orderedAt, String status, String statusText, long payAmount, List<Item> items) {
	}

	/**
	 * @param period 기간(개월) 1/3/6/12
	 * @param status 상태 거르기 ALL/ACTIVE/DELIVERED/CONFIRMED/CANCELLED
	 */
	public record Page(Summary summary, int period, String status, List<Order> orders, int page, int totalPages, int total) {
	}

	// ---------------------------------------------------------------- 주문 상세

	public record Tracking(String eventText, LocalDateTime eventAt, String location, String message) {
	}

	/** 출고(송장 1개) */
	public record Shipment(int shipmentNo, String statusText, String carrierName, String invoiceNo, LocalDateTime shippedAt,
			LocalDateTime deliveredAt, String plannedShipDate, List<Integer> itemNos, List<Tracking> tracking) {
	}

	public record BrandGroup(String brandId, String brandNameEn, String brandNameKo, long shippingFee, List<Item> items,
			List<Shipment> shipments) {
	}

	/** 결제 내역 한 줄 (완료된 승인 +, 취소 −, 가상계좌 입금 대기) */
	public record Ledger(String label, LocalDateTime at, long amount, boolean waiting) {
	}

	/** 취소 상세: 결제 취소 한 번 */
	public record Cancel(LocalDateTime at, String reasonText, String refundText, long amount, List<CancelLine> lines) {
	}

	public record CancelLine(String productName, int quantity, long cancelAmount, long pointRefund, long shippingRefund,
			long shippingDeduct, long couponDeduct) {
	}

	/**
	 * @param changeable 지금 배송지를 바꿀 수 있음 (송장 입력 전)
	 * @param changedAt  마지막으로 바꾼 일시 (바꾼 적 없으면 null)
	 */
	public record Delivery(String recipientName, String phone, String zipcode, String address1, String address2, String deliveryRequest,
			boolean changeable, LocalDateTime changedAt) {
	}

	public record Vaccount(String bankName, String accountNo, LocalDateTime depositDueAt) {
	}

	public record Detail(Summary summary, String orderNo, LocalDateTime orderedAt, String status, String statusText,
			List<BrandGroup> groups, long productAmount, long discountAmount, long pointAmount, long shippingFee, long payAmount,
			long earnPoint, List<Ledger> ledger, long remainAmount, List<Cancel> cancels, Delivery delivery, Vaccount vaccount) {
	}
}
