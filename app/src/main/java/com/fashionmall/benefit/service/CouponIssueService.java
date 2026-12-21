package com.fashionmall.benefit.service;

import java.time.LocalDateTime;
import java.time.LocalTime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.benefit.domain.Coupon;
import com.fashionmall.benefit.domain.MemberCoupon;
import com.fashionmall.benefit.mapper.CouponMapper;

/**
 * 쿠폰 자동 발급 (혜택 · 쿠폰). 지금은 가입 쿠폰만(자동 발급 유형 JOIN): 가입 트랜잭션 안에서 발급 중인 가입 쿠폰을 한 장씩.
 * 만료일시는 발급 때 고정(사용 가능 일수면 발급일 + 일수의 23:59:59, 아니면 쿠폰의 사용 종료일시).
 * 선착순 수량이 다 찼거나 회원당 발급 수를 채운 쿠폰은 건너뜀.
 */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class CouponIssueService {

	public static final String AUTO_JOIN = "JOIN";

	private final CouponMapper couponMapper;

	public CouponIssueService(CouponMapper couponMapper) {
		this.couponMapper = couponMapper;
	}

	/** @return 발급한 장 수 */
	public int issueJoinCoupons(String memberId, LocalDateTime now) {
		int issued = 0;
		for (Coupon c : couponMapper.findAutoIssue(AUTO_JOIN, now)) {
			if (couponMapper.countIssuedTo(memberId, c.getCouponCode()) >= c.getPerMemberLimit()) {
				continue;
			}
			if (couponMapper.increaseIssued(c.getCouponCode()) == 0) {
				continue; // 선착순 소진
			}
			MemberCoupon mc = new MemberCoupon();
			mc.setMemberId(memberId);
			mc.setMemberCouponNo(couponMapper.nextMemberCouponNo(memberId));
			mc.setCouponCode(c.getCouponCode());
			mc.setExpiresAt(c.getValidDays() != null
					? now.toLocalDate().plusDays(c.getValidDays()).atTime(LocalTime.of(23, 59, 59))
					: c.getValidEndAt());
			mc.setCreatedBy("SYSTEM");
			mc.setUpdatedBy("SYSTEM");
			couponMapper.insertMemberCoupon(mc);
			issued++;
		}
		return issued;
	}
}
