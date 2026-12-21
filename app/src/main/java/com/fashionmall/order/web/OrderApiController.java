package com.fashionmall.order.web;

import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.SessionAttribute;

import com.fashionmall.common.web.ApiError;
import com.fashionmall.common.web.Channels;
import com.fashionmall.common.web.PageData;
import com.fashionmall.member.web.LoginMember;
import com.fashionmall.order.dto.CartAddLine;
import com.fashionmall.order.dto.OrderCalcRequest;
import com.fashionmall.order.dto.OrderSheet;
import com.fashionmall.order.dto.PayMethodPick;
import com.fashionmall.order.dto.PlaceOrderRequest;
import com.fashionmall.order.service.CartException;
import com.fashionmall.order.service.OrderCancelService;
import com.fashionmall.order.service.OrderException;
import com.fashionmall.order.service.OrderPlaceService;
import com.fashionmall.order.service.OrderQueryService;
import com.fashionmall.order.service.OrderSheetService;
import com.fashionmall.payment.service.PaymentService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * 주문서·주문 API (로그인 회원만, 아니면 401).
 * <p>
 * 주문서는 세션에 둔다(주문서 키 → 고른 옵션·수량): 화면은 키만 들고 다니고, 금액은 서버가 늘 지금 값으로 다시 계산.
 * 장바구니에서 연 주문서로 주문하면 그 줄 키를 주문 번호와 함께 세션에 두었다가 결제가 끝나면 장바구니에서 지움.
 */
@RestController
public class OrderApiController {

	/** 세션: 주문서 키 → 주문서 (최근 10개) */
	static final String SESSION_SHEETS = "orderSheets";
	/** 세션: 주문 번호 → 결제가 끝나면 지울 장바구니 줄 키 */
	static final String SESSION_CART_KEYS = "orderCartKeys";
	private static final int MAX_SHEETS = 10;

	private final OrderSheetService sheetService;
	private final OrderPlaceService placeService;
	private final OrderCancelService cancelService;
	private final OrderQueryService queryService;
	private final PaymentService paymentService;

	public OrderApiController(OrderSheetService sheetService, OrderPlaceService placeService, OrderCancelService cancelService,
			OrderQueryService queryService, PaymentService paymentService) {
		this.sheetService = sheetService;
		this.placeService = placeService;
		this.cancelService = cancelService;
		this.queryService = queryService;
		this.paymentService = paymentService;
	}

	/** 주문서 열기: 바로 구매(lines) 또는 장바구니에서 고른 줄(cartKeys) */
	public record OpenBody(List<CartAddLine> lines, List<String> cartKeys) {
	}

	public record RetryBody(PayMethodPick payMethod) {
	}

	@PostMapping("/api/order-sheets")
	public ResponseEntity<?> open(@RequestBody OpenBody body, HttpSession session,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		if (login == null) {
			return needLogin();
		}
		return run(() -> {
			OrderSheet sheet = sheetService.open(login.getMemberId(), body.lines(), body.cartKeys());
			sheets(session).put(sheet.key(), sheet);
			return Map.of("sheetKey", sheet.key());
		});
	}

	@GetMapping("/api/order-sheets/{key}")
	public ResponseEntity<?> sheet(@PathVariable String key, HttpSession session,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		if (login == null) {
			return needLogin();
		}
		OrderSheet sheet = own(session, key, login);
		if (sheet == null) {
			return sheetGone();
		}
		return run(() -> PageData.of(sheetService.view(sheet)));
	}

	/** 배송지·쿠폰·포인트를 바꿀 때마다 금액 다시 계산 */
	@PostMapping("/api/order-sheets/{key}/calc")
	public ResponseEntity<?> calc(@PathVariable String key, @RequestBody OrderCalcRequest body, HttpSession session,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		if (login == null) {
			return needLogin();
		}
		OrderSheet sheet = own(session, key, login);
		if (sheet == null) {
			return sheetGone();
		}
		return run(() -> sheetService.calc(sheet, body));
	}

	/** 결제하기: 주문을 만들고 결제창에 넘길 값 */
	@PostMapping("/api/orders")
	public ResponseEntity<?> place(@RequestBody PlaceOrderRequest body, HttpSession session, HttpServletRequest request,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		if (login == null) {
			return needLogin();
		}
		OrderSheet sheet = body.sheetKey() == null ? null : own(session, body.sheetKey(), login);
		if (sheet == null) {
			return sheetGone();
		}
		return run(() -> {
			var start = placeService.place(sheet, body, Channels.of(request), request.getRemoteAddr());
			if (sheet.fromCart()) {
				cartKeys(session).put(start.orderNo(),
						sheet.items().stream().map(i -> i.productCode() + "-" + i.optionNo()).toList());
			}
			return start;
		});
	}

	/** 결제 실패·창 닫음 뒤 다시 결제 */
	@PostMapping("/api/orders/{orderNo}/payments")
	public ResponseEntity<?> retry(@PathVariable String orderNo, @RequestBody RetryBody body,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		if (login == null) {
			return needLogin();
		}
		return run(() -> paymentService.retry(login.getMemberId(), orderNo, body.payMethod()));
	}

	/** 결제 전 주문 취소 */
	@PostMapping("/api/orders/{orderNo}/cancel")
	public ResponseEntity<?> cancel(@PathVariable String orderNo, HttpSession session,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		if (login == null) {
			return needLogin();
		}
		return run(() -> {
			cancelService.cancelByCustomer(login.getMemberId(), orderNo);
			cartKeys(session).remove(orderNo);
			return queryService.result(login.getMemberId(), orderNo);
		});
	}

	/** 주문 결과 (주문 완료 · 다시 결제 화면) */
	@GetMapping("/api/orders/{orderNo}/result")
	public ResponseEntity<?> result(@PathVariable String orderNo,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		if (login == null) {
			return needLogin();
		}
		return run(() -> PageData.of(queryService.result(login.getMemberId(), orderNo)));
	}

	// ----------------------------------------------------------------

	@SuppressWarnings("unchecked")
	private static Map<String, OrderSheet> sheets(HttpSession session) {
		Map<String, OrderSheet> map = (Map<String, OrderSheet>) session.getAttribute(SESSION_SHEETS);
		if (map == null) {
			map = new Recent<>(MAX_SHEETS);
			session.setAttribute(SESSION_SHEETS, map);
		}
		return map;
	}

	@SuppressWarnings("unchecked")
	public static Map<String, List<String>> cartKeys(HttpSession session) {
		Map<String, List<String>> map = (Map<String, List<String>>) session.getAttribute(SESSION_CART_KEYS);
		if (map == null) {
			map = new Recent<>(MAX_SHEETS);
			session.setAttribute(SESSION_CART_KEYS, map);
		}
		return map;
	}

	/** 이 회원의 주문서 (다른 회원으로 다시 로그인했으면 없음) */
	private static OrderSheet own(HttpSession session, String key, LoginMember login) {
		OrderSheet sheet = sheets(session).get(key);
		return sheet != null && sheet.memberId().equals(login.getMemberId()) ? sheet : null;
	}

	/** 오래된 것부터 버리는 작은 지도 (세션이 끝없이 커지지 않게) */
	static class Recent<K, V> extends LinkedHashMap<K, V> implements Serializable {
		private static final long serialVersionUID = 1L;
		private final int max;

		Recent(int max) {
			this.max = max;
		}

		@Override
		protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {
			return size() > max;
		}
	}

	interface Action {
		Object run();
	}

	/** 없는 주문 404, 주문·결제할 수 없음 400 (문장은 화면에 그대로) */
	static ResponseEntity<?> run(Action action) {
		try {
			return ResponseEntity.ok(action.run());
		} catch (PaymentService.OrderNotFoundException e) {
			return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiError.of(e.getMessage()));
		} catch (OrderException | CartException e) {
			return ResponseEntity.badRequest().body(ApiError.of(e.getMessage()));
		}
	}

	private static ResponseEntity<ApiError> sheetGone() {
		return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiError.of("주문서가 만료되었습니다. 장바구니나 상품에서 다시 주문해 주세요."));
	}

	static ResponseEntity<ApiError> needLogin() {
		return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiError.of("로그인이 필요합니다."));
	}
}
