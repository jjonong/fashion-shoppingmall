package com.fashionmall.member.web;

import java.time.Duration;
import java.util.Arrays;
import java.util.regex.Pattern;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;

import com.fashionmall.member.service.MemberLoginService;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 로그인 쿠키 두 개. 모두 HttpOnly(화면 스크립트가 읽지 못함) + SameSite=Lax, https면 Secure.
 * <ul>
 * <li>{@value #SAVED_ID}: 아이디 저장(1년). 화면은 GET /api/login/form으로 받음. 비밀번호와 상관없는 값</li>
 * <li>{@value #AUTO_LOGIN}: 자동 로그인 리프레시 토큰(30일, 쓸 때마다 새 토큰). DB에는 SHA-256만</li>
 * </ul>
 */
public final class LoginCookies {

	public static final String SAVED_ID = "SAVED_ID";
	public static final String AUTO_LOGIN = "AUTO_LOGIN";
	static final Duration SAVED_ID_AGE = Duration.ofDays(365);
	static final Pattern MEMBER_ID = Pattern.compile("^[a-z][a-z0-9]{3,19}$");

	private LoginCookies() {
	}

	public static String read(HttpServletRequest request, String name) {
		Cookie[] cookies = request.getCookies();
		return cookies == null ? null
				: Arrays.stream(cookies).filter(c -> name.equals(c.getName())).map(Cookie::getValue).findFirst().orElse(null);
	}

	/** 저장한 아이디 (아이디 규칙에 맞을 때만) */
	public static String savedId(HttpServletRequest request) {
		String v = read(request, SAVED_ID);
		return v != null && MEMBER_ID.matcher(v).matches() ? v : null;
	}

	public static void saveId(HttpServletRequest request, HttpServletResponse response, String memberId) {
		set(request, response, SAVED_ID, memberId, SAVED_ID_AGE);
	}

	public static void autoLogin(HttpServletRequest request, HttpServletResponse response, String token) {
		set(request, response, AUTO_LOGIN, token, Duration.ofDays(MemberLoginService.AUTO_LOGIN_DAYS));
	}

	public static void clear(HttpServletRequest request, HttpServletResponse response, String name) {
		set(request, response, name, "", Duration.ZERO);
	}

	private static void set(HttpServletRequest request, HttpServletResponse response, String name, String value, Duration age) {
		ResponseCookie c = ResponseCookie.from(name, value).path("/").httpOnly(true).sameSite("Lax").secure(request.isSecure())
				.maxAge(age).build();
		response.addHeader(HttpHeaders.SET_COOKIE, c.toString());
	}

}
