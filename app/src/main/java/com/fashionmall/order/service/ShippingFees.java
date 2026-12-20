package com.fashionmall.order.service;

import com.fashionmall.brand.domain.BrandShippingPolicy;

/**
 * 브랜드 배송비 계산 (브랜드 배송 정책): 기본 배송비, 브랜드 상품 금액 합계가 무료 배송 기준 이상이면 0.
 * 제주·도서산간 추가 배송비는 배송지가 정해지는 주문서에서 더한다. 장바구니와 주문서가 같이 씀.
 */
public final class ShippingFees {

	private ShippingFees() {
	}

	/** @param productAmount 이 브랜드에서 살 상품 금액 합계 (0이면 살 것이 없어 배송비도 0) */
	public static long baseFee(BrandShippingPolicy policy, long productAmount) {
		if (policy == null || productAmount <= 0 || policy.getBaseShippingFee() == 0) {
			return 0;
		}
		Long min = policy.getFreeShippingMinAmount();
		return min != null && productAmount >= min ? 0 : policy.getBaseShippingFee();
	}

	/** 무료 배송까지 남은 금액 (배송비가 붙고 기준이 있을 때만, 아니면 0) */
	public static long freeShippingLeft(BrandShippingPolicy policy, long productAmount) {
		if (baseFee(policy, productAmount) == 0 || policy.getFreeShippingMinAmount() == null) {
			return 0;
		}
		return policy.getFreeShippingMinAmount() - productAmount;
	}
}
