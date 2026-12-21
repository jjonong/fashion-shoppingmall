package com.fashionmall.common.web;

import jakarta.servlet.http.HttpServletRequest;

/** 가입·로그인·주문 경로(공통 코드 CHANNEL): 웹에서는 브라우저 정보로 PC_WEB / MOBILE_WEB만 (앱은 앱이 따로 보냄) */
public final class Channels {

	private Channels() {
	}

	public static String of(HttpServletRequest request) {
		String ua = request.getHeader("User-Agent");
		return ua != null && ua.contains("Mobi") ? "MOBILE_WEB" : "PC_WEB";
	}

}
