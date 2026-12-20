package com.fashionmall.order.dto;

import java.util.List;

/**
 * 장바구니 화면: 브랜드 묶음 + 고른 상품의 합계 (쿠폰·포인트는 주문서에서).
 *
 * @param lineCount     담긴 줄 수 (헤더 표시)
 * @param selectedCount 고른 주문 가능 줄 수
 * @param listAmount    고른 줄의 정가 기준 금액 (정가 − 상품 금액 = 상품 할인)
 * @param productAmount 고른 줄의 상품 금액 (판매가 + 추가 금액) × 수량, 주문의 상품 금액과 같은 기준
 * @param payAmount     결제 예정 금액 = 상품 금액 + 배송비
 */
public record CartView(List<CartGroup> groups, int lineCount, int selectedCount, long listAmount, long productAmount, long shippingFee,
		long payAmount) {
}
