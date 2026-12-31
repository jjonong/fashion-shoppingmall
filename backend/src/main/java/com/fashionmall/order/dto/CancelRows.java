package com.fashionmall.order.dto;

import com.fashionmall.order.domain.OrderItem;

/** 주문 취소 조회 줄 (resources/mapper/order/CancelMapper.xml) */
public final class CancelRows {

	private CancelRows() {
	}

	/** 주문 상세 + 이미 취소한 수량(완료된 결제 취소 상세) + 진행 중 취소 신청 수량 + 송장이 붙은 출고가 있는지 */
	public static class ItemRow extends OrderItem {
		private int cancelledQty;
		private int requestedQty;
		private boolean shippedOut;

		public int getCancelledQty() { return cancelledQty; }
		public void setCancelledQty(int cancelledQty) { this.cancelledQty = cancelledQty; }
		public int getRequestedQty() { return requestedQty; }
		public void setRequestedQty(int requestedQty) { this.requestedQty = requestedQty; }
		public boolean isShippedOut() { return shippedOut; }
		public void setShippedOut(boolean shippedOut) { this.shippedOut = shippedOut; }

		/** 지금 취소할 수 있는 수량 */
		public int cancellable() {
			boolean open = "ORDERED".equals(getStatus()) || "PREPARING".equals(getStatus());
			return open && !shippedOut ? Math.max(0, getQuantity() - cancelledQty - requestedQty) : 0;
		}
	}

	/** 아직 돌려주지 않은 주문 쿠폰 사용 + 쿠폰 이름·유형·최소 주문 금액 */
	public record CouponRow(int useNo, String memberId, int memberCouponNo, String couponName, String couponType, long minOrderAmount,
			long discountAmount) {
	}

	/** 쿠폰 배분과 회수 당시의 누적 취소 수량. recoveredTotal은 같은 결제 번호의 모든 쿠폰을 합한 실제 회수액이다. */
	public record AllocRow(int itemNo, int useNo, long discountAmount, Integer cancelPaymentNo, int qtyAtRecovery, long recoveredTotal) {
	}

	/** 취소 신청 상세 한 줄 */
	public record RequestPick(int itemNo, int quantity) {
	}

	/** 브랜드 상품 줄에 이미 돌려준·뺀 배송비 합계 */
	public record ShippingDone(long refunded, long deducted) {
	}
}
