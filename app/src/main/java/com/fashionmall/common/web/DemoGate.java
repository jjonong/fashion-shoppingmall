package com.fashionmall.common.web;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 연습용 기능을 끄는 문 ({@code fashionmall.demo.enabled=false}일 때 {@link WebConfig}가 등록). 실제 문자·메일·소셜·택배사·운영자 이체 대신
 * 만들어 둔 기능이라 외부에 공개하면 남의 계정으로 로그인하거나 브랜드가 스스로 검수·지급할 수 있다.
 * <p>
 * 연습용 주소를 새로 만들면 아래 목록에 추가한다. 브랜드 관리자 센터는 {@code demo-}로 시작하는 이름이면 자동으로 막힌다.
 */
public class DemoGate implements HandlerInterceptor {

	/** 인증번호·재설정 링크를 화면에 보여 주는 요청: 문자·메일 발송을 연결하기 전에는 받지 않음 */
	public static final List<String> SENDS = List.of("/api/join/identity/send", "/api/join/identity/verify", "/api/join/email/send",
			"/api/find/identity/send", "/api/my/info/phone/send", "/api/my/info/email/send", "/api/password/reset/request", "/api/dormant/request",
			"/api/guest/phone/send",
			"/api/partner/login", "/api/partner/login/resend");

	/** 실제 연동·운영자 처리 대신 만든 요청: 없는 주소처럼 */
	public static final List<String> SHORTCUTS = List.of("/api/login/social", "/api/my/info/social/{provider}",
			"/api/partner/products/*/demo-*", "/api/partner/settlements/*/demo-*", "/api/partner/shipments/*/*/demo-*");

	private final HttpStatus status;
	private final String message;

	private DemoGate(HttpStatus status, String message) {
		this.status = status;
		this.message = message;
	}

	static DemoGate sends() {
		return new DemoGate(HttpStatus.SERVICE_UNAVAILABLE, "문자·메일 발송이 아직 연결되지 않아 지금은 이용할 수 없습니다.");
	}

	static DemoGate shortcuts() {
		return new DemoGate(HttpStatus.NOT_FOUND, "찾는 주소가 없습니다.");
	}

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		throw new ResponseStatusException(status, message);
	}
}
