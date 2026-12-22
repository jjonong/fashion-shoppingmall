package com.fashionmall.common.security;

import java.io.IOException;
import java.util.List;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import com.fashionmall.member.web.LoginMember;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * 주소별 요청 제한 (IP 또는 로그인 회원 기준). 넘으면 429 + Retry-After.
 * 아이디·주문 번호처럼 요청 내용으로 세는 제한은 컨트롤러가 {@link RateLimiter}를 직접 부른다.
 * <p>
 * IP는 {@code getRemoteAddr()}만 쓴다: 사용자가 마음대로 보내는 X-Forwarded-For는 믿지 않음
 * (프록시 뒤에 둘 때는 {@code server.forward-headers-strategy}로 믿을 수 있는 프록시 값만 받게 설정).
 */
@Component
@Order(2)
public class RateLimitFilter extends OncePerRequestFilter {

	private record Route(String method, String pattern, String policy, boolean byMember) {
	}

	private static final List<Route> ROUTES = List.of(
			new Route("POST", "/api/login", "login", false),
			new Route("POST", "/api/login/social", "login", false),
			new Route("POST", "/api/partner/login", "login", false),
			new Route("POST", "/api/partner/login/verify", "login", false),
			new Route("POST", "/api/partner/login/resend", "verify-send", false),
			new Route("POST", "/api/guest/orders/lookup", "guest-order", false),
			new Route("POST", "/api/password/reset/request", "reset", false),
			new Route("POST", "/api/join/identity/send", "verify-send", false),
			new Route("POST", "/api/join/email/send", "verify-send", false),
			new Route("POST", "/api/find/identity/send", "verify-send", false),
			new Route("POST", "/api/my/info/phone/send", "verify-send", false),
			new Route("POST", "/api/my/info/email/send", "verify-send", false),
			new Route("POST", "/api/find/id", "lookup", false),
			new Route("GET", "/api/join/check", "lookup", false),
			new Route("GET", "/api/my/info/nickname/check", "lookup", false),
			new Route("POST", "/api/coupons/*/download", "coupon", true),
			new Route("POST", "/api/my/coupons/register", "coupon", true),
			new Route("GET", "/api/search", "search", false));

	private final AntPathMatcher matcher = new AntPathMatcher();
	private final RateLimiter limiter;

	public RateLimitFilter(RateLimiter limiter) {
		this.limiter = limiter;
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		return !request.getRequestURI().startsWith("/api/");
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		String path = request.getRequestURI();
		for (Route r : ROUTES) {
			if (r.method().equals(request.getMethod()) && matcher.match(r.pattern(), path)) {
				long wait = limiter.acquire(r.policy(), key(request, r.byMember()));
				if (wait > 0) {
					response.setHeader("Retry-After", String.valueOf(wait));
					ApiErrorWriter.write(response, 429, RateLimiter.message(wait));
					return;
				}
				break;
			}
		}
		chain.doFilter(request, response);
	}

	private static String key(HttpServletRequest request, boolean byMember) {
		if (byMember) {
			HttpSession session = request.getSession(false);
			if (session != null && session.getAttribute(LoginMember.SESSION_KEY) instanceof LoginMember m) {
				return "m:" + m.getMemberId();
			}
		}
		return "ip:" + request.getRemoteAddr();
	}

}
