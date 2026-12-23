package com.fashionmall.brand.web;

import java.io.IOException;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** 브랜드 관리자 센터 API(/api/partner/**)는 브랜드 관리자로 로그인한 세션만 (로그인·로그아웃·지금 로그인한 관리자는 제외) */
@Component
public class PartnerInterceptor implements HandlerInterceptor {

	public static final String USER_ATTR = "partnerUser";

	private final PartnerSession partnerSession;

	public PartnerInterceptor(PartnerSession partnerSession) {
		this.partnerSession = partnerSession;
	}

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
		PartnerUser user = partnerSession.current(request.getSession(false));
		if (user != null && user.brands().isEmpty()) {
			return fail(response, HttpServletResponse.SC_FORBIDDEN, "담당 브랜드가 없습니다. 입점사 대표 관리자에게 담당 브랜드 지정을 요청해 주세요.");
		}
		if (user != null) {
			request.setAttribute(USER_ATTR, user);
			return true;
		}
		return fail(response, HttpServletResponse.SC_UNAUTHORIZED, "브랜드 관리자로 로그인해 주세요.");
	}

	private static boolean fail(HttpServletResponse response, int status, String message) throws IOException {
		response.setStatus(status);
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.setCharacterEncoding("UTF-8");
		response.getWriter().write("{\"field\":null,\"message\":\"" + message + "\",\"step\":null}");
		return false;
	}
}
