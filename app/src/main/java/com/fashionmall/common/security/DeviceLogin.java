package com.fashionmall.common.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.util.Arrays;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import com.fashionmall.common.crypto.PersonalDataCrypto;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 운영자 페이지·브랜드 관리자 센터의 아이디 저장과 자동 로그인 쿠키 (고객은 {@code member.web.LoginCookies}).
 * <ul>
 * <li>자동 로그인 쿠키 = {@code 아이디.만료 시각.서명}. 비밀번호와 2차 인증을 모두 통과했을 때만 발급</li>
 * <li>서명에 로그인 확인값(비밀번호 해시·OTP에서 계산)이 들어가 비밀번호 변경·초기화, OTP 초기화면 바로 못 쓰고,
 * 정지·퇴사는 로그인할 때 계정 상태로 막음</li>
 * <li>DB에 남기지 않아서 기기 목록은 없고, 모든 기기를 끊으려면 비밀번호를 바꿈. 쓴다고 기한이 늘어나지 않음</li>
 * <li>쿠키는 그 페이지의 API에만 보내고(path) 화면 스크립트가 읽지 못함(HttpOnly), SameSite=Lax, https면 Secure</li>
 * </ul>
 */
@Component
public class DeviceLogin {

	public enum Desk {
		ADMIN("/api/admin"), PARTNER("/api/partner");

		private final String path;

		Desk(String path) {
			this.path = path;
		}

		public String autoCookie() {
			return name() + "_AUTO";
		}

		public String idCookie() {
			return name() + "_ID";
		}
	}

	private static final Pattern ID = Pattern.compile("[a-z0-9_-]{2,30}");
	private static final Pattern TOKEN = Pattern.compile("([a-z0-9_-]{2,30})\\.([0-9]{1,12})\\.([0-9a-f]{64})");
	private static final Duration ID_AGE = Duration.ofDays(365);

	private final PersonalDataCrypto crypto;
	private final Clock clock;
	private final Map<Desk, Integer> days;

	/** @param adminDays 자동 로그인 유지 일수, 0이면 자동 로그인을 쓰지 않음 (이미 발급한 쿠키도 막힘) */
	public DeviceLogin(PersonalDataCrypto crypto, Clock clock, @Value("${fashionmall.admin.auto-login-days:14}") int adminDays,
			@Value("${fashionmall.partner.auto-login-days:30}") int partnerDays) {
		this.crypto = crypto;
		this.clock = clock;
		this.days = Map.of(Desk.ADMIN, adminDays, Desk.PARTNER, partnerDays);
	}

	public int days(Desk desk) {
		return days.get(desk);
	}

	/** 자동 로그인 쿠키에 적힌 아이디 (기한 안일 때만). 아직 믿을 수 없는 값이라 {@link #valid}로 확인한 뒤 씀 */
	public String claimedId(HttpServletRequest request, Desk desk) {
		Matcher m = token(request, desk);
		return m == null ? null : m.group(1);
	}

	/** @param stamp 이 계정의 지금 로그인 확인값 */
	public boolean valid(HttpServletRequest request, Desk desk, String id, String stamp) {
		Matcher m = token(request, desk);
		return m != null && m.group(1).equals(id) && MessageDigest.isEqual(m.group(3).getBytes(StandardCharsets.US_ASCII),
				sign(desk, id, m.group(2), stamp).getBytes(StandardCharsets.US_ASCII));
	}

	public void remember(HttpServletRequest request, HttpServletResponse response, Desk desk, String id, String stamp) {
		int keep = days(desk);
		if (keep <= 0) {
			return;
		}
		String until = String.valueOf(clock.instant().plus(Duration.ofDays(keep)).getEpochSecond());
		set(request, response, desk, desk.autoCookie(), id + "." + until + "." + sign(desk, id, until, stamp), Duration.ofDays(keep));
	}

	public void forget(HttpServletRequest request, HttpServletResponse response, Desk desk) {
		if (read(request, desk.autoCookie()) != null) {
			set(request, response, desk, desk.autoCookie(), "", Duration.ZERO);
		}
	}

	public String savedId(HttpServletRequest request, Desk desk) {
		String v = read(request, desk.idCookie());
		return v != null && ID.matcher(v).matches() ? v : null;
	}

	/** 로그인이 끝났을 때: 고른 대로 아이디를 저장하거나 지움 */
	public void saveId(HttpServletRequest request, HttpServletResponse response, Desk desk, String id, boolean save) {
		if (save) {
			set(request, response, desk, desk.idCookie(), id, ID_AGE);
		} else if (read(request, desk.idCookie()) != null) {
			set(request, response, desk, desk.idCookie(), "", Duration.ZERO);
		}
	}

	private Matcher token(HttpServletRequest request, Desk desk) {
		String v = days(desk) <= 0 ? null : read(request, desk.autoCookie());
		Matcher m = v == null ? null : TOKEN.matcher(v);
		return m != null && m.matches() && Long.parseLong(m.group(2)) > clock.instant().getEpochSecond() ? m : null;
	}

	private String sign(Desk desk, String id, String until, String stamp) {
		return crypto.hmac("auto-login:" + desk + ":" + id + ":" + until + ":" + stamp);
	}

	private static String read(HttpServletRequest request, String name) {
		Cookie[] cookies = request.getCookies();
		return cookies == null ? null
				: Arrays.stream(cookies).filter(c -> name.equals(c.getName())).map(Cookie::getValue).findFirst().orElse(null);
	}

	private static void set(HttpServletRequest request, HttpServletResponse response, Desk desk, String name, String value, Duration age) {
		response.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(name, value).path(desk.path).httpOnly(true).sameSite("Lax")
				.secure(request.isSecure()).maxAge(age).build().toString());
	}
}
