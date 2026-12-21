package com.fashionmall.delivery.web;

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
import com.fashionmall.delivery.service.ClaimService;
import com.fashionmall.member.web.LoginMember;
import com.fashionmall.order.dto.PayMethodPick;
import com.fashionmall.order.service.OrderException;
import com.fashionmall.payment.service.PaymentService;

/** 반품·교환 신청 API (로그인 회원 본인 주문만: 비로그인 401, 남의 주문 404, 신청할 수 없으면 400 문장) */
@RestController
public class ClaimApiController {

	private final ClaimService claimService;

	public ClaimApiController(ClaimService claimService) {
		this.claimService = claimService;
	}

	public record PayBody(PayMethodPick payMethod) {
	}

	public record InvoiceBody(String carrierCode, String invoiceNo) {
	}

	/** 신청 화면 값 */
	@GetMapping("/api/my/claims/form")
	public ResponseEntity<?> form(@RequestParam String order, @RequestParam String item,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		if (login == null) {
			return needLogin();
		}
		int itemNo;
		try {
			itemNo = Integer.parseInt(item);
		} catch (NumberFormatException e) {
			return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiError.of("주문을 찾을 수 없습니다."));
		}
		return run(() -> PageData.of(claimService.form(login.getMemberId(), order, itemNo)));
	}

	/** 신청 → {orderNo, claimNo, payment(교환 배송비 결제창 값 또는 null)} */
	@PostMapping("/api/my/claims")
	public ResponseEntity<?> request(@RequestBody ClaimRequest body,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		if (login == null) {
			return needLogin();
		}
		return run(() -> claimService.request(login.getMemberId(), body));
	}

	/** 신청·취소 내역 */
	@GetMapping("/api/my/claims")
	public ResponseEntity<?> list(@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		if (login == null) {
			return needLogin();
		}
		return ResponseEntity.ok(PageData.of(claimService.list(login.getMemberId())));
	}

	/** 교환 배송비 다시 결제 */
	@PostMapping("/api/my/claims/{orderNo}/{claimNo}/payment")
	public ResponseEntity<?> pay(@PathVariable String orderNo, @PathVariable int claimNo, @RequestBody PayBody body,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		if (login == null) {
			return needLogin();
		}
		return run(() -> claimService.payFee(login.getMemberId(), orderNo, claimNo, body.payMethod()));
	}

	/** 철회 → {refunded: 돌려준 배송비} */
	@PostMapping("/api/my/claims/{orderNo}/{claimNo}/withdraw")
	public ResponseEntity<?> withdraw(@PathVariable String orderNo, @PathVariable int claimNo,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		if (login == null) {
			return needLogin();
		}
		return run(() -> Map.of("refunded", claimService.withdraw(login.getMemberId(), orderNo, claimNo)));
	}

	/** 직접 보낸 회수 송장 */
	@PostMapping("/api/my/claims/{orderNo}/{claimNo}/invoice")
	public ResponseEntity<?> invoice(@PathVariable String orderNo, @PathVariable int claimNo, @RequestBody InvoiceBody body,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		if (login == null) {
			return needLogin();
		}
		return run(() -> {
			claimService.enterInvoice(login.getMemberId(), orderNo, claimNo, body.carrierCode(), body.invoiceNo());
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

	private static ResponseEntity<ApiError> needLogin() {
		return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiError.of("로그인이 필요합니다."));
	}
}
