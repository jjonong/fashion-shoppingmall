package com.fashionmall.order.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.fashionmall.delivery.dto.ClaimView;

/** 결제 후 주문 취소 화면 */
public final class CancelView {

	private CancelView() {
	}

	/** 브랜드 상품 한 줄: 취소할 수 있는 수량(0이면 고를 수 없음)과 이유 */
	public record Line(int itemNo, String productCode, String productName, String option, String imageUrl, int quantity, int cancellable,
			long unitPrice, String statusText, boolean preparing, String blockedText) {
	}

	/** 취소 화면 (신청 1건 = 주문 브랜드 1개) */
	public record Form(MyOrderView.Summary summary, String orderNo, LocalDateTime orderedAt, String brandId, String brandNameEn,
			List<Line> lines, int pickItemNo, List<ClaimView.Code> reasons, boolean needsAccount, String accountReason,
			ClaimView.RefundAccount refundAccount, List<ClaimView.Code> banks, String refundTo) {
	}

	/** 예상 환불 (고른 줄·사유로 다시 계산) */
	public record Estimate(long productAmount, long discountAmount, long pointAmount, long shippingRefund, long shippingDeduct,
			long couponDeduct, long refundAmount, long pointRefund, boolean needsApproval, List<String> notes) {
	}

	/** 신청 결과: 바로 취소 완료(환불까지)이거나 브랜드 확인을 기다리는 신청 */
	public record Done(String orderNo, int cancelRequestNo, boolean completed, long refundAmount, long pointRefund) {
	}
}
