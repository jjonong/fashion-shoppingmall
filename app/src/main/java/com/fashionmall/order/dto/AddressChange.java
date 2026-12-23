package com.fashionmall.order.dto;

/**
 * 주문 배송지 변경 입력: 저장된 배송지 번호(회원만) 또는 직접 입력.
 * 연락처를 비우면 지금 연락처를 그대로 쓴다(화면에는 가린 번호만 보여서). 운영자는 받는 분 이름도 비우면 그대로.
 */
public record AddressChange(Integer addressNo, String recipientName, String phone, String zipcode, String address1, String address2,
		String deliveryRequest) {
}
