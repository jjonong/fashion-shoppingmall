package com.fashionmall.product.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.Scheduled;

/** 재입고 알림 배치: 1분마다 (테스트에서는 끔) */
@Configuration
@ConditionalOnProperty(name = "fashionmall.restock.job.enabled", havingValue = "true")
public class RestockAlertJob {

	private static final Logger log = LoggerFactory.getLogger(RestockAlertJob.class);

	private final RestockAlertService service;

	public RestockAlertJob(RestockAlertService service) {
		this.service = service;
	}

	@Scheduled(fixedDelay = 60_000, initialDelay = 40_000)
	public void run() {
		try {
			int sent = service.notifyRestocked();
			if (sent > 0) {
				log.info("재입고 알림 {}건 보냄(연습용: 발송일시만 기록)", sent);
			}
		} catch (RuntimeException e) {
			log.warn("재입고 알림 배치 실패", e);
		}
	}
}
