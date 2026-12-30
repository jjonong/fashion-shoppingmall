package com.fashionmall.payment.web;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.SessionAttribute;

import com.fashionmall.common.web.ApiError;
import com.fashionmall.member.web.LoginMember;
import com.fashionmall.order.service.CartService;
import com.fashionmall.order.service.OrderException;
import com.fashionmall.order.service.OrderOwner;
import com.fashionmall.order.web.OrderAccess;
import com.fashionmall.order.web.OrderApiController;
import com.fashionmall.payment.service.PaymentService;

import jakarta.servlet.http.HttpSession;
import tools.jackson.databind.JsonNode;

/**
 * 결제 API. 결제창(토스페이먼츠 결제위젯)이 성공 주소로 돌아오면 화면이 승인을 요청하고, 실패 주소로 돌아오면 실패를 알림.
 * 가상계좌 입금 알림(웹훅)은 결제사가 직접 보냄(로그인 없음, 알림 내용은 믿지 않고 결제사에 다시 조회).
 */
@RestController
public class PaymentApiController {

	private static final Logger log = LoggerFactory.getLogger(PaymentApiController.class);

	private final PaymentService paymentService;
	private final CartService cartService;

	public PaymentApiController(PaymentService paymentService, CartService cartService) {
		this.paymentService = paymentService;
		this.cartService = cartService;
	}

	public record ConfirmBody(String orderId, String paymentKey, Long amount) {
	}

	public record FailBody(String orderId, String code, String message) {
	}

	/** 결제 실패 응답: 문장 + 다시 결제할 주문 번호 */
	public record PaymentError(String message, String orderNo) {
	}

	/** 결제 승인 → 결제 완료(PAID) 또는 가상계좌 입금 대기(PAYMENT_WAITING). 장바구니에서 온 주문이면 그 줄을 지움 */
	@PostMapping("/api/payments/confirm")
	public ResponseEntity<?> confirm(@RequestBody ConfirmBody body, HttpSession session,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		String owner = OrderAccess.owner(session, login, orderNoOf(body.orderId()));
		if (owner == null) {
			return OrderAccess.needLogin();
		}
		if (body.orderId() == null || body.paymentKey() == null || body.amount() == null) {
			return ResponseEntity.badRequest().body(ApiError.of("결제 정보가 올바르지 않습니다."));
		}
		try {
			PaymentService.Confirmed c = paymentService.confirm(owner, body.orderId(), body.paymentKey(), body.amount());
			List<String> keys = OrderApiController.cartKeys(session).remove(c.orderNo());
			boolean guest = OrderOwner.isGuest(owner);
			if (keys != null && !guest) {
				cartService.remove(owner, keys);
			}
			Map<String, Object> res = new HashMap<>();
			res.put("orderNo", c.orderNo());
			res.put("status", c.status());
			res.put("claimNo", c.claimNo()); // 반품·교환 배송비 결제면 신청 번호
			if (guest) {
				res.put("guestCartKeys", keys == null ? List.of() : keys); // 비회원 장바구니는 브라우저에 있어 화면이 지움
			} else {
				res.put("cartCount", cartService.count(owner));
			}
			return ResponseEntity.ok(res);
		} catch (PaymentService.PaymentFailedException e) {
			return ResponseEntity.badRequest().body(new PaymentError(e.getMessage(), e.getOrderNo()));
		} catch (PaymentService.OrderNotFoundException e) {
			return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiError.of(e.getMessage()));
		} catch (OrderException e) {
			return ResponseEntity.badRequest().body(ApiError.of(e.getMessage()));
		}
	}

	/** 결제창 실패 (결제사가 주문 아이디를 준 경우만: 창을 그냥 닫으면 주문 아이디가 없음) */
	@PostMapping("/api/payments/fail")
	public ResponseEntity<?> fail(@RequestBody FailBody body, HttpSession session,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		String owner = OrderAccess.owner(session, login, orderNoOf(body.orderId()));
		if (owner == null) {
			return OrderAccess.needLogin();
		}
		try {
			return ResponseEntity.ok(Map.of("orderNo", paymentService.fail(owner, body.orderId(), body.code(), body.message())));
		} catch (PaymentService.OrderNotFoundException e) {
			return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiError.of(e.getMessage()));
		} catch (OrderException e) {
			return ResponseEntity.badRequest().body(ApiError.of(e.getMessage()));
		}
	}

	/**
	 * 토스페이먼츠 웹훅: 가상계좌 입금(DEPOSIT_CALLBACK, 주문 아이디가 맨 위) · 결제 상태 변경(PAYMENT_STATUS_CHANGED, data 안).
	 * 늘 200으로 받아야 결제사가 다시 보내지 않음.
	 */
	@PostMapping("/api/payments/toss/webhook")
	public ResponseEntity<Void> webhook(@RequestBody JsonNode body) {
		JsonNode data = body.hasNonNull("data") ? body.get("data") : body;
		String orderId = data.hasNonNull("orderId") ? data.get("orderId").asString() : null;
		if (orderId != null) {
			try {
				paymentService.depositCallback(orderId);
			} catch (RuntimeException e) {
				log.warn("토스 웹훅 처리 실패: {}", orderId, e);
			}
		}
		return ResponseEntity.ok().build();
	}

	/** 결제사 주문 아이디(주문 번호-결제 번호-확인값)의 주문 번호. 확인값은 서비스가 검사 */
	private static String orderNoOf(String orderId) {
		return orderId == null ? null : orderId.split("-", 2)[0];
	}
}
