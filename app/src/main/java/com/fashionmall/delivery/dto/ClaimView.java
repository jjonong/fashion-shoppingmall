package com.fashionmall.delivery.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.fashionmall.order.dto.MyOrderView;
import com.fashionmall.order.dto.OrderSheetView;
import com.fashionmall.order.dto.PaymentStart;

/** 반품·교환 화면 값 */
public final class ClaimView {

	private ClaimView() {
	}

	/** 코드 + 이름 (은행·택배사·사유) */
	public record Code(String code, String name) {
	}

	// ---------------------------------------------------------------- 신청 화면

	/**
	 * 신청할 상품
	 *
	 * @param claimable 지금 신청할 수 있는 수량 (주문 수량 − 취소 − 진행 중·완료된 반품·교환)
	 * @param unitPrice 판매가 + 추가 금액
	 */
	public record Item(int itemNo, String brandId, String brandNameEn, String productCode, String productName, String option,
			int quantity, int claimable, long unitPrice, long listAmount, long amount, String imageUrl, String statusText) {
	}

	public record ExchangeOption(int optionNo, String colorName, String sizeLabel, boolean soldOut) {
	}

	/**
	 * 반품 수량별 예상 환불 (브랜드 검수 뒤 실제 환불과 같은 계산: ReturnRefundService)
	 *
	 * @param shippingDeduct 반품하면 무료 배송 기준 아래로 떨어져 빼는 처음 배송비 (고객 사유일 때만)
	 * @param couponDeduct   남은 상품 금액이 쿠폰 최소 주문 금액 아래로 떨어져 회수하는 할인 (고객 사유일 때만)
	 * @param shippingRefund 브랜드 상품을 모두 반품해 돌려주는 배송비 (판매자 사유일 때만)
	 * @param customerRefund 고객 사유 환불액 (반품 배송비까지 뺀 금액)
	 * @param sellerRefund   판매자 사유 환불액
	 * @param earnCancel     구매 확정한 상품이면 회수할 구매 적립 포인트 (보유 포인트까지만)
	 */
	public record Estimate(int qty, long productAmount, long discountAmount, long pointAmount, long shippingDeduct, long couponDeduct,
			long shippingRefund, long customerRefund, long sellerRefund, int earnCancel) {
	}

	public record Address(String name, String phone, String zipcode, String address1, String address2) {
	}

	public record RefundAccount(String bankName, String accountNo, String holder, LocalDate verifiedOn) {
	}

	/**
	 * @param customerReasonOpen 고객 사유(단순 변심·사이즈·색상·기타)로 신청할 수 있는 기한 안인지 (배송 완료 후 7일, 구매 확정 전)
	 * @param confirmed          구매 확정한 상품 (판매자 사유만 신청할 수 있음)
	 * @param sellerDeadline     판매자 사유(불량·파손·오배송·지연) 신청 기한 (배송 완료 후 90일)
	 * @param needsAccount       반품 환불을 계좌로 해야 함 (가상계좌 결제 등)
	 */
	public record Form(MyOrderView.Summary summary, String orderNo, LocalDateTime orderedAt, Item item, LocalDateTime deliveredAt,
			LocalDate customerDeadline, LocalDate sellerDeadline, boolean customerReasonOpen, boolean confirmed, List<Code> reasons,
			List<String> sellerReasons, long returnFee, long exchangeFee, Address returnAddress, List<ExchangeOption> exchangeOptions,
			List<Estimate> estimates, Address pickup, boolean needsAccount, String accountReason, RefundAccount refundAccount,
			List<Code> banks, List<Code> carriers, OrderSheetView.Toss toss) {
	}

	/** 신청 결과: 교환 배송비를 결제해야 하면 결제창 값 */
	public record Started(String orderNo, int claimNo, PaymentStart payment) {
	}

	// ---------------------------------------------------------------- 신청 내역

	public record Line(int itemNo, String productCode, String productName, String option, int quantity, Integer acceptedQuantity,
			String exchangeOption, String imageUrl) {
	}

	public record Step(LocalDateTime at, String statusText, String actorText, String reason) {
	}

	/**
	 * @param feeWaiting 교환 배송비를 아직 결제하지 않음 (30분 안에 결제하지 않으면 자동 철회)
	 * @param feeText    "왕복 6,000원 결제 완료" 같은 배송비 안내 (없으면 null)
	 * @param accountReason 계좌로 환불해야 하는 비회원의 진행 중인 반품이면 그 이유(환불 계좌를 넣거나 바꿀 수 있음), 아니면 null
	 * @param refundAccount 그 신청에 넣어 둔 환불 계좌 (끝 4자리만, 없으면 null)
	 */
	public record Claim(String orderNo, int claimNo, String claimType, String typeText, String status, String statusText,
			LocalDateTime createdAt, String brandNameEn, String reasonText, String faultText, long fee, String feeText,
			boolean feeWaiting, String pickupText, String carrierName, String invoiceNo, String rejectReason, long refundAmount,
			List<Line> lines, List<Step> steps, boolean canWithdraw, boolean canPay, boolean canInvoice, String accountReason,
			RefundAccount refundAccount) {
	}

	public record CancelRequest(String orderNo, int cancelRequestNo, String status, String statusText, LocalDateTime createdAt,
			String brandNameEn, String reasonText, String rejectReason, long refundAmount, long pointRefund, boolean canWithdraw,
			List<Line> lines, String accountReason, RefundAccount refundAccount) {
	}

	public record Page(MyOrderView.Summary summary, List<Claim> claims, List<CancelRequest> cancels, List<Code> carriers,
			OrderSheetView.Toss toss, List<Code> banks) {
	}
}
