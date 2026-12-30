package com.fashionmall.brand.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** 브랜드 관리자 센터 화면 응답 */
public final class PartnerView {

	private PartnerView() {
	}

	/**
	 * @param goal 이번 달 매출 목표
	 * @param settle 지급 전 최근 정산 (대표 관리자만, 없으면 null)
	 */
	public record Dashboard(PartnerRows.Counts counts, Stats stats, com.fashionmall.common.desk.DeskCharts charts,
			com.fashionmall.common.desk.SalesGoalView goal, Settle settle, List<Recent> recent) {
	}

	/** 그래프: 최근 30일(오늘이 마지막, 없는 날은 0) + 상품 찜 전체 수 */
	public record Stats(List<PartnerRows.DayStat> days, long likeTotal) {
	}

	public record Settle(String settleYm, String statusName, long settleAmount, LocalDate payDueDate) {
	}

	public record Recent(String orderNo, String brandNameEn, String productName, String option, int quantity, String statusName, long amount,
			LocalDateTime orderedAt) {
	}

	public record Carrier(String code, String name) {
	}

	/** 주문·출고 목록 (한 줄 = 주문 브랜드) */
	public record OrderPage(String status, int page, int totalPages, int total, List<OrderRow> rows, List<Carrier> carriers) {
	}

	/**
	 * @param addressChangedAt 주문 뒤 배송지를 마지막으로 바꾼 일시 (없으면 null)
	 * @param canPrepare 주문 접수 상품이 있어 [상품 준비중 처리]를 할 수 있음
	 * @param prepareBlock 주문 접수 상품이 있지만 막힌 이유 (취소 신청 처리 중 등, 없으면 null)
	 */
	public record OrderRow(String orderNo, String brandId, String brandNameEn, boolean member, String orderStatus, LocalDateTime orderedAt,
			String recipientName, String recipientPhone, long productAmount, long shippingFee, List<Item> items, List<Shipment> shipments,
			boolean canPrepare, String prepareBlock, LocalDateTime addressChangedAt) {
	}

	public record Item(int itemNo, String productCode, String productName, String option, int quantity, int cancelledQty, int requestedQty,
			String status, String statusName, long amount) {
	}

	/**
	 * @param cancelPending 담은 상품에 처리 전 취소 신청이 있어 송장을 등록할 수 없음
	 */
	public record Shipment(int shipmentNo, Integer claimNo, String status, String statusName, String carrierCode, String carrierName,
			String invoiceNo, LocalDateTime invoicedAt, LocalDateTime shippedAt, LocalDateTime deliveredAt, List<ShipItem> items,
			boolean cancelPending) {
	}

	public record ShipItem(int itemNo, String productName, String option, int quantity) {
	}

	/** 받는 분 연락처·주소 (열면 접속 기록 VIEW) */
	public record Receiver(String ordererName, String recipientName, String recipientPhone, String zipcode, String address1, String address2,
			String deliveryRequest) {
	}

	public record CancelPage(String status, List<CancelRequest> requests) {
	}

	public record CancelRequest(String orderNo, int cancelRequestNo, String brandNameEn, String requesterName, String reasonName,
			String reason, String status, String statusName, String rejectReason, LocalDateTime createdAt, LocalDateTime closedAt,
			List<CancelLine> items, long amount) {
	}

	public record CancelLine(int itemNo, String productName, String option, int quantity, String itemStatusName, long amount) {
	}
}
