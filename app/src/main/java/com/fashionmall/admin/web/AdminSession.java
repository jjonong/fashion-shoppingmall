package com.fashionmall.admin.web;

import java.time.Clock;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.fashionmall.admin.service.AdminLoginService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * 운영자 로그인 세션을 만들고 확인하는 곳 (고객·브랜드 관리자 로그인과 따로).
 * 요청마다 상태·역할·권한을 DB에서 다시 읽고, 일정 시간 쓰지 않으면 로그아웃한다(안전성 확보조치 기준 제6조 4항).
 */
@Component
public class AdminSession {

	public static final String ID_KEY = "loginAdmin";
	private static final String STAMP_KEY = "loginAdminStamp";
	private static final String SEEN_KEY = "loginAdminSeen";

	private final AdminLoginService loginService;
	private final Clock clock;
	private final int idleMinutes;

	public AdminSession(AdminLoginService loginService, Clock clock, @Value("${fashionmall.admin.idle-minutes:30}") int idleMinutes) {
		this.loginService = loginService;
		this.clock = clock;
		this.idleMinutes = idleMinutes;
	}

	public void start(HttpServletRequest request, AdminLoginService.Current c) {
		request.getSession();
		request.changeSessionId(); // 로그인하면 세션 아이디를 바꿈 (세션 고정 공격 방지)
		HttpSession session = request.getSession();
		session.setAttribute(ID_KEY, c.user().adminId());
		restamp(session, c);
		session.setAttribute(SEEN_KEY, clock.millis());
	}

	/** 비밀번호를 바꾼 이 브라우저는 계속 로그인 */
	public void restamp(HttpSession session, AdminLoginService.Current c) {
		session.setAttribute(STAMP_KEY, c.stamp());
	}

	/** 지금 값으로 새로 읽은 운영자, 로그인하지 않았거나 더 쓸 수 없으면 null */
	public AdminLoginService.Current current(HttpSession session) {
		if (session == null || !(session.getAttribute(ID_KEY) instanceof String id)) {
			return null;
		}
		boolean idle = !(session.getAttribute(SEEN_KEY) instanceof Long seen) || clock.millis() - seen > idleMinutes * 60_000L;
		AdminLoginService.Current c = idle ? null : loginService.current(id);
		if (c == null || !c.stamp().equals(session.getAttribute(STAMP_KEY))) {
			end(session);
			return null;
		}
		session.setAttribute(SEEN_KEY, clock.millis());
		return c;
	}

	public void end(HttpSession session) {
		session.removeAttribute(ID_KEY);
		session.removeAttribute(STAMP_KEY);
		session.removeAttribute(SEEN_KEY);
	}

	public int idleMinutes() {
		return idleMinutes;
	}
}
