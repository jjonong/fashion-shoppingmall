package com.fashionmall.admin.web;

import java.io.Serializable;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.fashionmall.admin.service.AdminException;
import com.fashionmall.admin.service.AdminLoginService;
import com.fashionmall.common.security.Totp;
import com.fashionmall.common.practice.PracticeAccount;
import com.fashionmall.common.security.DeviceLogin;
import com.fashionmall.common.security.DeviceLogin.Desk;
import com.fashionmall.common.web.ApiError;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * 운영자 로그인: 아이디·비밀번호 → OTP 앱 번호(처음이면 QR로 등록) → 임시 비밀번호였으면 새 비밀번호.
 * 중간 단계는 세션 {@code adminPending}에 10분 동안만 두고, 끝나야 로그인 세션이 생긴다.
 * 등록 중인 OTP 비밀키는 세션 {@code adminEnroll}에 1시간 두어, 앱에 QR을 찍은 뒤 처음부터 다시 로그인해도
 * 같은 QR이 나온다(새로 만들면 앱에 등록한 번호가 맞지 않음).
 */
@RestController
public class AdminAuthApiController {

	static final String PENDING_KEY = "adminPending";
	private static final int PENDING_MINUTES = 10;
	static final String ENROLL_KEY = "adminEnroll";
	private static final int ENROLL_MINUTES = 60;
	private static final String KEEP_KEY = "adminKeep";
	private static final String RESTART = "아이디와 비밀번호부터 다시 입력해 주십시오.";

	/** @param secret 등록 중인 OTP 비밀키 (이미 등록했으면 null) */
	record Pending(String adminId, String secret, boolean temp, boolean otpOk, LocalDateTime expiresAt) implements Serializable {
	}

	/** 등록 중인 OTP 비밀키: 같은 브라우저에서 같은 운영자가 다시 로그인하면 이 키를 다시 씀 */
	record Enroll(String adminId, String secret, LocalDateTime expiresAt) implements Serializable {
	}

	/** 로그인 화면에서 고른 것: 모든 단계가 끝날 때 씀 */
	record Keep(boolean saveId, boolean autoLogin) implements Serializable {
	}

	public record LoginBody(String adminId, String password, Boolean saveId, Boolean autoLogin) {
	}

	public record CodeBody(String code) {
	}

	public record PasswordBody(String current, String password, String passwordConfirm) {
	}

	private final AdminLoginService loginService;
	private final AdminSession adminSession;
	private final DeviceLogin device;
	private final Clock clock;
	private final PracticeAccount practice;
	private final boolean demo;

	public AdminAuthApiController(AdminLoginService loginService, AdminSession adminSession, DeviceLogin device, Clock clock, PracticeAccount practice,
			@Value("${fashionmall.demo.enabled:false}") boolean demo) {
		this.demo = demo;
		this.practice = practice;
		this.device = device;
		this.loginService = loginService;
		this.adminSession = adminSession;
		this.clock = clock;
	}

	@AdminAllow(AdminAllow.OPEN)
	@GetMapping("/api/admin/me")
	public Map<String, Object> me(HttpServletRequest request, HttpServletResponse response) {
		AdminLoginService.Current c = adminSession.current(request, response);
		Map<String, Object> m = new HashMap<>();
		m.put("user", c == null ? null : c.user());
		m.put("passwordOld", c != null && c.passwordOld());
		m.put("demo", demo);
		m.put("idleMinutes", adminSession.idleMinutes());
		m.put("autoLogin", c != null && adminSession.deviceNo(request.getSession()) != null);
		m.put("savedId", device.savedId(request, Desk.ADMIN));
		m.put("autoLoginDays", device.days(Desk.ADMIN));
		return m;
	}

	@AdminAllow(AdminAllow.OPEN)
	@PostMapping("/api/admin/login")
	public ResponseEntity<?> login(@RequestBody LoginBody body, HttpServletRequest request, HttpServletResponse response, HttpSession session) {
		session.removeAttribute(PENDING_KEY);
		AdminLoginService.Checked r = loginService.checkPassword(body.adminId(), body.password(), request.getRemoteAddr(),
				request.getHeader("User-Agent"));
		if (r.result() != AdminLoginService.Result.OK) {
			return fail(r.result(), "아이디 또는 비밀번호가 일치하지 않습니다.");
		}
		String id = AdminLoginService.normalize(body.adminId());
		session.setAttribute(KEEP_KEY, new Keep(Boolean.TRUE.equals(body.saveId()), Boolean.TRUE.equals(body.autoLogin())));
		if (loginService.skipsOtp(id)) {
			return complete(new Pending(id, null, false, true, LocalDateTime.now(clock)), null, request, response, session);
		}
		String secret = r.enroll() ? enrollSecret(session, id) : null;
		session.setAttribute(PENDING_KEY, new Pending(id, secret, body.password().startsWith(AdminLoginService.TEMP_PREFIX), false,
				LocalDateTime.now(clock).plusMinutes(PENDING_MINUTES)));
		if (secret == null) {
			return ResponseEntity.ok(Map.of("step", "OTP"));
		}
		String issuer = URLEncoder.encode("H MALL 운영자", StandardCharsets.UTF_8).replace("+", "%20");
		return ResponseEntity.ok(Map.of("step", "ENROLL", "secret", secret, "uri",
				"otpauth://totp/" + issuer + ":" + id + "?secret=" + secret + "&issuer=" + issuer));
	}

	@AdminAllow(AdminAllow.OPEN)
	@PostMapping("/api/admin/login/verify")
	public ResponseEntity<?> verify(@RequestBody CodeBody body, HttpServletRequest request, HttpServletResponse response, HttpSession session) {
		Pending p = pending(session);
		if (p == null || p.otpOk()) {
			return restart(session);
		}
		AdminLoginService.Result r = loginService.checkOtp(p.adminId(), p.secret(), body.code(), request.getRemoteAddr(),
				request.getHeader("User-Agent"));
		if (r != AdminLoginService.Result.OK) {
			if (r != AdminLoginService.Result.WRONG) {
				session.removeAttribute(PENDING_KEY);
			}
			return fail(r, "인증번호가 일치하지 않습니다. OTP 앱에 표시된 최신 인증번호를 입력해 주십시오.");
		}
		if (p.temp()) {
			session.setAttribute(PENDING_KEY, new Pending(p.adminId(), p.secret(), true, true, p.expiresAt()));
			return ResponseEntity.ok(Map.of("step", "PASSWORD"));
		}
		return complete(p, null, request, response, session);
	}

	/** 임시 비밀번호로 로그인한 사람이 새 비밀번호를 정함 */
	@AdminAllow(AdminAllow.OPEN)
	@PostMapping("/api/admin/login/password")
	public ResponseEntity<?> firstPassword(@RequestBody PasswordBody body, HttpServletRequest request, HttpServletResponse response, HttpSession session) {
		Pending p = pending(session);
		if (p == null || !p.otpOk()) {
			return restart(session);
		}
		if (body.password() == null || !body.password().equals(body.passwordConfirm())) {
			throw new AdminException("새 비밀번호와 확인 입력값이 일치하지 않습니다.");
		}
		return complete(p, body.password(), request, response, session);
	}

	/** 로그인 끝: 세션을 만들고 고른 대로 아이디 저장·자동 로그인 쿠키 */
	private void enter(AdminLoginService.Current c, String id, HttpServletRequest request, HttpServletResponse response) {
		Keep keep = request.getSession().getAttribute(KEEP_KEY) instanceof Keep k ? k : new Keep(false, false);
		request.getSession().removeAttribute(KEEP_KEY);
		adminSession.start(request, c);
		device.saveId(request, response, Desk.ADMIN, id, keep.saveId());
		if (keep.autoLogin()) {
			adminSession.setDevice(request.getSession(), device.remember(request, response, Desk.ADMIN, id));
		} else {
			device.forget(request, response, Desk.ADMIN);
			adminSession.setDevice(request.getSession(), null);
		}
	}

	private ResponseEntity<?> complete(Pending p, String newPassword, HttpServletRequest request, HttpServletResponse response, HttpSession session) {
		AdminLoginService.Current c = loginService.complete(p.adminId(), p.secret(), newPassword, request.getRemoteAddr(),
				request.getHeader("User-Agent"));
		if (c == null) {
			return restart(session);
		}
		session.removeAttribute(PENDING_KEY);
		session.removeAttribute(ENROLL_KEY);
		enter(c, p.adminId(), request, response);
		return ResponseEntity.ok(Map.of("step", "DONE", "user", c.user(), "passwordOld", c.passwordOld()));
	}

	@AdminAllow(AdminAllow.OPEN)
	@PostMapping("/api/admin/logout")
	public ResponseEntity<Void> logout(HttpServletRequest request, HttpServletResponse response, HttpSession session) {
		device.forget(request, response, Desk.ADMIN);
		adminSession.end(session);
		session.removeAttribute(PENDING_KEY);
		session.removeAttribute(ENROLL_KEY);
		return ResponseEntity.noContent().build();
	}

	@AdminAllow(AdminAllow.ANY)
	@PostMapping("/api/admin/password")
	public ResponseEntity<Void> password(@RequestAttribute(AdminInterceptor.USER_ATTR) AdminPrincipal me, @RequestBody PasswordBody body,
			HttpSession session) {
		AdminLoginService.Current c = loginService.changePassword(me, body.current(), body.password(), body.passwordConfirm(),
				adminSession.deviceNo(session));
		adminSession.restamp(session, c);
		return ResponseEntity.noContent().build();
	}

	/** 내 자동 로그인 기기. 실습용 공용 계정은 다른 사람의 기기가 보이지 않게 이 브라우저만 */
	@AdminAllow(AdminAllow.ANY)
	@GetMapping("/api/admin/devices")
	public List<DeviceLogin.Row> devices(@RequestAttribute(AdminInterceptor.USER_ATTR) AdminPrincipal me, HttpSession session) {
		return device.list(Desk.ADMIN, me.adminId(), adminSession.deviceNo(session)).stream().filter(d -> d.current() || !practice.is(me.adminId()))
				.toList();
	}

	@AdminAllow(AdminAllow.ANY)
	@PostMapping("/api/admin/devices/{sessionNo}/revoke")
	public ResponseEntity<?> revoke(@RequestAttribute(AdminInterceptor.USER_ATTR) AdminPrincipal me, @PathVariable int sessionNo) {
		noPractice(me);
		device.revoke(Desk.ADMIN, me.adminId(), sessionNo, me.actor());
		return ResponseEntity.noContent().build();
	}

	/** 지금 쓰는 기기를 뺀 나머지 */
	@AdminAllow(AdminAllow.ANY)
	@PostMapping("/api/admin/devices/revoke-others")
	public ResponseEntity<?> revokeOthers(@RequestAttribute(AdminInterceptor.USER_ATTR) AdminPrincipal me, HttpSession session) {
		noPractice(me);
		device.revokeAll(Desk.ADMIN, me.adminId(), adminSession.deviceNo(session), me.actor());
		return ResponseEntity.noContent().build();
	}

	private void noPractice(AdminPrincipal me) {
		if (practice.is(me.adminId())) {
			throw new AdminException(PracticeAccount.BLOCKED);
		}
	}

	private String enrollSecret(HttpSession session, String adminId) {
		LocalDateTime now = LocalDateTime.now(clock);
		if (session.getAttribute(ENROLL_KEY) instanceof Enroll e && e.adminId().equals(adminId) && e.expiresAt().isAfter(now)) {
			return e.secret();
		}
		String secret = Totp.newSecret();
		session.setAttribute(ENROLL_KEY, new Enroll(adminId, secret, now.plusMinutes(ENROLL_MINUTES)));
		return secret;
	}

	private Pending pending(HttpSession session) {
		return session.getAttribute(PENDING_KEY) instanceof Pending p && p.expiresAt().isAfter(LocalDateTime.now(clock)) ? p : null;
	}

	private static ResponseEntity<ApiError> restart(HttpSession session) {
		session.removeAttribute(PENDING_KEY);
		return ResponseEntity.badRequest().body(ApiError.of(RESTART));
	}

	private static ResponseEntity<ApiError> fail(AdminLoginService.Result r, String wrong) {
		return switch (r) {
		case LOCKED -> ResponseEntity.badRequest().body(ApiError.of(AdminLoginService.FAIL_LIMIT
				+ "회 인증 실패로 잠긴 계정입니다. 최고관리자에게 잠금 해제를 요청해 주십시오."));
		case SUSPENDED -> ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiError.of("이용 정지된 계정입니다. 최고관리자에게 문의해 주십시오."));
		default -> ResponseEntity.badRequest().body(ApiError.of(wrong));
		};
	}

	@ExceptionHandler(AdminException.class)
	public ResponseEntity<ApiError> badRequest(AdminException e) {
		return ResponseEntity.badRequest().body(ApiError.of(e.getMessage()));
	}
}
