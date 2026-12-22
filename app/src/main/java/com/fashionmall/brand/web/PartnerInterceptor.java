package com.fashionmall.brand.web;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/** 브랜드 관리자 센터 API(/api/partner/**)는 브랜드 관리자로 로그인한 세션만 (로그인·로그아웃·지금 로그인한 관리자는 제외) */
@Component
public class PartnerInterceptor implements HandlerInterceptor {

	public static final String USER_ATTR = "partnerUser";

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
		HttpSession session = request.getSession(false);
		Object user = session == null ? null : session.getAttribute(PartnerUser.SESSION_KEY);
		if (user instanceof PartnerUser p) {
			request.setAttribute(USER_ATTR, p);
			return true;
		}
		response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.setCharacterEncoding("UTF-8");
		response.getWriter().write("{\"field\":null,\"message\":\"브랜드 관리자로 로그인해 주세요.\",\"step\":null}");
		return false;
	}
}
