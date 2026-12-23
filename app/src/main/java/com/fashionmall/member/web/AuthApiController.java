package com.fashionmall.member.web;

import com.fashionmall.common.web.Channels;

import java.time.format.DateTimeFormatter;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.fashionmall.common.web.ApiError;
import com.fashionmall.member.dto.LoginRequest;
import com.fashionmall.member.dto.LoginResult;
import com.fashionmall.member.dto.LoginResultType;
import com.fashionmall.member.service.MemberInfoException;
import com.fashionmall.member.service.MemberInfoService;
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
	private final MemberInfoService infoService;
	private final CartService cartService;
	private final LoginSession loginSession;
	private final boolean demo;

	public AuthApiController(MemberLoginService loginService, MemberInfoService infoService, CartService cartService,
			LoginSession loginSession, @Value("${fashionmall.demo.enabled:false}") boolean demo) {
		this.loginSession = loginSession;
		this.demo = demo;
		this.loginService = loginService;
		this.infoService = infoService;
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
	public record LoginForm(String savedId, List<Provider> providers) {
	}

	public record Provider(String code, String name) {
	}

	/** 소셜 로그인 (연습용 로그인 창에 적은 계정, 연동한 회원만) */
	public record SocialLoginBody(String provider, String account, Boolean autoLogin) {
	}

	@GetMapping("/api/login/form")
	public LoginForm loginForm(HttpServletRequest request) {
		return new LoginForm(LoginCookies.savedId(request),
				!demo ? List.of() : MemberInfoService.PROVIDERS.entrySet().stream().map(e -> new Provider(e.getKey(), e.getValue())).toList());
	}

	@PostMapping("/api/login/social")
	public ResponseEntity<?> socialLogin(@RequestBody SocialLoginBody body, HttpServletRequest request, HttpServletResponse response) {
		String account;
		try {
			account = MemberInfoService.practiceAccount(body.provider(), body.account());
		} catch (MemberInfoException e) {
			return fail(e.getMessage());
		}
		LoginResult result = loginService.socialLogin(body.provider(), infoService.practiceProviderUserId(body.provider(), account),
				new LoginRequest(null, null, Channels.of(request), request.getRemoteAddr(), request.getHeader("User-Agent")));
		if (result.type() == LoginResultType.NOT_FOUND) {
			return fail("이 " + MemberInfoService.PROVIDERS.get(body.provider())
					+ " 계정과 연동된 회원이 없습니다. 아이디로 로그인한 뒤 회원 정보 > 소셜 연동에서 연동해 주세요.");
		}
		return finish(result, null, body.autoLogin(), request, response);
	}

	/** 화면 머리말이 처음에 물어봄: 로그인 안 했으면 member가 null */
	@GetMapping("/api/me")
	public Me me(HttpSession session) {
		LoginMember login = (LoginMember) session.getAttribute(LoginMember.SESSION_KEY);
		if (login == null) {
			return new Me(null, 0);
		}
		// 로그인해 있는 동안 등급이 바뀌었으면(매월 1일) 새 등급으로
		String grade = loginService.currentGrade(login.getMemberId());
		if (!grade.equals(login.getGradeCode())) {
			login = new LoginMember(login.getMemberId(), login.getNickname(), grade);
			session.setAttribute(LoginMember.SESSION_KEY, login);
		}
		return new Me(login, cartService.count(login.getMemberId()));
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

		return finish(result, Boolean.TRUE.equals(body.saveId()), body.autoLogin(), request, response);
	}

	/**
	 * 로그인 결과 응답. 성공이면 세션·쿠키
	 *
	 * @param saveId 아이디 저장 (null이면 쿠키를 건드리지 않음: 소셜 로그인)
	 */
	private ResponseEntity<?> finish(LoginResult result, Boolean saveId, Boolean autoLogin, HttpServletRequest request,
			HttpServletResponse response) {
		return switch (result.type()) {
		case SUCCESS -> {
			LoginMember member = new LoginMember(result.memberId(), result.nickname(), result.gradeCode());
			loginSession.start(request, member);
			if (Boolean.TRUE.equals(saveId)) {
				LoginCookies.saveId(request, response, member.getMemberId());
			} else if (saveId != null) {
				LoginCookies.clear(request, response, LoginCookies.SAVED_ID);
			}
			// 이 기기에 있던 자동 로그인은 끊고, 고르면 새로
			loginService.endAutoLogin(LoginCookies.read(request, LoginCookies.AUTO_LOGIN));
			if (Boolean.TRUE.equals(autoLogin)) {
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
		case DORMANT -> {
			request.getSession().setAttribute(DormantApiController.SESSION_KEY, result.memberId());
			yield ResponseEntity.badRequest().body(new ApiError("dormant", "1년 이상 로그인하지 않아 휴면 상태인 계정입니다.", null));
		}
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
