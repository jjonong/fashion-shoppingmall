package com.fashionmall.member.web;

import java.time.format.DateTimeFormatter;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.fashionmall.member.dto.LoginRequest;
import com.fashionmall.member.dto.LoginResult;
import com.fashionmall.member.service.MemberLoginService;
import com.fashionmall.member.service.MemberRules;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * 로그인·로그아웃 (화면 시안 login.html). 로그인 상태는 서버 세션에 {@link LoginMember}로.
 * 자동 로그인·소셜 로그인·비회원 주문 조회·아이디 찾기·비밀번호 재설정은 백엔드를 만든 뒤에 붙인다.
 */
@Controller
public class LoginController {

	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("M월 d일 HH:mm");

	private final MemberLoginService loginService;

	public LoginController(MemberLoginService loginService) {
		this.loginService = loginService;
	}

	@GetMapping("/login")
	public String loginForm(@RequestParam(required = false) String redirect, HttpSession session, Model model) {
		if (session.getAttribute(LoginMember.SESSION_KEY) != null) {
			return "redirect:/";
		}
		model.addAttribute("redirect", redirect);
		return "member/login";
	}

	@PostMapping("/login")
	public String login(@RequestParam(defaultValue = "") String memberId, @RequestParam(defaultValue = "") String password,
			@RequestParam(required = false) String redirect, HttpServletRequest request, Model model) {
		String id = memberId.strip();
		if (id.isEmpty() || password.isEmpty()) {
			return fail(model, id, redirect, "아이디와 비밀번호를 입력해 주세요.");
		}

		LoginResult result = loginService.login(new LoginRequest(id, password, Channels.of(request),
				request.getRemoteAddr(), request.getHeader("User-Agent")));

		switch (result.type()) {
		case SUCCESS -> {
			// 세션 고정 공격 방지: 로그인하면 세션 아이디를 새로
			request.getSession();
			request.changeSessionId();
			request.getSession().setAttribute(LoginMember.SESSION_KEY,
					new LoginMember(result.memberId(), result.nickname(), result.gradeCode()));
			return "redirect:" + safeRedirect(redirect);
		}
		case WRONG_PASSWORD, NOT_FOUND -> {
			// 아이디가 있는지 알려 주지 않게 같은 문장
			return fail(model, id, redirect, "아이디 또는 비밀번호가 맞지 않습니다.");
		}
		case LOCKED -> {
			return fail(model, id, redirect, "로그인을 " + MemberRules.LOGIN_FAIL_LIMIT + "회 연속 실패해 "
					+ result.lockedUntil().format(TIME) + "까지 로그인할 수 없습니다.");
		}
		case DORMANT -> {
			return fail(model, id, redirect, "1년 이상 로그인하지 않아 휴면 상태인 계정입니다. 휴면 해제 기능은 준비 중입니다.");
		}
		case SUSPENDED -> {
			String until = result.suspendedUntil() == null ? "" : " (" + result.suspendedUntil().format(TIME) + "까지)";
			return fail(model, id, redirect, "이용이 정지된 계정입니다" + until + ". 고객센터로 문의해 주세요.");
		}
		default -> throw new IllegalStateException(result.type().name());
		}
	}

	@PostMapping("/logout")
	public String logout(HttpSession session) {
		session.invalidate();
		return "redirect:/";
	}

	private static String fail(Model model, String memberId, String redirect, String message) {
		model.addAttribute("memberId", memberId);
		model.addAttribute("redirect", redirect);
		model.addAttribute("error", message);
		return "member/login";
	}

	/** 로그인 후 돌아갈 주소: 우리 사이트 안의 경로만 (다른 사이트로 보내는 주소 조작 방지) */
	static String safeRedirect(String redirect) {
		if (redirect == null || !redirect.startsWith("/") || redirect.startsWith("//") || redirect.contains("\\")) {
			return "/";
		}
		return redirect;
	}

}
