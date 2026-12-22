package com.fashionmall.order.web;

import java.io.Serializable;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.fashionmall.common.security.RateLimiter;
import com.fashionmall.common.web.ApiError;
import com.fashionmall.common.web.PageData;
import com.fashionmall.order.service.GuestOrderService;
import com.fashionmall.order.service.MyOrderService;
import com.fashionmall.payment.service.PaymentService.OrderNotFoundException;

import jakarta.servlet.http.HttpSession;

/**
 * 비회원 주문 조회 (화면 /login 비회원 주문 조회 탭 → /guest/orders/{번호}).
 * 맞히면 세션에 그 주문 번호를 두고 상세를 보여 줌. 한 세션에서 5번 틀리면 10분 동안 막음.
 */
@RestController
public class GuestOrderApiController {

	static final String SESSION_ORDERS = "guestOrders";
	static final String SESSION_FAIL = "guestLookupFail";
	static final int MAX_FAIL = 5;
	static final int BLOCK_MINUTES = 10;

	private final GuestOrderService guestService;
	private final MyOrderService myOrderService;
	private final Clock clock;
	private final RateLimiter rateLimiter;

	public GuestOrderApiController(GuestOrderService guestService, MyOrderService myOrderService, Clock clock, RateLimiter rateLimiter) {
		this.guestService = guestService;
		this.myOrderService = myOrderService;
		this.clock = clock;
		this.rateLimiter = rateLimiter;
	}

	public record LookupBody(String orderNo, String password) {
	}

	record Fail(int count, LocalDateTime blockedUntil) implements Serializable {
	}

	@PostMapping("/api/guest/orders/lookup")
	public ResponseEntity<?> lookup(@RequestBody LookupBody body, HttpSession session) {
		LocalDateTime now = LocalDateTime.now(clock);
		Fail fail = (Fail) session.getAttribute(SESSION_FAIL);
		if (fail != null && fail.blockedUntil() != null) {
			if (now.isBefore(fail.blockedUntil())) {
				return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
						.body(ApiError.of(MAX_FAIL + "번 틀려서 " + BLOCK_MINUTES + "분 동안 조회할 수 없습니다. 잠시 후 다시 시도해 주세요."));
			}
			fail = null;
		}
		// 세션 제한은 쿠키를 지우면 처음부터라, 주문 번호별 실패도 서버에서 셈 (한 주문의 비밀번호를 맞히려는 시도)
		String key = body.orderNo() == null ? "" : body.orderNo().replaceAll("[\\s-]", "");
		long wait = rateLimiter.blockedFor("guest-order-fail", key);
		if (wait > 0) {
			return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).header("Retry-After", String.valueOf(wait))
					.body(ApiError.of("이 주문은 조회 실패가 많아 잠시 조회할 수 없습니다. " + RateLimiter.message(wait).replace("요청이 너무 많습니다. ", "")));
		}
		if (!guestService.matches(body.orderNo(), body.password())) {
			rateLimiter.record("guest-order-fail", key);
			int count = (fail == null ? 0 : fail.count()) + 1;
			session.setAttribute(SESSION_FAIL, new Fail(count, count >= MAX_FAIL ? now.plusMinutes(BLOCK_MINUTES) : null));
			return ResponseEntity.badRequest().body(ApiError.of("주문 번호 또는 주문 비밀번호가 맞지 않습니다. (" + count + "/" + MAX_FAIL + ")"));
		}
		session.removeAttribute(SESSION_FAIL);
		String no = body.orderNo().replaceAll("[\\s-]", "");
		@SuppressWarnings("unchecked")
		Set<String> orders = (Set<String>) session.getAttribute(SESSION_ORDERS);
		HashSet<String> next = orders == null ? new HashSet<>() : new HashSet<>(orders);
		next.add(no);
		session.setAttribute(SESSION_ORDERS, next);
		return ResponseEntity.ok(new LookupResult(no));
	}

	public record LookupResult(String orderNo) {
	}

	/** 조회에 성공한 비회원 주문만 */
	@GetMapping("/api/guest/orders/{orderNo}")
	public ResponseEntity<?> detail(@PathVariable String orderNo, HttpSession session) {
		@SuppressWarnings("unchecked")
		Set<String> orders = (Set<String>) session.getAttribute(SESSION_ORDERS);
		if (orders == null || !orders.contains(orderNo)) {
			return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiError.of("주문 번호와 주문 비밀번호로 다시 조회해 주세요."));
		}
		try {
			return ResponseEntity.ok(PageData.of(myOrderService.guestDetail(orderNo)));
		} catch (OrderNotFoundException e) {
			return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiError.of("주문을 찾지 못했습니다."));
		}
	}

}
