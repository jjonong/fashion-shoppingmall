package com.fashionmall;

import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;

import com.fashionmall.member.web.LoginMember;
import com.fashionmall.member.web.LoginSession;

/** 테스트 세션을 실제 로그인과 같은 상태로 (회원 + 로그인 세션 확인값) */
public final class TestSessions {

	private TestSessions() {
	}

	public static void login(LoginSession loginSession, MockHttpSession session, LoginMember member) {
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.setSession(session);
		loginSession.start(request, member);
	}
}
