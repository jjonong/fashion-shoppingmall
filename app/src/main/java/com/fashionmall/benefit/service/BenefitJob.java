package com.fashionmall.benefit.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 배치: 1시간마다 포인트 소멸 · 쿠폰 만료 · 생일 쿠폰. 회원마다 따로 트랜잭션. 테스트에서는 끔. */
@Component
@ConditionalOnProperty(name = "fashionmall.benefit.job.enabled", havingValue = "true")
public class BenefitJob {

	private static final Logger log = LoggerFactory.getLogger(BenefitJob.class);

	private final BenefitScheduleService service;

	public BenefitJob(BenefitScheduleService service) {
		this.service = service;
	}

	@Scheduled(fixedDelay = 3_600_000, initialDelay = 50_000)
	public void run() {
		int points = 0;
		for (String memberId : service.findPointExpiryMembers()) {
			try {
				points += service.expirePoints(memberId);
			} catch (RuntimeException e) {
				log.warn("포인트 소멸 실패: {}", memberId, e);
			}
		}
		int coupons = 0;
		try {
			int n;
			do {
				n = service.expireCoupons();
				coupons += n;
			} while (n == BenefitScheduleService.CHUNK);
		} catch (RuntimeException e) {
			log.warn("쿠폰 만료 처리 실패", e);
		}
		int birthday = 0;
		for (String memberId : service.findBirthdayMembers()) {
			try {
				birthday += service.issueBirthday(memberId);
			} catch (RuntimeException e) {
				log.warn("생일 쿠폰 발급 실패: {}", memberId, e);
			}
		}
		if (points + coupons + birthday > 0) {
			log.info("혜택 배치: 포인트 {}P 소멸, 쿠폰 {}장 만료, 생일 쿠폰 {}장 발급", points, coupons, birthday);
		}
	}
}
