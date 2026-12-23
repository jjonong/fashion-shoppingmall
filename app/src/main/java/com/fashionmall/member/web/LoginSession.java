package com.fashionmall.member.web;

import org.springframework.stereotype.Component;

import com.fashionmall.member.service.MemberLoginService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * 고객 로그인 세션을 만들고 확인하는 곳. 세션에 로그인할 때의 확인값(비밀번호 해시의 SHA-256)을 함께 두고 요청마다 지금 값과 비교해,
 * 이용 정지·휴면·탈퇴했거나 비밀번호가 바뀐 계정은 다른 브라우저에 남은 로그인도 바로 끝낸다.
 */
@Component
public class LoginSession {

	private static final String STAMP_KEY = "loginStamp";

	private final MemberLoginService loginService;

	public LoginSession(MemberLoginService loginService) {
		this.loginService = loginService;
	}

	/** 로그인: 세션 고정 공격을 막으려고 세션 아이디를 새로 만들고 회원을 둠 */
	public void start(HttpServletRequest request, LoginMember member) {
		request.getSession();
		request.changeSessionId();
		HttpSession session = request.getSession();
		session.setAttribute(LoginMember.SESSION_KEY, member);
		session.setAttribute(STAMP_KEY, loginService.sessionStamp(member.getMemberId()));
	}

	/** 비밀번호를 바꾼 이 브라우저는 로그인을 이어 감 (다른 브라우저는 다음 요청에서 끝남) */
	public void passwordChanged(HttpServletRequest request, LoginMember member) {
		start(request, member);
	}

	/** 로그인한 세션이 지금도 유효한지. 아니면 세션을 통째로 지움(주문서 등 그 회원의 값도 남기지 않게) */
	public boolean check(HttpSession session) {
		if (session == null || !(session.getAttribute(LoginMember.SESSION_KEY) instanceof LoginMember m)) {
			return false;
		}
		String now = loginService.sessionStamp(m.getMemberId());
		if (now != null && now.equals(session.getAttribute(STAMP_KEY))) {
			return true;
		}
		session.invalidate();
		return false;
	}
}
