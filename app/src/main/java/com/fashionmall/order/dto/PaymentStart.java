package com.fashionmall.order.dto;

/**
 * 결제창을 열 값 (결제위젯 requestPayment): 결제사 주문 아이디, 금액, 주문 이름, 구매자 정보.
 *
 * @param orderId 주문 번호-결제 번호-확인값 (승인 시도마다 다름)
 */
public record PaymentStart(String orderNo, String orderId, long amount, String orderName, String customerName,
		String customerEmail, String customerMobilePhone) {
}
