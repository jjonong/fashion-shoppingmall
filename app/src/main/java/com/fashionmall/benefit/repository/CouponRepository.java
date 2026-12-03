package com.fashionmall.benefit.repository;

import java.time.LocalDateTime;
import java.util.List;

import com.fashionmall.benefit.domain.Coupon;
import com.fashionmall.benefit.domain.CouponTarget;

/** 쿠폰 조회 */
public interface CouponRepository {

	/** 지금 발급 중인 쿠폰: 상태 ACTIVE이고 발급 기간 안 */
	List<Coupon> findIssuing(LocalDateTime now);

	/** 쿠폰 적용 대상(행이 없으면 전체 상품) */
	List<CouponTarget> findTargets(String couponCode);
}
