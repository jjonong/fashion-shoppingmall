package com.fashionmall.order.dto;

import java.util.List;

/**
 * 장바구니의 브랜드 묶음: 배송비는 브랜드마다 (주문 브랜드와 같은 단위).
 *
 * @param productAmount       고른 주문 가능 줄의 금액 합계
 * @param shippingFee         이 묶음의 배송비 (고른 줄이 없으면 0, 제주·도서산간 추가는 배송지를 정하는 주문서에서)
 * @param baseShippingFee     브랜드 기본 배송비
 * @param freeShippingMinAmount 무료 배송 기준 금액 (없으면 null)
 * @param freeShippingLeft    무료 배송까지 남은 금액 (배송비가 붙을 때만, 아니면 0)
 */
public record CartGroup(String brandId, String brandNameEn, String brandNameKo, List<CartLine> lines, long productAmount, long shippingFee,
		long baseShippingFee, Long freeShippingMinAmount, long freeShippingLeft) {
}
