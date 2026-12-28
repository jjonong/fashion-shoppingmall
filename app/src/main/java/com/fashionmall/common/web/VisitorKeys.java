package com.fashionmall.common.web;

import java.time.Duration;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;

import com.fashionmall.member.web.LoginCookies;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** 방문자 키: 브라우저 쿠키 VISITOR_KEY(UUID, 1년, HttpOnly). 검색 기록과 일별 방문이 같이 씀, 로그인해도 그대로 */
public final class VisitorKeys {

	public static final String COOKIE = "VISITOR_KEY";
	private static final Pattern UUID_PATTERN = Pattern.compile("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$");

	private VisitorKeys() {
	}

	/** 쿠키의 방문자 키 (없고 create면 새로 발급) */
	public static String of(HttpServletRequest request, HttpServletResponse response, boolean create) {
		String v = LoginCookies.read(request, COOKIE);
		if (v != null && UUID_PATTERN.matcher(v).matches()) {
			return v;
		}
		if (!create) {
			return null;
		}
		String key = UUID.randomUUID().toString();
		ResponseCookie c = ResponseCookie.from(COOKIE, key).path("/").httpOnly(true).sameSite("Lax").secure(request.isSecure())
				.maxAge(Duration.ofDays(365)).build();
		response.addHeader(HttpHeaders.SET_COOKIE, c.toString());
		return key;
	}

}
