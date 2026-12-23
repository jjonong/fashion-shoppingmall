package com.fashionmall.common.privacy;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 개인정보 자동 파기 배치: 켠 지 1분 뒤부터 6시간마다 (새벽 한 번이면 그때 서버가 꺼져 있을 때 건너뜀) */
@Component
@ConditionalOnProperty(name = "fashionmall.privacy.retention-job.enabled", havingValue = "true")
public class RetentionJob {

	private static final Logger log = LoggerFactory.getLogger(RetentionJob.class);

	private final RetentionService service;
	private final Clock clock;

	public RetentionJob(RetentionService service, Clock clock) {
		this.service = service;
		this.clock = clock;
	}

	@Scheduled(initialDelay = 1, fixedDelay = 360, timeUnit = TimeUnit.MINUTES)
	public void run() {
		Map<String, Integer> done = service.purge(LocalDateTime.now(clock));
		if (!done.isEmpty()) {
			log.info("보관 기간이 지난 개인정보 파기: {}", done);
		}
	}

}
