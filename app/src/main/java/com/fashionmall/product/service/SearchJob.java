package com.fashionmall.product.service;

import java.time.Clock;
import java.time.LocalDateTime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 검색 배치 (매일 새벽 4시): 90일 지난 검색 기록 삭제, 연관 검색어 다시 계산.
 * 연관 검색어 계산은 fashionmall.search.related-job.enabled=true일 때만:
 * 기초 데이터의 검색 기록이 2026년 11월이라 지금 날짜로 다시 세면 예시 연관 검색어가 모두 사라지기 때문(실제 기록이 쌓이면 켬).
 */
@Component
@ConditionalOnProperty(name = "fashionmall.search.job.enabled", havingValue = "true")
public class SearchJob {

	private static final Logger log = LoggerFactory.getLogger(SearchJob.class);

	private final SearchService searchService;
	private final Clock clock;
	private final boolean relatedEnabled;

	public SearchJob(SearchService searchService, Clock clock, @Value("${fashionmall.search.related-job.enabled:false}") boolean relatedEnabled) {
		this.searchService = searchService;
		this.clock = clock;
		this.relatedEnabled = relatedEnabled;
	}

	@Scheduled(cron = "0 0 4 * * *", zone = "Asia/Seoul")
	public void run() {
		int deleted = searchService.deleteOldLogs();
		if (deleted > 0) {
			log.info("검색 기록 {}건 삭제 (90일 지남)", deleted);
		}
		if (relatedEnabled) {
			searchService.recomputeRelated(LocalDateTime.now(clock));
		}
	}

}
