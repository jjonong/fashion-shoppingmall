package com.fashionmall.brand.service;

import java.time.YearMonth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * 정산 집계 배치: 지난달 정산서가 없는 입점사만 만든다. 매월 1일 한 번이 아니라 1시간마다 확인해서,
 * 1일에 서버가 꺼져 있었어도 다음에 켰을 때 만들어진다(이미 있으면 아무 일도 안 함). 테스트에서는 끔.
 */
@Configuration
@ConditionalOnProperty(name = "fashionmall.settlement.job.enabled", havingValue = "true")
public class SettlementJob {

	private static final Logger log = LoggerFactory.getLogger(SettlementJob.class);

	private final SettlementService service;

	public SettlementJob(SettlementService service) {
		this.service = service;
	}

	@Scheduled(fixedDelay = 3_600_000, initialDelay = 60_000)
	public void run() {
		YearMonth month = service.lastMonth();
		for (String sellerId : service.pendingSellers()) {
			try {
				if (service.calculate(sellerId, month)) {
					log.info("정산 집계: {} {}", sellerId, month);
				}
			} catch (RuntimeException e) {
				log.warn("정산 집계 실패: {} {}", sellerId, month, e);
			}
		}
	}
}
