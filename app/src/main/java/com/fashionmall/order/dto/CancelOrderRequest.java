package com.fashionmall.order.dto;

import java.util.List;

import com.fashionmall.delivery.dto.ClaimRequest;

/** 주문 취소 신청 (한 브랜드의 상품 줄과 수량, 사유, 계좌 환불이면 환불 계좌) */
public record CancelOrderRequest(String orderNo, String brandId, List<Pick> lines, String reasonType, String reason,
		ClaimRequest.Account refundAccount) {

	public record Pick(Integer itemNo, Integer quantity) {
	}
}
