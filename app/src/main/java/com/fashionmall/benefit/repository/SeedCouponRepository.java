package com.fashionmall.benefit.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Repository;

import com.fashionmall.benefit.domain.Coupon;
import com.fashionmall.benefit.domain.CouponTarget;
import com.fashionmall.common.seed.SeedStore;

/** 쿠폰 조회: 기초 데이터 구현 */
@Repository
public class SeedCouponRepository implements CouponRepository {

	private final SeedStore seed;

	public SeedCouponRepository(SeedStore seed) {
		this.seed = seed;
	}

	@Override
	public List<Coupon> findIssuing(LocalDateTime now) {
		return seed.rows("coupon", Coupon.class).stream().filter(c -> "ACTIVE".equals(c.getStatus()))
				.filter(c -> c.getIssueStartAt() == null || !c.getIssueStartAt().isAfter(now))
				.filter(c -> c.getIssueEndAt() == null || !c.getIssueEndAt().isBefore(now)).toList();
	}

	@Override
	public List<CouponTarget> findTargets(String couponCode) {
		return seed.rows("coupon_target", CouponTarget.class).stream().filter(t -> t.getCouponCode().equals(couponCode)).toList();
	}
}
