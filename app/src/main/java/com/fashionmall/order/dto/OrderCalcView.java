package com.fashionmall.order.dto;

import java.util.List;

/**
 * 주문서 금액 (배송지·쿠폰·포인트를 바꿀 때마다 서버가 다시 계산).
 *
 * @param extraAreaName 배송지가 제주·도서산간이면 지역 이름 (추가 배송비)
 * @param pointMax      쓸 수 있는 최대 포인트
 */
public record OrderCalcView(List<Brand> brands, List<Line> lines, List<Coupon> coupons, long listAmount, long productAmount,
		long couponDiscount, long pointAmount, int pointMax, long shippingFee, long payAmount, long earnPoint, String extraAreaName) {

	public record Brand(String brandId, long productAmount, long shippingFee, long extraShippingFee, long freeShippingLeft) {
	}

	public record Line(String key, long discount, long point, int earnPoint) {
	}

	/** @param shippingBrandId 배송비 쿠폰이면 할인받은 브랜드 */
	public record Coupon(int memberCouponNo, String couponType, String couponName, long discount, String shippingBrandId) {
	}
}
