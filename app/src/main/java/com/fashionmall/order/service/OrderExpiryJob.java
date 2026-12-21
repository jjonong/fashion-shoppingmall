package com.fashionmall.order.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

import com.fashionmall.delivery.domain.DeliveryClaim;
import com.fashionmall.delivery.service.ClaimService;

/**
 * 배치: 1분마다 시간이 지난 결제 대기 주문을 취소 (결제창 이탈 30분, 가상계좌 입금 기한),
 * 교환 배송비를 30분 안에 결제하지 않은 반품·교환 신청을 철회. 주문마다 따로 트랜잭션이라 하나가 실패해도 나머지는 진행.
 * 테스트에서는 끔(fashionmall.order.expiry-job.enabled=false).
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "fashionmall.order.expiry-job.enabled", havingValue = "true")
public class OrderExpiryJob {

	private static final Logger log = LoggerFactory.getLogger(OrderExpiryJob.class);

	private final OrderCancelService cancelService;
	private final ClaimService claimService;

	public OrderExpiryJob(OrderCancelService cancelService, ClaimService claimService) {
		this.cancelService = cancelService;
		this.claimService = claimService;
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
		for (DeliveryClaim c : claimService.findFeeExpired()) {
			try {
				if (claimService.withdrawFeeExpired(c.getOrderNo(), c.getClaimNo())) {
					log.info("교환 배송비 미결제 신청 자동 철회: {}-{}", c.getOrderNo(), c.getClaimNo());
				}
			} catch (RuntimeException e) {
				log.warn("교환 신청 자동 철회 실패: {}-{}", c.getOrderNo(), c.getClaimNo(), e);
			}
		}
	}
}
