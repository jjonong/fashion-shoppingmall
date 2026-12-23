package com.fashionmall.admin.web;

import java.util.Arrays;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;

import com.fashionmall.admin.service.AdminLoginService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** 운영자 API(/api/admin/**): 접속 IP → 로그인 → {@link AdminAllow} 권한 순서로 확인 */
@Component
public class AdminInterceptor implements HandlerInterceptor {

	public static final String USER_ATTR = "adminUser";

	private final AdminSession adminSession;
	private final List<String> allowedIps;

	/** @param allowedIps 운영자 페이지에 들어올 수 있는 IP (쉼표로 여러 개, 비우면 제한 없음) */
	public AdminInterceptor(AdminSession adminSession, @Value("${fashionmall.admin.allowed-ips:}") String allowedIps) {
		this.adminSession = adminSession;
		this.allowedIps = Arrays.stream(allowedIps.split(",")).map(String::strip).filter(s -> !s.isEmpty()).toList();
	}

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		if (!allowedIps.isEmpty() && !allowedIps.contains(request.getRemoteAddr())) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "찾는 주소가 없습니다.");
		}
		AdminAllow allow = handler instanceof HandlerMethod m ? m.getMethodAnnotation(AdminAllow.class) : null;
		if (allow != null && AdminAllow.OPEN.equals(allow.value())) {
			return true;
		}
		AdminLoginService.Current c = adminSession.current(request.getSession(false));
		if (c == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "운영자로 로그인해 주세요.");
		}
		if (allow == null || !AdminAllow.ANY.equals(allow.value()) && !c.user().can(allow.value())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "이 업무를 할 수 있는 권한이 없습니다.");
		}
		request.setAttribute(USER_ATTR, c.user());
		return true;
	}
}
