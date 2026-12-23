package com.fashionmall.order.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 주문 결과 (주문 완료 · 결제 실패 뒤 다시 결제 화면).
 *
 * @param status      주문 상태 PAYMENT_WAITING/PAID/CANCELLED
 * @param payment     마지막 결제 시도 (없으면 null)
 * @param guest       비회원 주문 (주문 상세를 비회원 주소로)
 * @param toss        다시 결제할 때 쓸 결제위젯 키 (결제 대기 주문만, 아니면 null)
 */
public record OrderResultView(String orderNo, String status, LocalDateTime orderedAt, LocalDateTime paidAt, List<Item> items,
		long productAmount, long discountAmount, long pointAmount, long shippingFee, long payAmount, long earnPoint, Delivery delivery,
		Payment payment, OrderSheetView.Toss toss, boolean guest) {

	public record Item(String productCode, String productName, String brandNameEn, String option, int quantity, String imageUrl) {
	}

	public record Delivery(String recipientName, String zipcode, String address1, String address2, String deliveryRequest) {
	}

	/**
	 * @param method      결제 수단 이름 (신용·체크카드, 카카오페이 …)
	 * @param detail      카드사·마스킹 번호·할부·승인번호 같은 설명
	 * @param status      WAITING/COMPLETED/FAILED
	 * @param failReason  실패면 사유
	 * @param vaccount    가상계좌 입금 대기면 계좌 정보
	 */
	public record Payment(String method, String detail, String status, String failReason, Vaccount vaccount) {
	}

	public record Vaccount(String bankName, String accountNo, LocalDateTime depositDueAt) {
	}
}
