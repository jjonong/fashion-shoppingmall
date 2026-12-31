package com.fashionmall.payment.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.common.crypto.PersonalDataCrypto;
import com.fashionmall.delivery.domain.DeliveryClaim;
import com.fashionmall.delivery.mapper.ClaimMapper;
import com.fashionmall.member.domain.MemberRefundAccount;
import com.fashionmall.member.service.RefundAccountService;
import com.fashionmall.order.domain.OrderItem;
import com.fashionmall.order.domain.Orders;
import com.fashionmall.order.dto.PayMethodPick;
import com.fashionmall.order.dto.PaymentStart;
import com.fashionmall.order.mapper.OrderMapper;
import com.fashionmall.order.service.OrderException;
import com.fashionmall.order.service.OrderOwner;
import com.fashionmall.payment.domain.Payment;
import com.fashionmall.payment.domain.PaymentCard;
import com.fashionmall.payment.domain.PaymentVaccount;
import com.fashionmall.payment.mapper.PaymentMapper;
import com.fashionmall.payment.pg.TossCodes;
import com.fashionmall.payment.pg.TossPaymentsClient;

import tools.jackson.databind.JsonNode;

/**
 * 결제 (결제 원장 1행 = 승인 시도 1번, PG는 토스페이먼츠 결제위젯).
 * <ol>
 * <li>결제하기(주문 생성) 또는 다시 결제 → 결제 대기 행을 만들고 결제창을 열 값(결제사 주문 아이디·금액)을 돌려줌
 * <li>결제창 성공 → 화면이 받은 결제 키로 승인 요청: 금액을 주문의 결제 금액과 대조한 뒤 토스 승인 API
 * <ul>
 * <li>DONE → 결제 완료 + 주문 결제 완료 + 주문 상세 상태 이력(주문 접수)
 * <li>WAITING_FOR_DEPOSIT(가상계좌) → 가상계좌 정보만 저장, 입금 알림이 오면 완료
 * <li>실패 → 결제 실패(실패 사유), 주문은 결제 대기 그대로라 다시 결제하거나 취소
 * </ul>
 * <li>결제창 실패·닫음 → 결제 실패
 * </ol>
 * 결제 대기 주문을 30분 안에 결제하지 않으면 배치가 주문을 취소한다(재고·쿠폰·포인트 복원).
 */
@Service
public class PaymentService {

	public static final String PG_TOSS = "TOSS";
	private static final Logger log = LoggerFactory.getLogger(PaymentService.class);
	private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

	private final PaymentMapper paymentMapper;
	private final OrderMapper orderMapper;
	private final ClaimMapper claimMapper;
	private final TossPaymentsClient toss;
	private final PaymentIds ids;
	private final PersonalDataCrypto crypto;
	private final Clock clock;

	public PaymentService(PaymentMapper paymentMapper, OrderMapper orderMapper, ClaimMapper claimMapper, TossPaymentsClient toss, PaymentIds ids,
			PersonalDataCrypto crypto, Clock clock) {
		this.paymentMapper = paymentMapper;
		this.orderMapper = orderMapper;
		this.claimMapper = claimMapper;
		this.toss = toss;
		this.ids = ids;
		this.crypto = crypto;
		this.clock = clock;
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock).withNano(0);
	}

	// ---------------------------------------------------------------- 승인 시도 만들기

	/** 결제 대기 행을 새로 만듦 (앞의 결제 대기 시도는 실패로). 주문 생성·다시 결제 트랜잭션 안에서 */
	@Transactional(propagation = Propagation.MANDATORY)
	public PaymentStart startAttempt(Orders order, PayMethodPick pick, String actor) {
		if (pick == null || pick.method() == null) {
			throw new OrderException("결제 수단을 골라 주세요.");
		}
		paymentMapper.failWaiting(order.getOrderNo(), "결제창을 다시 열어 새로 시도", now(), actor);
		String[] method = TossCodes.fromWidget(pick.method(), pick.easyPay());
		Payment p = new Payment();
		p.setOrderNo(order.getOrderNo());
		p.setPaymentNo(paymentMapper.nextPaymentNo(order.getOrderNo()));
		p.setPayMethod(method[0]);
		p.setEasyPayProvider(method[1]);
		p.setPgProvider(PG_TOSS);
		p.setAmount(order.getPayAmount());
		p.setCreatedBy(actor);
		p.setUpdatedBy(actor);
		paymentMapper.insert(p);

		List<OrderItem> items = orderMapper.findItems(order.getOrderNo());
		String name = items.get(0).getProductName() + (items.size() > 1 ? " 외 " + (items.size() - 1) + "건" : "");
		String phone = null;
		try {
			phone = crypto.decrypt(order.getOrdererPhoneEnc());
		} catch (RuntimeException ignored) {
			// 휴대폰 번호는 선택 값
		}
		return new PaymentStart(order.getOrderNo(), ids.orderId(order.getOrderNo(), p.getPaymentNo()), order.getPayAmount(),
				name.length() > 100 ? name.substring(0, 100) : name, order.getOrdererName(), order.getOrdererEmail(), phone);
	}

	/** 다시 결제 (결제창 실패·닫음 뒤, 회원 본인 주문만) */
	@Transactional
	public PaymentStart retry(String memberId, String orderNo, PayMethodPick pick) {
		Orders o = ownOrder(memberId, orderNo, true);
		requireWaiting(o);
		for (Payment p : paymentMapper.findByOrder(orderNo)) {
			if ("WAITING".equals(p.getStatus()) && paymentMapper.findVaccount(orderNo, p.getPaymentNo()) != null) {
				throw new OrderException("가상계좌 입금을 기다리는 주문입니다. 안내된 계좌로 입금해 주세요.");
			}
		}
		return startAttempt(o, pick, memberId);
	}

	// ---------------------------------------------------------------- 승인

	/**
	 * 승인 결과: 결제 완료(PAID) 또는 가상계좌 입금 대기(WAITING_FOR_DEPOSIT), 반품·교환 배송비면 CLAIM_FEE_PAID + 신청 번호
	 */
	public record Confirmed(String orderNo, String status, Integer claimNo) {
		public Confirmed(String orderNo, String status) {
			this(orderNo, status, null);
		}
	}

	// ---------------------------------------------------------------- 반품·교환 배송비

	/**
	 * 교환 배송비 결제 대기 행 (결제 유형 CLAIM_FEE + 신청 번호). 신청·다시 결제 트랜잭션 안에서.
	 * 가상계좌는 받지 않음(입금을 기다리는 동안 신청이 멈추고, 철회하면 계좌 환불이 필요해서).
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public PaymentStart startClaimFee(Orders order, int claimNo, long amount, String productName, PayMethodPick pick, String actor) {
		String[] method = claimFeeMethod(pick);
		paymentMapper.failWaitingClaim(order.getOrderNo(), claimNo, "결제창을 다시 열어 새로 시도", now(), actor);
		Payment p = new Payment();
		p.setOrderNo(order.getOrderNo());
		p.setPaymentNo(paymentMapper.nextPaymentNo(order.getOrderNo()));
		p.setPaymentType("CLAIM_FEE");
		p.setClaimNo(claimNo);
		p.setPayMethod(method[0]);
		p.setEasyPayProvider(method[1]);
		p.setPgProvider(PG_TOSS);
		p.setAmount(amount);
		p.setCreatedBy(actor);
		p.setUpdatedBy(actor);
		paymentMapper.insert(p);
		String name = "교환 배송비 · " + productName;
		return new PaymentStart(order.getOrderNo(), ids.orderId(order.getOrderNo(), p.getPaymentNo()), amount,
				name.length() > 100 ? name.substring(0, 100) : name, order.getOrdererName(), order.getOrdererEmail(), null);
	}

	/** 교환 배송비 결제 수단 검사 → [결제 수단, 간편결제 종류] (신청을 저장하기 전에도 부름) */
	public static String[] claimFeeMethod(PayMethodPick pick) {
		if (pick == null || pick.method() == null) {
			throw new OrderException("배송비 결제 수단을 골라 주세요.");
		}
		String[] method = TossCodes.fromWidget(pick.method(), pick.easyPay());
		if ("VIRTUAL_ACCOUNT".equals(method[0])) {
			throw new OrderException("교환 배송비는 가상계좌로 결제할 수 없습니다. 다른 결제 수단을 골라 주세요.");
		}
		return method;
	}

	/** 신청 철회 등으로 결제를 끝내지 않은 배송비 시도를 실패로 */
	@Transactional(propagation = Propagation.MANDATORY)
	public void failClaimFeeWaiting(String orderNo, int claimNo, String reason, String actor) {
		paymentMapper.failWaitingClaim(orderNo, claimNo, reason, now(), actor);
	}

	/**
	 * 결제한 반품·교환 배송비를 전액 돌려줌 (토스 결제 취소 → 원장 취소 행 + 승인 행 누적 취소 금액). 결제한 적 없으면 0.
	 * 토스가 취소하지 않으면 예외(트랜잭션 전체 롤백: 신청도 그대로).
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public long refundClaimFee(String orderNo, int claimNo, String reasonType, String reason, String actor) {
		Payment pay = paymentMapper.findClaimFeePay(orderNo, claimNo);
		if (pay == null) {
			return 0;
		}
		long amount = pay.getAmount() - (pay.getCancelledAmount() == null ? 0 : pay.getCancelledAmount());
		if (amount <= 0) {
			return 0;
		}
		TossPaymentsClient.Result r = toss.cancel(pay.getPgTxId(), reason, amount, "claim-fee-cancel-" + orderNo + "-" + pay.getPaymentNo());
		if (!r.ok()) {
			throw new OrderException("배송비를 환불하지 못했습니다: " + r.message());
		}
		JsonNode cancels = r.payment().get("cancels");
		JsonNode last = cancels != null && cancels.isArray() && !cancels.isEmpty() ? cancels.get(cancels.size() - 1) : null;
		LocalDateTime at = last != null && last.hasNonNull("canceledAt")
				? OffsetDateTime.parse(text(last, "canceledAt")).atZoneSameInstant(SEOUL).toLocalDateTime()
				: now();
		Payment c = new Payment();
		c.setOrderNo(orderNo);
		c.setPaymentNo(paymentMapper.nextPaymentNo(orderNo));
		c.setPaymentType("CLAIM_FEE");
		c.setClaimNo(claimNo);
		c.setOrigPaymentNo(pay.getPaymentNo());
		c.setPayMethod(pay.getPayMethod());
		c.setEasyPayProvider(pay.getEasyPayProvider());
		c.setPgProvider(pay.getPgProvider());
		c.setPgTxId(last != null ? text(last, "transactionKey") : null);
		c.setAmount(-amount);
		c.setStatus("COMPLETED");
		c.setCancelReasonType(reasonType);
		c.setCancelReason(reason);
		c.setRefundMethod("PG_CANCEL");
		c.setCompletedAt(at);
		c.setCreatedBy(actor);
		c.setUpdatedBy(actor);
		paymentMapper.insertCancel(c);
		if (paymentMapper.addCancelled(orderNo, pay.getPaymentNo(), amount, actor) == 0) {
			throw new OrderException("이미 환불한 배송비입니다.");
		}
		return amount;
	}

	// ---------------------------------------------------------------- 결제 후 주문 취소 환불

	/**
	 * 주문 취소 환불 1회차 (원장 취소 행 + 승인 행 누적 취소 금액). 환불액 0(포인트만 환원)이면 결제사를 부르지 않음.
	 * 계좌 환불(가상계좌·지난달 휴대폰 결제)이면 회원 환불 계좌를 취소 행에 복사(이체는 연습용으로 바로 완료 처리),
	 * 아니면 토스 부분 취소. 토스가 취소하지 않으면 예외(트랜잭션 전체 롤백). → 취소 행의 결제 번호
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public int refundOrder(Orders o, int cancelRequestNo, long amount, String reasonType, String reason, MemberRefundAccount account,
			String actor) {
		return refund(o, cancelRequestNo, null, amount, reasonType, reason == null ? "고객 주문 취소" : reason, reason, account,
				"order-cancel-" + o.getOrderNo() + "-" + cancelRequestNo, actor);
	}

	/** 반품 환불 (취소 사유 유형 RETURN + 반품 신청 번호). 환불 방법은 주문 취소와 같음 → 취소 행의 결제 번호 */
	@Transactional(propagation = Propagation.MANDATORY)
	public int refundReturn(Orders o, int claimNo, long amount, String reason, MemberRefundAccount account, String actor) {
		String r = reason != null && reason.length() > 200 ? reason.substring(0, 200) : reason;
		return refund(o, null, claimNo, amount, "RETURN", r == null ? "반품 환불" : r, r, account,
				"claim-return-" + o.getOrderNo() + "-" + claimNo, actor);
	}

	private int refund(Orders o, Integer cancelRequestNo, Integer claimNo, long amount, String reasonType, String pgReason, String reason,
			MemberRefundAccount account, String idempotencyKey, String actor) {
		Payment pay = paymentMapper.lockCompletedPay(o.getOrderNo());
		if (pay == null) {
			throw new OrderException("결제 내역을 찾을 수 없습니다.");
		}
		// DB 롤백으로 결제사 취소를 되돌릴 수 없으므로 외부 요청 전에 검사한다. 전액 차감된 반품은 0원이다.
		if (amount < 0 || amount > pay.getAmount() - pay.getCancelledAmount()) {
			throw new OrderException("환불 금액이 결제 잔액 범위를 벗어났습니다.");
		}
		LocalDateTime now = now();
		boolean byAccount = RefundAccountService.accountReason(pay, now) != null;
		Payment c = new Payment();
		c.setOrderNo(o.getOrderNo());
		c.setPaymentNo(paymentMapper.nextPaymentNo(o.getOrderNo()));
		c.setCancelRequestNo(cancelRequestNo);
		c.setClaimNo(claimNo);
		c.setOrigPaymentNo(pay.getPaymentNo());
		c.setPayMethod(pay.getPayMethod());
		c.setEasyPayProvider(pay.getEasyPayProvider());
		c.setPgProvider(pay.getPgProvider());
		c.setAmount(-amount);
		c.setStatus("COMPLETED");
		c.setCancelReasonType(reasonType);
		c.setCancelReason(reason);
		c.setCompletedAt(now);
		c.setCreatedBy(actor);
		c.setUpdatedBy(actor);
		if (byAccount) {
			if (account == null) {
				throw new OrderException("계좌로 환불해야 하는 결제입니다. 환불 계좌를 입력해 주세요.");
			}
			c.setRefundMethod("ACCOUNT_TRANSFER");
			c.setBankCode(account.getBankCode());
			c.setAccountNoEnc(account.getAccountNoEnc());
			c.setAccountHolder(account.getAccountHolder());
			c.setHolderVerifiedAt(account.getHolderVerifiedAt());
		} else {
			c.setRefundMethod("PG_CANCEL");
			if (amount > 0) {
				TossPaymentsClient.Result r = toss.cancel(pay.getPgTxId(), pgReason, amount, idempotencyKey);
				if (!r.ok()) {
					throw new OrderException("결제를 취소하지 못했습니다: " + r.message());
				}
				JsonNode cancels = r.payment().get("cancels");
				JsonNode last = cancels != null && cancels.isArray() && !cancels.isEmpty() ? cancels.get(cancels.size() - 1) : null;
				if (last != null && last.hasNonNull("canceledAt")) {
					c.setCompletedAt(OffsetDateTime.parse(text(last, "canceledAt")).atZoneSameInstant(SEOUL).toLocalDateTime());
				}
				c.setPgTxId(last != null ? text(last, "transactionKey") : null);
			}
		}
		paymentMapper.insertCancel(c);
		if (amount > 0 && paymentMapper.addCancelled(o.getOrderNo(), pay.getPaymentNo(), amount, actor) == 0) {
			throw new OrderException("결제 금액보다 많이 환불할 수 없습니다.");
		}
		return c.getPaymentNo();
	}

	/** 교환 배송비 승인: 신청이 아직 신청 상태일 때만 (철회·자동 철회 뒤면 결제사에 승인을 보내지 않음) */
	private Confirmed confirmClaimFee(Orders o, Payment p, String orderId, String paymentKey, long amount, String memberId) {
		if ("COMPLETED".equals(p.getStatus()) || (p.getPgTxId() != null && paymentKey.equals(p.getPgTxId()))) {
			return new Confirmed(o.getOrderNo(), "CLAIM_FEE_PAID", p.getClaimNo());
		}
		if (!"WAITING".equals(p.getStatus())) {
			throw new OrderException("이미 끝난 결제 시도입니다. 취소·반품·교환 내역에서 다시 결제해 주세요.");
		}
		DeliveryClaim claim = claimMapper.lockClaim(o.getOrderNo(), p.getClaimNo());
		if (claim == null || !"REQUESTED".equals(claim.getStatus())) {
			paymentMapper.markFailed(o.getOrderNo(), p.getPaymentNo(), "신청이 이미 끝남(철회 등)", now(), memberId);
			throw new PaymentFailedException("이미 철회된 신청입니다. 결제하지 않았습니다.", o.getOrderNo());
		}
		if (amount != p.getAmount()) {
			paymentMapper.markFailed(o.getOrderNo(), p.getPaymentNo(), "결제 금액 불일치(결제창 " + amount + "원)", now(), memberId);
			throw new PaymentFailedException("결제 금액이 배송비와 다릅니다. 다시 결제해 주세요.", o.getOrderNo());
		}
		JsonNode pay = confirmPayment(p, orderId, paymentKey, memberId);
		String status = text(pay, "status");
		if (!"DONE".equals(status)) {
			paymentMapper.markFailed(o.getOrderNo(), p.getPaymentNo(), "배송비 결제가 끝나지 않음: " + status, now(), memberId);
			throw new PaymentFailedException("배송비 결제가 끝나지 않았습니다(" + status + "). 카드·간편결제로 다시 결제해 주세요.", o.getOrderNo());
		}
		saveMethod(o, p, pay, memberId);
		paymentMapper.markCompleted(o.getOrderNo(), p.getPaymentNo(), text(pay, "paymentKey"), approvedAt(pay), memberId);
		return new Confirmed(o.getOrderNo(), "CLAIM_FEE_PAID", p.getClaimNo());
	}

	/**
	 * 결제창 성공 → 승인. 같은 결제를 두 번 승인 요청하면(새로 고침) 이미 끝난 결과를 그대로 돌려줌.
	 *
	 * @throws PaymentFailedException 결제사가 승인하지 않음 (결제 실패로 기록하고 커밋, 다시 결제 가능)
	 */
	@Transactional(noRollbackFor = PaymentFailedException.class)
	public Confirmed confirm(String memberId, String orderId, String paymentKey, long amount) {
		PaymentIds.Parsed id = ids.parse(orderId);
		if (id == null || paymentKey == null || paymentKey.isBlank()) {
			throw new OrderException("결제 정보가 올바르지 않습니다.");
		}
		Orders o = ownOrder(memberId, id.orderNo(), true);
		Payment p = paymentMapper.find(id.orderNo(), id.paymentNo());
		if (p == null || !"PAY".equals(p.getTxType())) {
			throw new OrderException("결제 정보가 올바르지 않습니다.");
		}
		if ("CLAIM_FEE".equals(p.getPaymentType())) {
			return confirmClaimFee(o, p, orderId, paymentKey, amount, memberId);
		}
		if ("COMPLETED".equals(p.getStatus()) || (p.getPgTxId() != null && paymentKey.equals(p.getPgTxId()))) {
			return new Confirmed(o.getOrderNo(), "PAID".equals(o.getStatus()) ? "PAID" : "WAITING_FOR_DEPOSIT");
		}
		if (!"WAITING".equals(p.getStatus())) {
			throw new OrderException("이미 끝난 결제 시도입니다. 주문 내역에서 다시 결제해 주세요.");
		}
		requireWaiting(o);
		if (amount != o.getPayAmount() || amount != p.getAmount()) {
			paymentMapper.markFailed(o.getOrderNo(), p.getPaymentNo(), "결제 금액 불일치(결제창 " + amount + "원)", now(), memberId);
			throw new PaymentFailedException("결제 금액이 주문 금액과 다릅니다. 다시 결제해 주세요.", o.getOrderNo());
		}

		return apply(o, p, confirmPayment(p, orderId, paymentKey, memberId), memberId);
	}

	/** 주문과 교환 배송비 모두 승인 응답을 검증한 뒤에만 결제 수단과 완료 상태를 저장한다. */
	private JsonNode confirmPayment(Payment p, String orderId, String paymentKey, String memberId) {
		TossPaymentsClient.Result r = toss.confirm(paymentKey, orderId, p.getAmount());
		if (!r.ok()) {
			paymentMapper.markFailed(p.getOrderNo(), p.getPaymentNo(), reason(r.message(), r.code()), now(), memberId);
			throw new PaymentFailedException(r.message(), p.getOrderNo());
		}
		if (!matchesAmount(r.payment(), p.getAmount())) {
			// 결제사는 이미 승인했을 수 있다. 거절로 단정하고 재결제를 안내하지 않는다.
			log.error("결제사 승인 금액 확인 필요. 주문 번호 {}, 결제 번호 {}", p.getOrderNo(), p.getPaymentNo());
			throw new OrderException("결제사 응답 금액을 확인할 수 없습니다. 재결제 전에 고객센터에 문의해 주세요.");
		}
		return r.payment();
	}

	private static boolean matchesAmount(JsonNode payment, long expected) {
		JsonNode amount = payment == null ? null : payment.get("totalAmount");
		return amount != null && amount.isIntegralNumber() && amount.canConvertToLong() && amount.asLong() == expected;
	}

	/** 토스 결제 객체를 결제 원장·주문에 반영 */
	private Confirmed apply(Orders o, Payment p, JsonNode pay, String actor) {
		String status = text(pay, "status");
		String paymentKey = text(pay, "paymentKey");
		saveMethod(o, p, pay, actor);

		if ("WAITING_FOR_DEPOSIT".equals(status)) {
			JsonNode va = pay.get("virtualAccount");
			paymentMapper.setPgTxId(o.getOrderNo(), p.getPaymentNo(), paymentKey, actor);
			if (va != null && !va.isNull() && paymentMapper.findVaccount(o.getOrderNo(), p.getPaymentNo()) == null) {
				PaymentVaccount v = new PaymentVaccount();
				v.setOrderNo(o.getOrderNo());
				v.setPaymentNo(p.getPaymentNo());
				v.setBankCode(TossCodes.bank(text(va, "bankCode")));
				v.setVaccountNo(text(va, "accountNumber"));
				v.setDepositDueAt(LocalDateTime.parse(text(va, "dueDate").substring(0, 19)));
				v.setCreatedBy(actor);
				v.setUpdatedBy(actor);
				paymentMapper.insertVaccount(v);
			}
			return new Confirmed(o.getOrderNo(), "WAITING_FOR_DEPOSIT");
		}
		if (!"DONE".equals(status)) {
			paymentMapper.markFailed(o.getOrderNo(), p.getPaymentNo(), "결제사 상태 " + status, now(), actor);
			throw new PaymentFailedException("결제가 끝나지 않았습니다(" + status + "). 다시 결제해 주세요.", o.getOrderNo());
		}
		LocalDateTime approvedAt = approvedAt(pay);
		paymentMapper.markCompleted(o.getOrderNo(), p.getPaymentNo(), paymentKey, approvedAt, actor);
		orderMapper.markPaid(o.getOrderNo(), approvedAt, actor);
		String actorType = "SYSTEM".equals(actor) ? "SYSTEM" : "CUSTOMER";
		for (OrderItem i : orderMapper.findItems(o.getOrderNo())) {
			orderMapper.insertItemHistory(o.getOrderNo(), i.getItemNo(), null, "ORDERED", actorType, null, actor);
		}
		return new Confirmed(o.getOrderNo(), "PAID");
	}

	private LocalDateTime approvedAt(JsonNode pay) {
		return pay.hasNonNull("approvedAt") ? OffsetDateTime.parse(text(pay, "approvedAt")).atZoneSameInstant(SEOUL).toLocalDateTime()
				: now();
	}

	/** 결제사가 알려 준 실제 결제 수단·은행 + 카드 정보 */
	private void saveMethod(Orders o, Payment p, JsonNode pay, String actor) {
		JsonNode easy = pay.get("easyPay");
		String[] method = TossCodes.fromResponse(text(pay, "method"), easy == null || easy.isNull() ? null : text(easy, "provider"));
		if (method[0] != null) {
			p.setPayMethod(method[0]);
			p.setEasyPayProvider(method[1]);
		}
		JsonNode transfer = pay.get("transfer");
		p.setBankCode(transfer == null || transfer.isNull() ? null : TossCodes.bank(text(transfer, "bankCode")));
		p.setUpdatedBy(actor);
		paymentMapper.updateMethod(p);

		JsonNode card = pay.get("card");
		if (card != null && !card.isNull() && text(card, "approveNo") != null && paymentMapper.findCard(o.getOrderNo(), p.getPaymentNo()) == null) {
			PaymentCard c = new PaymentCard();
			c.setOrderNo(o.getOrderNo());
			c.setPaymentNo(p.getPaymentNo());
			c.setCardCompanyCode(text(card, "issuerCode") == null ? "UNKNOWN" : text(card, "issuerCode"));
			c.setCardNoMasked(text(card, "number"));
			c.setInstallmentMonths(card.hasNonNull("installmentPlanMonths") ? card.get("installmentPlanMonths").asInt() : 0);
			c.setApprovalNo(text(card, "approveNo"));
			c.setCreatedBy(actor);
			c.setUpdatedBy(actor);
			paymentMapper.insertCard(c);
		}
	}

	// ---------------------------------------------------------------- 실패 · 입금 알림

	/** 결제창 실패·닫음 (결제 대기 시도만 실패로, 주문은 그대로) */
	@Transactional
	public String fail(String memberId, String orderId, String code, String message) {
		PaymentIds.Parsed id = ids.parse(orderId);
		if (id == null) {
			throw new OrderException("결제 정보가 올바르지 않습니다.");
		}
		ownOrder(memberId, id.orderNo(), true);
		paymentMapper.markFailed(id.orderNo(), id.paymentNo(), reason(message, code), now(), memberId);
		return id.orderNo();
	}

	/**
	 * 가상계좌 입금 알림(토스 웹훅 DEPOSIT_CALLBACK): 알림 내용은 믿지 않고 결제 키로 토스에 다시 물어 입금 완료면 결제 완료.
	 */
	@Transactional
	public void depositCallback(String orderId) {
		PaymentIds.Parsed id = ids.parse(orderId);
		if (id == null) {
			return;
		}
		Orders o = orderMapper.lockOrder(id.orderNo());
		Payment p = paymentMapper.find(id.orderNo(), id.paymentNo());
		if (o == null || p == null || p.getPgTxId() == null || !"WAITING".equals(p.getStatus()) || !"PAYMENT_WAITING".equals(o.getStatus())) {
			return;
		}
		TossPaymentsClient.Result r = toss.get(p.getPgTxId());
		if (r.ok() && "DONE".equals(text(r.payment(), "status")) && p.getAmount().equals(o.getPayAmount())
				&& matchesAmount(r.payment(), p.getAmount())) {
			apply(o, p, r.payment(), "SYSTEM");
		}
	}

	// ----------------------------------------------------------------

	private Orders ownOrder(String memberId, String orderNo, boolean lock) {
		Orders o = lock ? orderMapper.lockOrder(orderNo) : orderMapper.findOrder(orderNo);
		if (!OrderOwner.owns(memberId, o)) {
			throw new OrderNotFoundException();
		}
		return o;
	}

	private static void requireWaiting(Orders o) {
		if ("CANCELLED".equals(o.getStatus())) {
			throw new OrderException("취소된 주문입니다(결제 시간 초과 등). 다시 주문해 주세요.");
		}
		if (!"PAYMENT_WAITING".equals(o.getStatus())) {
			throw new OrderException("이미 결제한 주문입니다.");
		}
	}

	private static String reason(String message, String code) {
		String r = (message == null ? "결제 실패" : message) + (code == null ? "" : "(" + code + ")");
		return r.length() > 200 ? r.substring(0, 200) : r;
	}

	private static String text(JsonNode n, String field) {
		return n != null && n.hasNonNull(field) ? n.get(field).asString() : null;
	}

	/** 결제사가 승인하지 않음: 결제 실패는 기록·커밋하고 화면에는 문장 + 주문 번호(다시 결제) */
	public static class PaymentFailedException extends OrderException {
		private final String orderNo;

		public PaymentFailedException(String message, String orderNo) {
			super(message);
			this.orderNo = orderNo;
		}

		public String getOrderNo() {
			return orderNo;
		}
	}

	/** 없는 주문이거나 다른 회원의 주문 */
	public static class OrderNotFoundException extends OrderException {
		public OrderNotFoundException() {
			super("주문을 찾을 수 없습니다.");
		}
	}
}
