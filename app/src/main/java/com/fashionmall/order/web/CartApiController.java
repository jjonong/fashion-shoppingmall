package com.fashionmall.order.web;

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
import com.fashionmall.member.web.LoginMember;
import com.fashionmall.order.dto.CartAddLine;
import com.fashionmall.order.service.CartException;
import com.fashionmall.order.service.CartService;

/**
 * 장바구니 API (로그인 회원만, 아니면 401. 비회원 장바구니 계산 {@code /api/cart/guest}만 누구나). 고치는 요청은 JSON 본문만 받음(다른 사이트의 폼이 대신 보내지 못하게).
 * <p>
 * 체크박스로 고르지 않은 줄은 저장하지 않고 화면이 {@code off}(줄 키 목록)로 보냄: 고치는 요청은 고친 뒤의 장바구니를 같은 기준으로 돌려줌.
 * 줄 키 = 상품 코드-옵션 번호.
 */
@RestController
public class CartApiController {

	private final CartService cartService;

	public CartApiController(CartService cartService) {
		this.cartService = cartService;
	}

	public record AddBody(List<CartAddLine> lines) {
	}

	/** 비회원 장바구니: 브라우저에 둔 줄 + 고르지 않은 줄 키 */
	public record GuestBody(List<CartAddLine> lines, List<String> off) {
	}

	public record QuantityBody(int quantity, List<String> off) {
	}

	public record OptionBody(int optionNo, List<String> off) {
	}

	public record RemoveBody(List<String> keys, List<String> off) {
	}

	/** @param off 고르지 않은 줄 키, 쉼표로 */
	@GetMapping("/api/cart")
	public ResponseEntity<?> view(@RequestParam(defaultValue = "") List<String> off,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		if (login == null) {
			return needLogin();
		}
		return ResponseEntity.ok(PageData.of(cartService.view(login.getMemberId(), off)));
	}

	/** 담기 (상품 상세에서 고른 옵션들) → 담긴 줄 수 */
	@PostMapping("/api/cart")
	public ResponseEntity<?> add(@RequestBody AddBody body,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		if (login == null) {
			return needLogin();
		}
		return run(() -> {
			cartService.add(login.getMemberId(), body.lines());
			return Map.of("cartCount", cartService.count(login.getMemberId()));
		});
	}

	/** 비회원 장바구니 보기 (저장하지 않고 지금 값으로 계산만) */
	@PostMapping("/api/cart/guest")
	public PageData<?> guest(@RequestBody GuestBody body) {
		return PageData.of(cartService.viewGuest(body.lines(), body.off()));
	}

	/** 로그인한 뒤 브라우저에 있던 비회원 장바구니를 회원 장바구니에 합침 → 담긴 줄 수 */
	@PostMapping("/api/cart/merge")
	public ResponseEntity<?> merge(@RequestBody AddBody body,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		if (login == null) {
			return needLogin();
		}
		return run(() -> {
			cartService.merge(login.getMemberId(), body.lines());
			return Map.of("cartCount", cartService.count(login.getMemberId()));
		});
	}

	@PostMapping("/api/cart/lines/{key}/quantity")
	public ResponseEntity<?> quantity(@PathVariable String key, @RequestBody QuantityBody body,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		if (login == null) {
			return needLogin();
		}
		Key k = Key.parse(key);
		if (k == null) {
			return notFound();
		}
		return run(() -> {
			cartService.changeQuantity(login.getMemberId(), k.productCode(), k.optionNo(), body.quantity());
			return cartService.view(login.getMemberId(), body.off());
		});
	}

	@PostMapping("/api/cart/lines/{key}/option")
	public ResponseEntity<?> option(@PathVariable String key, @RequestBody OptionBody body,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		if (login == null) {
			return needLogin();
		}
		Key k = Key.parse(key);
		if (k == null) {
			return notFound();
		}
		return run(() -> {
			cartService.changeOption(login.getMemberId(), k.productCode(), k.optionNo(), body.optionNo());
			return cartService.view(login.getMemberId(), body.off());
		});
	}

	/** 고른 줄 지우기 */
	@PostMapping("/api/cart/remove")
	public ResponseEntity<?> remove(@RequestBody RemoveBody body,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		if (login == null) {
			return needLogin();
		}
		cartService.remove(login.getMemberId(), body.keys() == null ? List.of() : body.keys());
		return ResponseEntity.ok(cartService.view(login.getMemberId(), body.off()));
	}

	// ----------------------------------------------------------------

	/** 줄 키 "상품 코드-옵션 번호" */
	record Key(String productCode, int optionNo) {
		static Key parse(String key) {
			int dash = key.lastIndexOf('-');
			if (dash < 1) {
				return null;
			}
			try {
				return new Key(key.substring(0, dash), Integer.parseInt(key.substring(dash + 1)));
			} catch (NumberFormatException e) {
				return null;
			}
		}
	}

	private interface Action {
		Object run();
	}

	/** 장바구니에 없는 줄 = 404, 담거나 고칠 수 없음 = 400 (문장은 화면에 그대로) */
	private static ResponseEntity<?> run(Action action) {
		try {
			return ResponseEntity.ok(action.run());
		} catch (CartService.CartLineNotFoundException e) {
			return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiError.of(e.getMessage()));
		} catch (CartException e) {
			return ResponseEntity.badRequest().body(ApiError.of(e.getMessage()));
		}
	}

	private static ResponseEntity<ApiError> notFound() {
		return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiError.of("장바구니에 없는 상품입니다. 화면을 새로 고쳐 주세요."));
	}

	private static ResponseEntity<ApiError> needLogin() {
		return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiError.of("로그인이 필요합니다."));
	}
}
