package com.fashionmall.brand.web;

import org.springframework.stereotype.Component;

import com.fashionmall.brand.service.PartnerLoginService;
import com.fashionmall.common.security.DeviceLogin;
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

	private final PartnerLoginService loginService;
	private final DeviceLogin device;

	public PartnerSession(PartnerLoginService loginService, DeviceLogin device) {
		this.device = device;
		this.loginService = loginService;
	}

	public void start(HttpServletRequest request, PartnerLoginService.Current c) {
		request.getSession();
		request.changeSessionId(); // 로그인하면 세션 아이디를 바꿈 (세션 고정 공격 방지)
		HttpSession session = request.getSession();
		session.setAttribute(PartnerUser.SESSION_KEY, c.user());
		session.setAttribute(STAMP_KEY, c.stamp());
	}

	/** 지금 값으로 새로 읽은 관리자, 로그인하지 않았거나 더 쓸 수 없는 계정이면 null */
	public PartnerUser current(HttpSession session) {
		if (session == null || !(session.getAttribute(PartnerUser.SESSION_KEY) instanceof PartnerUser p)) {
			return null;
		}
		PartnerLoginService.Current c = loginService.current(p.brandUserId());
		if (c == null || !c.stamp().equals(session.getAttribute(STAMP_KEY))) {
			end(session);
			return null;
		}
		return c.user();
	}

	/** 로그인 세션이 없거나 끝났으면 이 기기의 자동 로그인 쿠키로 다시 로그인 */
	public PartnerUser current(HttpServletRequest request, HttpServletResponse response) {
		PartnerUser now = current(request.getSession(false));
		String id = now != null ? null : device.claimedId(request, Desk.PARTNER);
		if (id == null) {
			return now;
		}
		PartnerLoginService.Current c = loginService.current(id);
		if (c != null && device.valid(request, Desk.PARTNER, id, c.stamp())) {
			c = loginService.resume(id, c.stamp(), request.getRemoteAddr(), request.getHeader("User-Agent"));
		} else {
			c = null;
		}
		if (c == null) {
			device.forget(request, response, Desk.PARTNER); // 비밀번호가 바뀌었거나 정지·잠긴 계정
			return null;
		}
		start(request, c);
		return c.user();
	}

	public void end(HttpSession session) {
		session.removeAttribute(PartnerUser.SESSION_KEY);
		session.removeAttribute(STAMP_KEY);
	}
}
