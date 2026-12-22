package com.fashionmall.member.web;

import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import com.fashionmall.common.web.Channels;
import com.fashionmall.member.dto.AutoLoginResult;
import com.fashionmall.member.service.MemberLoginService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * 자동 로그인: 로그인 세션이 없는데 자동 로그인 쿠키가 있으면 API를 처리하기 전에 로그인을 이어 간다
 * (브라우저를 다시 열었거나 서버 세션이 만료된 뒤). 새 토큰으로 쿠키를 바꾸고, 만료·폐기된 토큰이면 쿠키를 지운다.
 */
@Component
public class AutoLoginInterceptor implements HandlerInterceptor {

	private final MemberLoginService loginService;

	public AutoLoginInterceptor(MemberLoginService loginService) {
		this.loginService = loginService;
	}

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		HttpSession session = request.getSession(false);
		if (session != null && session.getAttribute(LoginMember.SESSION_KEY) != null) {
			return true;
		}
		String token = LoginCookies.read(request, LoginCookies.AUTO_LOGIN);
		if (token == null || token.isEmpty()) {
			return true;
		}
		AutoLoginResult r = loginService.resumeAutoLogin(token, Channels.of(request), request.getRemoteAddr(),
				request.getHeader("User-Agent"));
		switch (r.type()) {
		case SUCCESS -> {
			request.getSession();
			request.changeSessionId(); // 로그인과 같이 세션 아이디를 새로
			request.getSession().setAttribute(LoginMember.SESSION_KEY, new LoginMember(r.memberId(), r.nickname(), r.gradeCode()));
			if (r.newToken() != null) {
				LoginCookies.autoLogin(request, response, r.newToken());
			}
		}
		case ENDED -> LoginCookies.clear(request, response, LoginCookies.AUTO_LOGIN);
		case NOT_FOUND -> {
			// 다른 요청이 방금 바꾼 토큰일 수 있어 쿠키를 지우지 않음 (그 요청의 응답이 새 쿠키를 줌)
		}
		}
		return true;
	}

}
