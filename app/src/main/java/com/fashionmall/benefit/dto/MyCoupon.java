package com.fashionmall.benefit.dto;

import java.time.LocalDateTime;

/**
 * 내 쿠폰 한 장 (열 순서 = 생성자 순서)
 *
 * @param orderNo 쓴 주문 (사용했고 돌려받지 않았을 때)
 */
public record MyCoupon(int memberCouponNo, String couponCode, String couponName, String couponType, String discountType,
		int discountValue, Long maxDiscountAmount, long minOrderAmount, String brandNameEn, String status, LocalDateTime expiresAt,
		LocalDateTime usedAt, LocalDateTime issuedAt, String orderNo) {
}
