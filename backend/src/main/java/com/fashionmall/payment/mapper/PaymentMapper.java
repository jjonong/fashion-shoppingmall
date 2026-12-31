package com.fashionmall.payment.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.fashionmall.payment.domain.Payment;
import com.fashionmall.payment.domain.PaymentCard;
import com.fashionmall.payment.domain.PaymentVaccount;

/** 결제 원장·카드·가상계좌 (resources/mapper/payment/PaymentMapper.xml) */
@Mapper
public interface PaymentMapper {

	int nextPaymentNo(String orderNo);

	void insert(Payment payment);

	Payment find(@Param("orderNo") String orderNo, @Param("paymentNo") int paymentNo);

	List<Payment> findByOrder(String orderNo);

	/** 완료된 주문 결제 승인 행 (없으면 null) */
	Payment findCompletedPay(String orderNo);

	/** 환불 직전 승인 행을 잠그고 현재 잔액을 읽음 */
	Payment lockCompletedPay(String orderNo);

	/** 결제창에서 PG가 알려 준 실제 결제 수단으로 고침 (결제창이 아니라 PG 응답이 기준) */
	void updateMethod(Payment payment);

	/** 승인 완료 (결제 대기일 때만, 바뀐 행 수) */
	int markCompleted(@Param("orderNo") String orderNo, @Param("paymentNo") int paymentNo, @Param("pgTxId") String pgTxId,
			@Param("completedAt") LocalDateTime completedAt, @Param("actor") String actor);

	/** 가상계좌 발급: 입금을 기다리며 PG 거래 번호만 채움 */
	void setPgTxId(@Param("orderNo") String orderNo, @Param("paymentNo") int paymentNo, @Param("pgTxId") String pgTxId,
			@Param("actor") String actor);

	/** 실패 (결제 대기일 때만, 바뀐 행 수) */
	int markFailed(@Param("orderNo") String orderNo, @Param("paymentNo") int paymentNo, @Param("reason") String reason,
			@Param("now") LocalDateTime now, @Param("actor") String actor);

	/** 주문의 결제 대기 승인 시도를 모두 실패로 (주문 취소·다시 결제) */
	int failWaiting(@Param("orderNo") String orderNo, @Param("reason") String reason, @Param("now") LocalDateTime now,
			@Param("actor") String actor);

	/** 반품·교환 신청의 배송비 결제 대기 시도를 실패로 */
	int failWaitingClaim(@Param("orderNo") String orderNo, @Param("claimNo") int claimNo, @Param("reason") String reason,
			@Param("now") LocalDateTime now, @Param("actor") String actor);

	/** 완료된 반품·교환 배송비 결제 (없으면 null) */
	Payment findClaimFeePay(@Param("orderNo") String orderNo, @Param("claimNo") int claimNo);

	/** 결제 취소 행 */
	void insertCancel(Payment cancel);

	/** 승인 행 누적 취소 금액 + (넘치면 0행) */
	int addCancelled(@Param("orderNo") String orderNo, @Param("paymentNo") int paymentNo, @Param("amount") long amount,
			@Param("actor") String actor);

	void insertCard(PaymentCard card);

	void insertVaccount(PaymentVaccount vaccount);

	PaymentCard findCard(@Param("orderNo") String orderNo, @Param("paymentNo") int paymentNo);

	PaymentVaccount findVaccount(@Param("orderNo") String orderNo, @Param("paymentNo") int paymentNo);
}
