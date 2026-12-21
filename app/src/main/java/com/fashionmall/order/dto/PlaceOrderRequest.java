package com.fashionmall.order.dto;

import java.util.List;

import com.fashionmall.order.service.OrderPricing;

/**
 * 결제하기: 주문서 키 + 배송지(저장된 배송지 번호 또는 새 배송지) + 쿠폰·포인트 + 결제 수단 + 동의한 주문 약관.
 * 금액은 받지 않고 서버가 다시 계산한다.
 */
public record PlaceOrderRequest(String sheetKey, Integer addressNo, NewAddress newAddress, String deliveryRequest,
		OrderPricing.Choice coupons, Integer point, PayMethodPick payMethod, List<String> agreedTerms) {

	/**
	 * 새 배송지.
	 *
	 * @param save       회원 배송지로 저장
	 * @param makeDefault 기본 배송지로 (저장할 때만)
	 */
	public record NewAddress(String addressName, String recipientName, String phone, String zipcode, String address1,
			String address2, boolean save, boolean makeDefault) {
	}
}
