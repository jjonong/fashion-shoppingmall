package com.fashionmall.admin.dto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import com.fashionmall.brand.dto.PartnerClaimView;
import com.fashionmall.brand.dto.PartnerView;
import com.fashionmall.delivery.dto.ClaimRequest;
import com.fashionmall.delivery.dto.ClaimView;
import com.fashionmall.order.dto.CancelOrderRequest;
import com.fashionmall.order.dto.MyOrderView;

/** 운영자 주문 관리 */
public final class AdminOrderView {

	private AdminOrderView() {
	}

	/** @param openWork 처리 전 취소 신청 + 끝나지 않은 반품·교환 수 */
	public record Row(String orderNo, LocalDateTime orderedAt, String memberId, String ordererName, String productName, int itemCount,
			long payAmount, String status, int openWork) {
	}

	/** @param counts 상태마다 개수 (검색 조건은 그대로, ALL = 전체) */
	public record Page(List<Row> rows, Map<String, Integer> counts, int total, int page, int pages) {
	}

	/**
	 * 배송 관리 한 줄 = 주문 안의 브랜드 하나에서 같은 상태인 상품들.
	 *
	 * @param shipStatus 가장 최근 일반 출고의 상태 (출고를 만들기 전이면 null)
	 * @param waitDays   결제하고 지난 날 (보내기 전 상품만 화면에서 씀)
	 */
	public record Shipping(String orderNo, String brandId, String brandNameEn, LocalDateTime paidAt, String memberId, String ordererName,
			String productName, int itemCount, String shipStatus, String carrierName, String invoiceNo, LocalDateTime shippedAt,
			LocalDateTime deliveredAt, int waitDays) {
	}

	public record ShippingPage(List<Shipping> rows, Map<String, Integer> counts, String status, int total, int page, int pages) {
	}

	/** 운영자가 지금 취소할 수 있는 상품 (주문 접수·상품 준비중이고 송장을 넣기 전) */
	public record Cancellable(int itemNo, String brandId, int quantity) {
	}

	/** 상품 상태와 취소 신청의 처리 이력 한 줄 */
	public record History(LocalDateTime at, String target, String kind, String prevStatus, String status, String reason, String createdBy) {
	}

	/**
	 * 주문 상세 (이름·연락처·이메일·주소는 가린 값).
	 *
	 * @param accountReason 계좌로 환불해야 하는 이유 (아니면 null)
	 * @param refundAccount 회원이 등록한 환불 계좌 (없거나 비회원이면 null)
	 */
	public record Detail(MyOrderView.Detail order, boolean guest, String memberId, String ordererName, String ordererPhone, String ordererEmail,
			String channel, List<Cancellable> cancellable, String accountReason, ClaimView.RefundAccount refundAccount,
			List<ClaimView.Code> cancelReasons, List<ClaimView.Code> banks, List<PartnerView.CancelRequest> cancels, PartnerClaimView.Page claims,
			List<History> histories) {
	}

	public record Unmasked(String ordererName, String ordererPhone, String ordererEmail, String recipientName, String recipientPhone,
			String zipcode, String address1, String address2, String deliveryRequest, List<PrevAddress> previous) {
	}

	/** 바뀌기 전 배송지 (changedAt = 바꾼 일시) */
	public record PrevAddress(LocalDateTime changedAt, String recipientName, String phone, String zipcode, String address1, String address2,
			String deliveryRequest) {
	}

	/** 배송지 변경: 이름·연락처를 비우면 그대로 */
	public record AddressBody(String recipientName, String phone, String zipcode, String address1, String address2, String deliveryRequest,
			String reason) {
	}

	/** 운영자 취소: 한 번에 브랜드 하나. account는 등록된 환불 계좌가 없을 때 */
	public record CancelBody(String brandId, List<CancelOrderRequest.Pick> lines, String reasonType, String reason, ClaimRequest.Account account) {
	}

	/** 반품·교환 처리 입력. why = 처리 사유, reason = 거부 사유 */
	public record ClaimBody(String why, String reason, String carrierCode, String invoiceNo, List<PartnerClaimView.InspectLine> lines,
			String faultType) {
	}

	public record Done(String message) {
	}
}
