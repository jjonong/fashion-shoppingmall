package com.fashionmall.benefit.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.benefit.mapper.CouponMapper;
import com.fashionmall.benefit.mapper.MemberPointMapper;

/**
 * 날짜가 되면 처리하는 혜택: 1년 지난 적립 포인트 소멸, 기한이 지난 쿠폰 만료, 생일 쿠폰.
 * 서버가 꺼져 있던 날이 있어도 다음에 켤 때 이어서 처리하고, 여러 번 돌려도 결과가 같다.
 */
@Service
public class BenefitScheduleService {

	/** 서버가 꺼져 있었어도 생일이 이 날수 안이면 쿠폰을 줌 (생일 당일 포함) */
	static final int BIRTHDAY_CATCH_UP_DAYS = 7;
	/** 생일 쿠폰은 이 날수 안에 받은 적이 있으면 다시 주지 않음 (연말연시 생일이 늦게 발급돼도 해마다 한 번이 되게 1년보다 짧게) */
	static final int BIRTHDAY_ONCE_DAYS = 300;
	static final int CHUNK = 1000;

	private static final DateTimeFormatter MONTH_DAY = DateTimeFormatter.ofPattern("MM-dd");

	private final MemberPointMapper pointMapper;
	private final CouponMapper couponMapper;
	private final PointService pointService;
	private final CouponIssueService couponService;
	private final Clock clock;

	public BenefitScheduleService(MemberPointMapper pointMapper, CouponMapper couponMapper, PointService pointService,
			CouponIssueService couponService, Clock clock) {
		this.pointMapper = pointMapper;
		this.couponMapper = couponMapper;
		this.pointService = pointService;
		this.couponService = couponService;
		this.clock = clock;
	}

	/** 소멸할 적립 포인트가 있는 회원 */
	@Transactional(readOnly = true)
	public List<String> findPointExpiryMembers() {
		return pointMapper.findMembersToExpire(LocalDateTime.now(clock));
	}

	/** 한 회원의 기한이 지난 적립 포인트를 소멸. 소멸한 포인트 */
	@Transactional
	public int expirePoints(String memberId) {
		return pointService.expire(memberId, LocalDateTime.now(clock));
	}

	/** 기한이 지난 쿠폰을 만료 상태로 (한 번에 1,000장까지, 바뀐 장 수) */
	@Transactional
	public int expireCoupons() {
		return couponMapper.expireOverdue(LocalDateTime.now(clock), CHUNK);
	}

	/** 생일이 오늘이거나 며칠 안에 지난 이용 중인 회원 (생일 쿠폰이 없으면 빈 목록) */
	@Transactional(readOnly = true)
	public List<String> findBirthdayMembers() {
		LocalDateTime now = LocalDateTime.now(clock);
		if (couponMapper.findAutoIssue(CouponIssueService.AUTO_BIRTHDAY, now).isEmpty()) {
			return List.of();
		}
		return couponMapper.findBirthdayMembers(birthdays(now.toLocalDate()), now.minusDays(BIRTHDAY_ONCE_DAYS));
	}

	@Transactional
	public int issueBirthday(String memberId) {
		LocalDateTime now = LocalDateTime.now(clock);
		return couponService.issueAuto(memberId, CouponIssueService.AUTO_BIRTHDAY, now.minusDays(BIRTHDAY_ONCE_DAYS), now);
	}

	/** 쿠폰을 줄 생일(월-일). 2월 29일생은 평년이면 2월 28일에 */
	static Set<String> birthdays(LocalDate today) {
		Set<String> days = new LinkedHashSet<>();
		for (int i = 0; i < BIRTHDAY_CATCH_UP_DAYS; i++) {
			LocalDate d = today.minusDays(i);
			days.add(d.format(MONTH_DAY));
			if (d.getMonthValue() == 2 && d.getDayOfMonth() == 28 && !d.isLeapYear()) {
				days.add("02-29");
			}
		}
		return days;
	}
}
