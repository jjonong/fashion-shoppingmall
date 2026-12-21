package com.fashionmall.order.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * 배치: 1분마다 시간이 지난 결제 대기 주문을 취소 (결제창 이탈 30분, 가상계좌 입금 기한). 주문마다 따로 트랜잭션이라 하나가 실패해도 나머지는 진행.
 * 테스트에서는 끔(fashionmall.order.expiry-job.enabled=false).
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "fashionmall.order.expiry-job.enabled", havingValue = "true")
public class OrderExpiryJob {

	private static final Logger log = LoggerFactory.getLogger(OrderExpiryJob.class);

	private final OrderCancelService cancelService;

	public OrderExpiryJob(OrderCancelService cancelService) {
		this.cancelService = cancelService;
	}

	@Scheduled(fixedDelay = 60_000, initialDelay = 30_000)
	public void run() {
		for (String orderNo : cancelService.findExpired()) {
			try {
				if (cancelService.cancelExpired(orderNo)) {
					log.info("결제 대기 주문 자동 취소: {}", orderNo);
				}
			} catch (RuntimeException e) {
				log.warn("결제 대기 주문 자동 취소 실패: {}", orderNo, e);
			}
		}
	}
}
