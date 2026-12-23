package com.fashionmall.order.web;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.SessionAttribute;

import com.fashionmall.common.web.ApiError;
import com.fashionmall.common.web.PageData;
import com.fashionmall.delivery.dto.ClaimRequest;
import com.fashionmall.member.web.LoginMember;
import com.fashionmall.order.dto.CancelOrderRequest;
import com.fashionmall.order.service.OrderCancelRequestService;
import com.fashionmall.order.service.OrderException;
import com.fashionmall.payment.service.PaymentService;

import jakarta.servlet.http.HttpSession;

/** 결제 후 주문 취소 API (로그인 회원 본인 주문 또는 이 세션에 열린 비회원 주문만: 아니면 401, 남의 주문 404, 취소할 수 없으면 400 문장) */
@RestController
public class CancelApiController {

	private final OrderCancelRequestService cancelService;

	public CancelApiController(OrderCancelRequestService cancelService) {
		this.cancelService = cancelService;
	}

	/** 취소 화면 값: 주문의 모든 상품, items(주문 상세 번호 쉼표 목록, 옛 이름 item)를 처음부터 고름. 없으면 취소할 수 있는 상품 전체 */
	@GetMapping("/api/my/cancels/form")
	public ResponseEntity<?> form(@RequestParam String order, @RequestParam(required = false) String items,
			@RequestParam(required = false) String item, HttpSession session, @SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		String owner = OrderAccess.owner(session, login, order);
		if (owner == null) {
			return OrderAccess.needLogin();
		}
		List<Integer> itemNos = new ArrayList<>();
		String raw = items != null ? items : item;
		try {
			if (raw != null && !raw.isBlank()) {
				for (String p : raw.split(",")) {
					itemNos.add(Integer.parseInt(p.strip()));
				}
			}
		} catch (NumberFormatException e) {
			return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiError.of("주문을 찾을 수 없습니다."));
		}
		return run(() -> PageData.of(cancelService.form(owner, order, itemNos)));
	}

	/** 고른 줄·사유의 예상 환불 */
	@PostMapping("/api/my/cancels/estimate")
	public ResponseEntity<?> estimate(@RequestBody CancelOrderRequest body, HttpSession session,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		String owner = OrderAccess.owner(session, login, body.orderNo());
		if (owner == null) {
			return OrderAccess.needLogin();
		}
		return run(() -> cancelService.estimate(owner, body));
	}

	/** 취소 → {orderNo, cancelRequestNo, completed, refundAmount, pointRefund, parts(브랜드별), failed} */
	@PostMapping("/api/my/cancels")
	public ResponseEntity<?> request(@RequestBody CancelOrderRequest body, HttpSession session,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		String owner = OrderAccess.owner(session, login, body.orderNo());
		if (owner == null) {
			return OrderAccess.needLogin();
		}
		return run(() -> cancelService.request(owner, body));
	}

	public record AccountBody(ClaimRequest.Account refundAccount) {
	}

	/** 비회원: 진행 중인 신청의 환불 계좌 넣기·바꾸기 */
	@PostMapping("/api/my/cancels/{orderNo}/{requestNo}/refund-account")
	public ResponseEntity<?> refundAccount(@PathVariable String orderNo, @PathVariable int requestNo, @RequestBody AccountBody body,
			HttpSession session, @SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		String owner = OrderAccess.owner(session, login, orderNo);
		if (owner == null) {
			return OrderAccess.needLogin();
		}
		return run(() -> {
			cancelService.changeGuestAccount(owner, orderNo, requestNo, body.refundAccount());
			return Map.of("ok", true);
		});
	}

	/** 브랜드 승인 전 취소 신청 철회 */
	@PostMapping("/api/my/cancels/{orderNo}/{requestNo}/withdraw")
	public ResponseEntity<?> withdraw(@PathVariable String orderNo, @PathVariable int requestNo, HttpSession session,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		String owner = OrderAccess.owner(session, login, orderNo);
		if (owner == null) {
			return OrderAccess.needLogin();
		}
		return run(() -> {
			cancelService.withdraw(owner, orderNo, requestNo);
			return Map.of("ok", true);
		});
	}

	interface Action {
		Object run();
	}

	private static ResponseEntity<?> run(Action action) {
		try {
			return ResponseEntity.ok(action.run());
		} catch (PaymentService.OrderNotFoundException e) {
			return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiError.of(e.getMessage()));
		} catch (OrderException e) {
			return ResponseEntity.badRequest().body(ApiError.of(e.getMessage()));
		}
	}
}
