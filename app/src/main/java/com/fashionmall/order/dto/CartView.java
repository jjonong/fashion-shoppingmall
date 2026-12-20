package com.fashionmall.order.dto;

import java.util.List;

/**
 * 장바구니 화면: 브랜드 묶음 + 고른 상품의 합계 (쿠폰·포인트는 주문서에서).
 *
 * @param lineCount     담긴 줄 수 (헤더 표시)
 * @param selectedCount 고른 주문 가능 줄 수
 * @param payAmount     결제 예정 금액 = 상품 금액 + 배송비
 */
public record CartView(List<CartGroup> groups, int lineCount, int selectedCount, long productAmount, long shippingFee,
		long payAmount) {
}
