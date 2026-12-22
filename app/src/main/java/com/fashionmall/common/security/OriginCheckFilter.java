package com.fashionmall.common.security;

import java.io.IOException;
import java.net.URI;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 다른 사이트에서 보낸 상태 변경 요청 막기 (보안 기준서 5.3 CSRF의 Origin/Referer 검증).
 * 세션 쿠키 SameSite=Lax, POST는 JSON만 받음(다른 사이트의 폼으로는 못 보냄)에 더한 세 번째 겹.
 * <p>
 * POST·PUT·PATCH·DELETE에서 Origin이 있으면 허용 목록에 있어야 하고, 없으면 Referer의 출처로 본다.
 * 둘 다 없으면 브라우저가 아닌 요청(서버 간 호출·테스트)으로 보고 통과(브라우저는 이런 요청에 Origin을 붙임).
 * 결제사 웹훅은 브라우저가 보내지 않으므로 제외.
 */
@Component
@Order(1)
public class OriginCheckFilter extends OncePerRequestFilter {

	private static final Set<String> UNSAFE = Set.of("POST", "PUT", "PATCH", "DELETE");

	private final Set<String> allowed;

	public OriginCheckFilter(@Value("${fashionmall.security.allowed-origins}") String allowedOrigins) {
		this.allowed = Arrays.stream(allowedOrigins.split(",")).map(String::trim).filter(s -> !s.isEmpty()).collect(Collectors.toSet());
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		String path = request.getRequestURI();
		return !UNSAFE.contains(request.getMethod()) || !path.startsWith("/api/") || path.equals("/api/payments/toss/webhook");
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		String origin = request.getHeader("Origin");
		if (origin == null) {
			origin = originOf(request.getHeader("Referer"));
		}
		if (origin != null && !allowed.contains(origin)) {
			ApiErrorWriter.write(response, 403, "허용되지 않은 곳에서 보낸 요청입니다.");
			return;
		}
		chain.doFilter(request, response);
	}

	/** Referer 주소의 출처(scheme://host[:port]), 읽을 수 없으면 "null"(막힘) */
	private static String originOf(String referer) {
		if (referer == null || referer.isBlank()) {
			return null;
		}
		try {
			URI u = URI.create(referer);
			if (u.getScheme() == null || u.getHost() == null) {
				return "null";
			}
			return u.getScheme() + "://" + u.getHost() + (u.getPort() == -1 ? "" : ":" + u.getPort());
		} catch (IllegalArgumentException e) {
			return "null";
		}
	}

}
