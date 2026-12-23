package com.fashionmall.order.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

import com.fashionmall.order.domain.OrderItem;

/**
 * 배치: 10분마다 배송 완료 7일이 지난 상품을 구매 확정 (적립 예정 포인트 지급, 정산 대상이 됨).
 * 상품마다 따로 트랜잭션이라 하나가 실패해도 나머지는 진행. 테스트에서는 끔.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "fashionmall.order.auto-confirm-job.enabled", havingValue = "true")
public class AutoConfirmJob {

	private static final Logger log = LoggerFactory.getLogger(AutoConfirmJob.class);

	private final MyOrderService service;

	public AutoConfirmJob(MyOrderService service) {
		this.service = service;
	}

	@Scheduled(fixedDelay = 600_000, initialDelay = 45_000)
	public void run() {
		for (OrderItem i : service.findAutoConfirmable()) {
			try {
				if (service.autoConfirm(i.getOrderNo(), i.getItemNo())) {
					log.info("자동 구매 확정: {}-{}", i.getOrderNo(), i.getItemNo());
				}
			} catch (RuntimeException e) {
				log.warn("자동 구매 확정 실패: {}-{}", i.getOrderNo(), i.getItemNo(), e);
			}
		}
	}
}
