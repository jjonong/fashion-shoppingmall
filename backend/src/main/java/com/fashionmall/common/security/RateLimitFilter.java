package com.fashionmall.common.security;

import java.io.IOException;
import java.util.List;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import com.fashionmall.admin.web.AdminSession;
import com.fashionmall.brand.web.PartnerUser;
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

	/** 무엇별로 세는지 (로그인하지 않았으면 IP) */
	private enum Who {
		IP, MEMBER, PARTNER, ADMIN
	}

	private record Route(String method, String pattern, String policy, Who who) {
		Route(String method, String pattern, String policy, boolean byMember) {
			this(method, pattern, policy, byMember ? Who.MEMBER : Who.IP);
		}
	}

	private static final List<Route> ROUTES = List.of(
			new Route("POST", "/api/login", "login", false),
			new Route("POST", "/api/login/social", "login", false),
			new Route("POST", "/api/partner/login", "login", false),
			new Route("POST", "/api/partner/login/verify", "login", false),
			new Route("POST", "/api/partner/login/resend", "verify-send", false),
			new Route("POST", "/api/partner/login/password", "login", false),
			new Route("POST", "/api/partner/password", "password", false),
			new Route("POST", "/api/admin/login", "login", false),
			new Route("POST", "/api/admin/login/verify", "login", false),
			new Route("POST", "/api/admin/login/password", "login", false),
			new Route("POST", "/api/admin/password", "password", false),
			new Route("POST", "/api/guest/orders/lookup", "guest-order", false),
			new Route("POST", "/api/password/reset/request", "reset", false),
			new Route("POST", "/api/dormant/request", "verify-send", false),
			new Route("POST", "/api/join/identity/send", "verify-send", false),
			new Route("POST", "/api/join/email/send", "verify-send", false),
			new Route("POST", "/api/find/identity/send", "verify-send", false),
			new Route("POST", "/api/my/info/phone/send", "verify-send", false),
			new Route("POST", "/api/my/info/email/send", "verify-send", false),
			new Route("POST", "/api/guest/phone/send", "verify-send", false),
			new Route("POST", "/api/find/id", "lookup", false),
			new Route("GET", "/api/join/check", "lookup", false),
			new Route("GET", "/api/my/info/nickname/check", "lookup", false),
			new Route("POST", "/api/coupons/*/download", "coupon", true),
			new Route("POST", "/api/my/coupons/register", "coupon", true),
			new Route("GET", "/api/search", "search", false),
			new Route("POST", "/api/visits", "visit", false),
			new Route("POST", "/api/visits/stay", "stay", false),
			new Route("POST", "/api/cart/guest", "guest-cart", false),
			new Route("POST", "/api/chat", "chat", true),
			new Route("POST", "/api/recent", "recent", false),
			new Route("POST", "/api/recent/picks", "recent", false),
			new Route("GET", "/api/products/*/review-summary", "recent", false),
			new Route("GET", "/api/products/*/related", "recent", false),
			new Route("POST", "/api/taste", "taste", true),
			new Route("POST", "/api/partner/ai/**", "partner-ai", Who.PARTNER),
			new Route("POST", "/api/admin/assistant", "admin-ai", Who.ADMIN),
			new Route("POST", "/api/admin/products/*/ai-check", "inspect-ai", Who.ADMIN),
			// 재고를 잡거나 결제사를 부르는 요청
			new Route("POST", "/api/orders", "order", true),
			new Route("POST", "/api/orders/*/payments", "payment", true),
			new Route("POST", "/api/payments/confirm", "payment", true),
			new Route("POST", "/api/my/claims", "claim", true),
			new Route("POST", "/api/my/claims/*/*/payment", "claim", true),
			new Route("POST", "/api/my/claims/*/*/refund-account", "claim", true),
			new Route("POST", "/api/my/cancels/*/*/refund-account", "claim", true),
			new Route("POST", "/api/my/cancels", "claim", true),
			new Route("POST", "/api/my/orders/*/delivery", "claim", true),
			// 사진 (읽어서 다시 저장하느라 CPU·디스크를 씀)
			new Route("POST", "/api/my/reviews", "review-upload", true),
			new Route("POST", "/api/my/reviews/*/*", "review-upload", true),
			new Route("POST", "/api/products/*/questions", "question", true),
			new Route("POST", "/api/my/questions/*/*", "question", true),
			new Route("POST", "/api/partner/images", "partner-upload", Who.PARTNER),
			new Route("POST", "/api/admin/brand-logos", "admin-upload", Who.ADMIN),
			new Route("POST", "/api/admin/members/*/unmask", "admin-unmask", Who.ADMIN),
			new Route("POST", "/api/admin/orders/*/unmask", "admin-unmask", Who.ADMIN),
			new Route("POST", "/api/admin/claims/*/*/pickup", "admin-unmask", Who.ADMIN),
			// 로그인한 세션에서 지금 비밀번호를 대입해 보는 것
			new Route("POST", "/api/my/info/password", "password", true),
			new Route("POST", "/api/my/info/withdraw", "password", true));

	private final AntPathMatcher matcher = new AntPathMatcher();
	private final RateLimiter limiter;

	public RateLimitFilter(RateLimiter limiter) {
		this.limiter = limiter;
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		return !ApiPaths.of(request).startsWith("/api/");
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		String path = ApiPaths.of(request);
		for (Route r : ROUTES) {
			if (r.method().equals(request.getMethod()) && matcher.match(r.pattern(), path)) {
				long wait = limiter.acquire(r.policy(), key(request, r.who()));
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

	private static String key(HttpServletRequest request, Who who) {
		HttpSession session = who == Who.IP ? null : request.getSession(false);
		if (session != null) {
			if (who == Who.MEMBER && session.getAttribute(LoginMember.SESSION_KEY) instanceof LoginMember m) {
				return "m:" + m.getMemberId();
			}
			if (who == Who.PARTNER && session.getAttribute(PartnerUser.SESSION_KEY) instanceof PartnerUser p) {
				return "b:" + p.brandUserId();
			}
			if (who == Who.ADMIN && session.getAttribute(AdminSession.ID_KEY) instanceof String id) {
				return "a:" + id;
			}
		}
		return "ip:" + request.getRemoteAddr();
	}

}
