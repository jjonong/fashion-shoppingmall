package com.fashionmall.common.security;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import com.fashionmall.member.service.MemberLoginService;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 운영자 페이지·브랜드 관리자 센터의 아이디 저장과 자동 로그인 기기 (고객은 {@code member.web.LoginCookies}).
 * <ul>
 * <li>자동 로그인 기기 1대 = 세션 표({@code admin_session}·{@code brand_user_session}) 1행. 쿠키에는 무작위 토큰 원문만,
 * DB에는 SHA-256만. 비밀번호와 2차 인증을 모두 통과했을 때만 만듦</li>
 * <li>자동 로그인할 때마다 토큰을 새로 바꾸고, 기한은 처음 로그인한 때부터 세어 써도 늘어나지 않음</li>
 * <li>한 기기만 끊거나 모두 끊을 수 있고, 비밀번호 변경·초기화, 정지·퇴사 때는 부르는 쪽이 모두 끊음</li>
 * <li>쿠키는 그 페이지의 API에만 보내고(path) 화면 스크립트가 읽지 못함(HttpOnly), SameSite=Lax, https면 Secure</li>
 * </ul>
 */
@Component
public class DeviceLogin {

	/** 표·컬럼 이름은 여기 적힌 값만 SQL에 들어감 */
	public enum Desk {
		ADMIN("/api/admin", "admin_session", "admin_id", "A:"), PARTNER("/api/partner", "brand_user_session", "brand_user_id", "B:");

		private final String path;
		private final String table;
		private final String idColumn;
		private final String prefix;

		Desk(String path, String table, String idColumn, String prefix) {
			this.path = path;
			this.table = table;
			this.idColumn = idColumn;
			this.prefix = prefix;
		}

		public String getTable() {
			return table;
		}

		public String getIdColumn() {
			return idColumn;
		}

		public String actor(String userId) {
			return prefix + userId;
		}

		public String autoCookie() {
			return name() + "_AUTO";
		}

		public String idCookie() {
			return name() + "_ID";
		}
	}

	/** 자동 로그인 기기 1대 */
	public record Device(String userId, int sessionNo, String deviceName, String ipAddress, LocalDateTime lastUsedAt, LocalDateTime expiresAt,
			LocalDateTime createdAt) {
	}

	/** 기기 목록 한 줄. current = 지금 이 브라우저 */
	public record Row(int sessionNo, String deviceName, String ipAddress, LocalDateTime lastUsedAt, LocalDateTime expiresAt, LocalDateTime createdAt,
			boolean current) {
	}

	private record Rotated(Desk desk, String userId, int sessionNo, LocalDateTime at) {
	}

	private static final Pattern ID = Pattern.compile("[a-z0-9_-]{2,30}");
	private static final Pattern TOKEN = Pattern.compile("[A-Za-z0-9_-]{40,60}");
	private static final Duration ID_AGE = Duration.ofDays(365);
	/** 동시에 온 요청(탭 여러 개): 먼저 온 요청이 토큰을 바꾼 뒤 이 시간 안이면 바꾸기 전 토큰도 받음 */
	private static final int GRACE_SECONDS = 60;

	private final DeviceLoginMapper mapper;
	private final Clock clock;
	private final Map<Desk, Integer> days;
	/** 방금 바꾼 토큰 검색값 → 그 기기 (서버 메모리에만, 1분) */
	private final Map<String, Rotated> rotated = new ConcurrentHashMap<>();

	/** @param adminDays 자동 로그인 유지 일수, 0이면 자동 로그인을 쓰지 않음 (이미 켠 기기도 막힘) */
	public DeviceLogin(DeviceLoginMapper mapper, Clock clock, @Value("${fashionmall.admin.auto-login-days:14}") int adminDays,
			@Value("${fashionmall.partner.auto-login-days:30}") int partnerDays) {
		this.mapper = mapper;
		this.clock = clock;
		this.days = Map.of(Desk.ADMIN, adminDays, Desk.PARTNER, partnerDays);
	}

	public int days(Desk desk) {
		return days.get(desk);
	}

	/** 이 브라우저의 쿠키에 맞는, 끊기지 않고 기한이 남은 기기. 없으면 null (계정 상태는 부르는 쪽이 확인) */
	public Device find(HttpServletRequest request, Desk desk) {
		String token = token(request, desk);
		if (token == null) {
			return null;
		}
		String hash = MemberLoginService.sha256(token);
		LocalDateTime now = now();
		Device d = mapper.findByToken(desk, hash, now);
		if (d != null) {
			return d;
		}
		rotated.values().removeIf(r -> r.at().isBefore(now.minusSeconds(GRACE_SECONDS)));
		Rotated r = rotated.get(hash);
		return r == null || r.desk() != desk ? null : mapper.findAlive(desk, r.userId(), r.sessionNo(), now);
	}

	/** 자동 로그인한 뒤: 토큰을 새로 바꾸고 마지막 사용일시·IP를 남김. 방금 다른 요청이 바꿨으면 그대로 둠 */
	public void used(HttpServletRequest request, HttpServletResponse response, Desk desk, Device d) {
		String old = MemberLoginService.sha256(token(request, desk));
		String next = MemberLoginService.newToken();
		LocalDateTime now = now();
		rotated.put(old, new Rotated(desk, d.userId(), d.sessionNo(), now)); // 바꾼 순간 다른 요청이 와도 찾을 수 있게 먼저
		if (mapper.rotate(desk, d.userId(), d.sessionNo(), old, MemberLoginService.sha256(next), name(request), ip(request), now,
				desk.actor(d.userId())) == 1) {
			set(request, response, desk, desk.autoCookie(), next, Duration.between(now, d.expiresAt()));
		}
	}

	/** 로그인이 끝났을 때 자동 로그인을 켬: 이 브라우저의 예전 기기는 끊고 새 기기로. @return 세션 번호 (쓰지 않으면 null) */
	public Integer remember(HttpServletRequest request, HttpServletResponse response, Desk desk, String userId) {
		forget(request, response, desk);
		if (days(desk) <= 0) {
			return null;
		}
		String token = MemberLoginService.newToken();
		String hash = MemberLoginService.sha256(token);
		LocalDateTime now = now();
		for (int i = 0;; i++) {
			try {
				mapper.insert(desk, userId, hash, name(request), ip(request), now, now.plusDays(days(desk)), desk.actor(userId));
				break;
			} catch (DuplicateKeyException e) { // 같은 계정이 동시에 로그인해 번호가 겹침
				if (i == 2) {
					throw e;
				}
			}
		}
		set(request, response, desk, desk.autoCookie(), token, Duration.ofDays(days(desk)));
		return mapper.findByToken(desk, hash, now).sessionNo();
	}

	/** 이 브라우저의 자동 로그인을 끔: 기기를 끊고 쿠키를 지움 */
	public void forget(HttpServletRequest request, HttpServletResponse response, Desk desk) {
		if (read(request, desk.autoCookie()) == null) {
			return;
		}
		Device d = find(request, desk);
		if (d != null) {
			mapper.revoke(desk, d.userId(), d.sessionNo(), now(), desk.actor(d.userId()));
		}
		set(request, response, desk, desk.autoCookie(), "", Duration.ZERO);
	}

	/** 자동 로그인으로 들어온 세션이 아직 끊기지 않았는지 (기한이 지난 것은 지금 로그인까지 끊지 않음) */
	public boolean alive(Desk desk, String userId, int sessionNo) {
		return mapper.isAlive(desk, userId, sessionNo);
	}

	public List<Row> list(Desk desk, String userId, Integer currentNo) {
		return mapper.findDevices(desk, userId, now()).stream().map(d -> new Row(d.sessionNo(), d.deviceName(), d.ipAddress(), d.lastUsedAt(),
				d.expiresAt(), d.createdAt(), currentNo != null && currentNo == d.sessionNo())).toList();
	}

	/** 기기 하나를 끊음. @return 이미 끊겼거나 없는 기기면 false */
	public boolean revoke(Desk desk, String userId, int sessionNo, String actor) {
		return mapper.revoke(desk, userId, sessionNo, now(), actor) == 1;
	}

	/** 모든 기기를 끊음. @param keepNo 남길 기기 (없으면 null)  @return 끊은 수 */
	public int revokeAll(Desk desk, String userId, Integer keepNo, String actor) {
		return mapper.revokeAll(desk, userId, keepNo, now(), actor);
	}

	/** 접속 IP의 마지막 칸을 가림 (다른 사람의 기기를 볼 때) */
	public static List<Row> masked(List<Row> rows) {
		return rows.stream().map(r -> new Row(r.sessionNo(), r.deviceName(), r.ipAddress().replaceAll("[^.:]+$", "***"), r.lastUsedAt(), r.expiresAt(),
				r.createdAt(), r.current())).toList();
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

	private String token(HttpServletRequest request, Desk desk) {
		String v = days(desk) <= 0 ? null : read(request, desk.autoCookie());
		return v != null && TOKEN.matcher(v).matches() ? v : null;
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock).withNano(0);
	}

	private static String name(HttpServletRequest request) {
		return MemberLoginService.deviceName(request.getHeader("User-Agent"));
	}

	private static String ip(HttpServletRequest request) {
		String ip = request.getRemoteAddr();
		return ip == null || ip.isBlank() ? "0.0.0.0" : ip;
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
