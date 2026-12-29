package com.fashionmall.common.web;

import jakarta.servlet.http.HttpServletRequest;

/**
 * 대시보드가 사람 손 없이 스스로 다시 부르는 요청 (화면 useLive.jsx가 머리글을 붙임).
 * 쓰지 않는 시간을 잴 때 빼서, 화면을 켜 두기만 해도 로그인이 끝없이 이어지지 않게 한다.
 */
public final class AutoRefresh {

	public static final String HEADER = "X-Auto-Refresh";

	private AutoRefresh() {
	}

	public static boolean is(HttpServletRequest request) {
		return request.getHeader(HEADER) != null;
	}
}
