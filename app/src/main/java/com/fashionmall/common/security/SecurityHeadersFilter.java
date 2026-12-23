package com.fashionmall.common.security;

import java.io.IOException;
import java.util.List;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 보안 헤더 (보안 기준서 5.6). 서버는 JSON과 리뷰 사진만 내보내므로 API 응답은 아무것도 불러오거나 다른 화면에 끼워지지 않게.
 * 개인정보가 담긴 응답은 브라우저·프록시가 저장하지 않게 no-store (공용 PC에서 뒤로 가기·캐시로 보이지 않게).
 * 화면(HTML)의 CSP는 frontend 빌드가 index.html에 넣는다.
 */
@Component
@Order(0)
public class SecurityHeadersFilter extends OncePerRequestFilter {

	private static final List<String> NO_STORE = List.of("/api/me", "/api/my/", "/api/guest/", "/api/find/", "/api/password/", "/api/dormant",
			"/api/join", "/api/order-sheets", "/api/orders", "/api/cart", "/api/login", "/api/payments", "/api/claim", "/api/chat", "/api/partner", "/api/admin");

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		response.setHeader("X-Content-Type-Options", "nosniff");
		response.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
		response.setHeader("X-Frame-Options", "DENY");
		String path = ApiPaths.of(request);
		if (path.startsWith("/api/")) {
			response.setHeader("Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'");
			if (NO_STORE.stream().anyMatch(path::startsWith)) {
				response.setHeader("Cache-Control", "no-store");
			}
		}
		chain.doFilter(request, response);
	}

}
