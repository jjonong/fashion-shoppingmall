package com.fashionmall.brand.web;

import java.time.Clock;

import org.springframework.stereotype.Component;

import com.fashionmall.brand.service.PartnerLoginService;
import com.fashionmall.common.security.DeviceLogin;
import com.fashionmall.common.web.AutoRefresh;
import com.fashionmall.common.security.DeviceLogin.Desk;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * 브랜드 관리자 로그인 세션을 만들고 확인하는 곳. 요청마다 계정 상태·비밀번호·권한·담당 브랜드를 DB에서 다시 읽어,
 * 퇴사·이용 정지·비밀번호 변경이면 바로 로그아웃되고 담당 브랜드에서 빠지면 그 브랜드를 바로 볼 수 없다.
 */
@Component
public class PartnerSession {

	private static final String STAMP_KEY = "loginPartnerStamp";
	private static final String DEVICE_KEY = "loginPartnerDevice";
	private static final String SEEN_KEY = "loginPartnerSeen";

	private final PartnerLoginService loginService;
	private final DeviceLogin device;
	private final Clock clock;

	public PartnerSession(PartnerLoginService loginService, DeviceLogin device, Clock clock) {
		this.clock = clock;
		this.device = device;
		this.loginService = loginService;
	}

	public void start(HttpServletRequest request, PartnerLoginService.Current c) {
		request.getSession();
		request.changeSessionId(); // 로그인하면 세션 아이디를 바꿈 (세션 고정 공격 방지)
		HttpSession session = request.getSession();
		session.setAttribute(PartnerUser.SESSION_KEY, c.user());
		session.setAttribute(STAMP_KEY, c.stamp());
		session.setAttribute(SEEN_KEY, clock.millis());
	}

	/** 세션 유지 시간 동안 사람이 쓰지 않았는지. 스스로 다시 부르는 요청이 서버의 세션 시간을 늘려서 직접 셈 */
	private boolean idle(HttpSession session) {
		int limit = session.getMaxInactiveInterval();
		return limit > 0 && session.getAttribute(SEEN_KEY) instanceof Long seen && clock.millis() - seen > limit * 1000L;
	}

	/** 지금 값으로 새로 읽은 관리자, 로그인하지 않았거나 더 쓸 수 없는 계정이면 null */
	public PartnerUser current(HttpSession session) {
		if (session == null || !(session.getAttribute(PartnerUser.SESSION_KEY) instanceof PartnerUser p)) {
			return null;
		}
		PartnerLoginService.Current c = loginService.current(p.brandUserId());
		if (c == null || !c.stamp().equals(session.getAttribute(STAMP_KEY))
				|| deviceNo(session) != null && !device.alive(Desk.PARTNER, p.brandUserId(), deviceNo(session))) {
			end(session);
			return null;
		}
		return c.user();
	}

	/** 로그인 세션이 없거나 끝났으면 이 기기의 자동 로그인 쿠키로 다시 로그인 */
	public PartnerUser current(HttpServletRequest request, HttpServletResponse response) {
		HttpSession session = request.getSession(false);
		if (session != null && idle(session)) {
			end(session);
		}
		PartnerUser now = current(session);
		if (AutoRefresh.is(request)) {
			return now; // 자동 로그인으로 되살리지도 않음
		}
		if (now != null) {
			session.setAttribute(SEEN_KEY, clock.millis());
		}
		DeviceLogin.Device d = now != null ? null : device.find(request, Desk.PARTNER);
		if (d == null) {
			if (now == null) {
				device.forget(request, response, Desk.PARTNER); // 끊었거나 기한이 지난 기기의 쿠키 정리
			}
			return now;
		}
		PartnerLoginService.Current c = loginService.resume(d.userId(), request.getRemoteAddr(), request.getHeader("User-Agent"));
		if (c == null) {
			device.forget(request, response, Desk.PARTNER); // 정지·퇴사했거나 잠긴 계정
			return null;
		}
		device.used(request, response, Desk.PARTNER, d);
		start(request, c);
		setDevice(request.getSession(), d.sessionNo());
		return c.user();
	}

	/** 이 로그인이 쓰는 자동 로그인 기기 번호 (켜지 않았으면 null). 이 기기를 끊으면 지금 로그인도 끊김 */
	public Integer deviceNo(HttpSession session) {
		return session.getAttribute(DEVICE_KEY) instanceof Integer no ? no : null;
	}

	public void setDevice(HttpSession session, Integer sessionNo) {
		session.setAttribute(DEVICE_KEY, sessionNo);
	}

	public void end(HttpSession session) {
		session.removeAttribute(DEVICE_KEY);
		session.removeAttribute(SEEN_KEY);
		session.removeAttribute(PartnerUser.SESSION_KEY);
		session.removeAttribute(STAMP_KEY);
	}
}
