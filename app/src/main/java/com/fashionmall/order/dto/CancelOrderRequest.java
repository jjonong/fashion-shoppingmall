package com.fashionmall.order.dto;

import java.util.List;

import com.fashionmall.delivery.dto.ClaimRequest;

/** 주문 취소 (고른 상품 줄과 수량: 여러 브랜드 가능, 사유, 계좌 환불이면 환불 계좌) */
public record CancelOrderRequest(String orderNo, List<Pick> lines, String reasonType, String reason, ClaimRequest.Account refundAccount) {

	public record Pick(Integer itemNo, Integer quantity) {
	}
}
