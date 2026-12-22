package com.fashionmall.order.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.fashionmall.delivery.dto.ClaimView;

/** 결제 후 주문 취소 화면 */
public final class CancelView {

	private CancelView() {
	}

	/** 주문 브랜드 (화면의 묶음 순서) */
	public record Brand(String brandId, String brandNameEn) {
	}

	/** 주문 상품 한 줄: 취소할 수 있는 수량(0이면 고를 수 없음)과 이유 */
	public record Line(int itemNo, String brandId, String productCode, String productName, String option, String imageUrl, int quantity,
			int cancellable, long unitPrice, String statusText, boolean preparing, String blockedText) {
	}

	/** 취소 화면: 주문의 모든 상품, 처음 고른 줄(주문 상세에서 고른 상품 또는 취소할 수 있는 상품 전체) */
	public record Form(MyOrderView.Summary summary, String orderNo, LocalDateTime orderedAt, List<Brand> brands, List<Line> lines,
			List<Integer> picked, List<ClaimView.Code> reasons, boolean needsAccount, String accountReason, ClaimView.RefundAccount refundAccount,
			List<ClaimView.Code> banks, String refundTo) {
	}

	/** 브랜드 하나의 예상 환불 (취소 신청 1건) */
	public record BrandEstimate(String brandId, String brandNameEn, long productAmount, long refundAmount, long pointRefund,
			boolean needsApproval) {
	}

	/** 예상 환불 (고른 줄·사유로 다시 계산): 합계 + 브랜드별(처리 순서), 바로 취소할 브랜드가 있는지·브랜드 확인이 필요한 브랜드가 있는지 */
	public record Estimate(long productAmount, long discountAmount, long pointAmount, long shippingRefund, long shippingDeduct,
			long couponDeduct, long refundAmount, long pointRefund, boolean needsApproval, boolean immediate, List<BrandEstimate> brands,
			List<String> notes) {
	}

	/** 브랜드 하나의 처리 결과 */
	public record Part(String brandId, String brandNameEn, int cancelRequestNo, boolean completed, long refundAmount, long pointRefund) {
	}

	/**
	 * 취소 결과: 브랜드마다 바로 취소 완료(환불까지) 또는 브랜드 확인을 기다리는 신청. 앞 브랜드를 처리한 뒤 다음 브랜드가 실패하면
	 * 앞 브랜드는 그대로 두고 failed에 문장 (cancelRequestNo는 첫 신청)
	 */
	public record Done(String orderNo, int cancelRequestNo, boolean completed, long refundAmount, long pointRefund, List<Part> parts,
			String failed) {
	}
}
