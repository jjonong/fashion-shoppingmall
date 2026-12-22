package com.fashionmall.member.web;

import com.fashionmall.common.web.Channels;

import java.time.format.DateTimeFormatter;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.fashionmall.common.web.ApiError;
import com.fashionmall.member.dto.LoginRequest;
import com.fashionmall.member.dto.LoginResult;
import com.fashionmall.member.service.MemberLoginService;
import com.fashionmall.member.service.MemberRules;
import com.fashionmall.order.service.CartService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/** 로그인·로그아웃·지금 로그인한 회원. 로그인 상태는 세션(쿠키)에 둔다. */
@RestController
public class AuthApiController {

	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("M월 d일 HH:mm");

	private final MemberLoginService loginService;
	private final CartService cartService;

	public AuthApiController(MemberLoginService loginService, CartService cartService) {
		this.loginService = loginService;
		this.cartService = cartService;
	}

	/** @param cartCount 장바구니에 담긴 줄 수 (머리말 표시, 비회원이면 0) */
	public record Me(LoginMember member, int cartCount) {
	}

	/**
	 * @param saveId 아이디 저장 (쿠키 1년, 끄면 지움)
	 * @param autoLogin 자동 로그인 (로그인 상태 유지 30일)
	 */
	public record LoginBody(String memberId, String password, Boolean saveId, Boolean autoLogin) {
	}

	/** 로그인 화면: 저장한 아이디 (쿠키가 HttpOnly라 화면이 직접 읽지 못해 서버가 알려 줌) */
	public record LoginForm(String savedId) {
	}

	@GetMapping("/api/login/form")
	public LoginForm loginForm(HttpServletRequest request) {
		return new LoginForm(LoginCookies.savedId(request));
	}

	/** 화면 머리말이 처음에 물어봄: 로그인 안 했으면 member가 null */
	@GetMapping("/api/me")
	public Me me(HttpSession session) {
		LoginMember login = (LoginMember) session.getAttribute(LoginMember.SESSION_KEY);
		return new Me(login, login == null ? 0 : cartService.count(login.getMemberId()));
	}

	@PostMapping("/api/login")
	public ResponseEntity<?> login(@RequestBody LoginBody body, HttpServletRequest request, HttpServletResponse response) {
		String id = body.memberId() == null ? "" : body.memberId().strip();
		String password = body.password() == null ? "" : body.password();
		if (id.isEmpty() || password.isEmpty()) {
			return fail("아이디와 비밀번호를 입력해 주세요.");
		}

		LoginResult result = loginService.login(new LoginRequest(id, password, Channels.of(request),
				request.getRemoteAddr(), request.getHeader("User-Agent")));

		return switch (result.type()) {
		case SUCCESS -> {
			// 세션 고정 공격 방지: 로그인하면 세션 아이디를 새로
			request.getSession();
			request.changeSessionId();
			LoginMember member = new LoginMember(result.memberId(), result.nickname(), result.gradeCode());
			request.getSession().setAttribute(LoginMember.SESSION_KEY, member);
			if (Boolean.TRUE.equals(body.saveId())) {
				LoginCookies.saveId(request, response, member.getMemberId());
			} else {
				LoginCookies.clear(request, response, LoginCookies.SAVED_ID);
			}
			// 이 기기에 있던 자동 로그인은 끊고, 고르면 새로
			loginService.endAutoLogin(LoginCookies.read(request, LoginCookies.AUTO_LOGIN));
			if (Boolean.TRUE.equals(body.autoLogin())) {
				LoginCookies.autoLogin(request, response,
						loginService.startAutoLogin(member.getMemberId(), Channels.of(request), request.getRemoteAddr(), request.getHeader("User-Agent")));
			} else {
				LoginCookies.clear(request, response, LoginCookies.AUTO_LOGIN);
			}
			yield ResponseEntity.ok(new Me(member, cartService.count(member.getMemberId())));
		}
		// 아이디가 있는지 알려 주지 않게 같은 문장
		case WRONG_PASSWORD, NOT_FOUND -> fail("아이디 또는 비밀번호가 맞지 않습니다.");
		case LOCKED -> fail("로그인을 " + MemberRules.LOGIN_FAIL_LIMIT + "회 연속 실패해 "
				+ result.lockedUntil().format(TIME) + "까지 로그인할 수 없습니다.");
		case DORMANT -> fail("1년 이상 로그인하지 않아 휴면 상태인 계정입니다. 휴면 해제 기능은 준비 중입니다.");
		case SUSPENDED -> fail("이용이 정지된 계정입니다"
				+ (result.suspendedUntil() == null ? "" : " (" + result.suspendedUntil().format(TIME) + "까지)")
				+ ". 고객센터로 문의해 주세요.");
		};
	}

	@PostMapping("/api/logout")
	public ResponseEntity<Void> logout(HttpSession session, HttpServletRequest request, HttpServletResponse response) {
		// 자동 로그인도 끊음 (저장한 아이디는 남김)
		loginService.endAutoLogin(LoginCookies.read(request, LoginCookies.AUTO_LOGIN));
		LoginCookies.clear(request, response, LoginCookies.AUTO_LOGIN);
		session.invalidate();
		return ResponseEntity.noContent().build();
	}

	private static ResponseEntity<ApiError> fail(String message) {
		return ResponseEntity.badRequest().body(ApiError.of(message));
	}
}
