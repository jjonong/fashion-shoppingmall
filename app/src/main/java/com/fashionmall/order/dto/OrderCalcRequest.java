package com.fashionmall.order.dto;

import com.fashionmall.order.service.OrderPricing;

/** 주문서 금액 다시 계산: 배송지 우편번호(제주·도서산간 추가 배송비), 고른 쿠폰, 쓸 포인트 */
public record OrderCalcRequest(String zipcode, OrderPricing.Choice coupons, Integer point) {
}
