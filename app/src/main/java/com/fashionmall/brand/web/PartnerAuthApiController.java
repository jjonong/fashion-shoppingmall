package com.fashionmall.brand.web;

import java.io.Serializable;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.fashionmall.brand.service.PartnerException;
import com.fashionmall.brand.service.PartnerLoginService;
import com.fashionmall.common.security.TempPassword;
import com.fashionmall.common.security.DeviceLogin;
import com.fashionmall.common.security.DeviceLogin.Desk;
import com.fashionmall.common.web.ApiError;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * 브랜드 관리자 로그인: 아이디·비밀번호 → 휴대폰 인증번호(2차 인증) → 세션 {@code loginPartner}.
 * 인증번호는 문자 발송이 유료라 연습용으로 화면에 보여 준다(세션 {@code partnerCode}, 3분, 5번 틀리면 처음부터).
 * 고객 로그인 세션과 따로라 같은 브라우저에서 둘 다 로그인할 수 있고, 로그아웃은 브랜드 관리자 값만 지운다.
 */
@RestController
public class PartnerAuthApiController {

	static final String CODE_KEY = "partnerCode";
	static final String PASSWORD_KEY = "partnerNewPassword";
	private static final String KEEP_KEY = "partnerKeep";
	static final int PASSWORD_MINUTES = 10;
	static final int CODE_MINUTES = 3;
	static final int CODE_MAX_FAIL = 5;
	private static final SecureRandom RANDOM = new SecureRandom();
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

	/** 비밀번호를 통과하고 2차 인증을 기다리는 중 */
	record PendingCode(String brandUserId, String code, LocalDateTime expiresAt, int failCount, boolean temp) implements Serializable {
	}

	/** 임시 비밀번호로 2차 인증까지 끝나 새 비밀번호를 기다리는 중 */
	record PendingPassword(String brandUserId, String stamp, LocalDateTime expiresAt) implements Serializable {
	}

	public record PasswordBody(String current, String password, String passwordConfirm) {
	}

	/** 로그인 화면에서 고른 것: 모든 단계가 끝날 때 씀 */
	record Keep(boolean saveId, boolean autoLogin) implements Serializable {
	}

	public record LoginBody(String brandUserId, String password, Boolean saveId, Boolean autoLogin) {
	}

	public record CodeBody(String code) {
	}

	private final PartnerLoginService loginService;
	private final DeviceLogin device;
	private final Clock clock;
	private final PartnerSession partnerSession;
	private final boolean demo;

	public PartnerAuthApiController(PartnerLoginService loginService, DeviceLogin device, Clock clock, PartnerSession partnerSession,
			@Value("${fashionmall.demo.enabled:false}") boolean demo) {
		this.partnerSession = partnerSession;
		this.demo = demo;
		this.device = device;
		this.loginService = loginService;
		this.clock = clock;
	}

	@GetMapping("/api/partner/me")
	public Map<String, Object> me(HttpServletRequest request, HttpServletResponse response) {
		Map<String, Object> m = new HashMap<>();
		m.put("user", partnerSession.current(request, response));
		m.put("demo", demo); // 연습용 버튼을 보일지
		m.put("savedId", device.savedId(request, Desk.PARTNER));
		m.put("autoLoginDays", device.days(Desk.PARTNER));
		return m;
	}

	@PostMapping("/api/partner/login")
	public ResponseEntity<?> login(@RequestBody LoginBody body, HttpServletRequest request, HttpSession session) {
		session.removeAttribute(CODE_KEY);
		session.removeAttribute(PASSWORD_KEY);
		PartnerLoginService.LoginResult r = loginService.checkPassword(body.brandUserId(), body.password(), request.getRemoteAddr(),
				request.getHeader("User-Agent"));
		session.setAttribute(KEEP_KEY, new Keep(Boolean.TRUE.equals(body.saveId()), Boolean.TRUE.equals(body.autoLogin())));
		return switch (r.result()) {
		case NOT_FOUND, WRONG_PASSWORD -> fail(HttpStatus.BAD_REQUEST, "아이디 또는 비밀번호가 맞지 않습니다.");
		case LOCKED -> fail(HttpStatus.BAD_REQUEST, "비밀번호를 " + PartnerLoginService.FAIL_LIMIT + "번 틀려 잠겼습니다. "
				+ TIME.format(r.lockedUntil()) + " 이후 다시 시도해 주세요.");
		case SUSPENDED -> fail(HttpStatus.FORBIDDEN, "이용 정지된 계정입니다. 입점사 대표 관리자 또는 운영자에게 문의해 주세요.");
		case PASSWORD_OK -> ResponseEntity.ok(sendCode(session, body.brandUserId().strip().toLowerCase(), TempPassword.isTemp(body.password())));
		};
	}

	/** 인증번호 다시 받기 (비밀번호를 통과한 세션만) */
	@PostMapping("/api/partner/login/resend")
	public ResponseEntity<?> resend(HttpSession session) {
		if (!(session.getAttribute(CODE_KEY) instanceof PendingCode p)) {
			return fail(HttpStatus.BAD_REQUEST, "아이디·비밀번호부터 다시 입력해 주세요.");
		}
		return ResponseEntity.ok(sendCode(session, p.brandUserId(), p.temp()));
	}

	@PostMapping("/api/partner/login/verify")
	public ResponseEntity<?> verify(@RequestBody CodeBody body, HttpServletRequest request, HttpServletResponse response, HttpSession session) {
		if (!(session.getAttribute(CODE_KEY) instanceof PendingCode p)) {
			return fail(HttpStatus.BAD_REQUEST, "아이디·비밀번호부터 다시 입력해 주세요.");
		}
		if (p.expiresAt().isBefore(LocalDateTime.now(clock))) {
			return fail(HttpStatus.BAD_REQUEST, "인증번호 유효 시간이 지났습니다. 인증번호를 다시 받아 주세요.");
		}
		String code = body.code() == null ? "" : body.code().strip();
		if (!p.code().equals(code)) {
			int fails = p.failCount() + 1;
			if (fails >= CODE_MAX_FAIL) {
				session.removeAttribute(CODE_KEY);
				loginService.codeFailed(p.brandUserId(), request.getRemoteAddr(), request.getHeader("User-Agent"));
				return fail(HttpStatus.BAD_REQUEST, "인증번호를 " + CODE_MAX_FAIL + "번 틀렸습니다. 처음부터 다시 로그인해 주세요.");
			}
			session.setAttribute(CODE_KEY, new PendingCode(p.brandUserId(), p.code(), p.expiresAt(), fails, p.temp()));
			return fail(HttpStatus.BAD_REQUEST, "인증번호가 맞지 않습니다. (" + fails + "/" + CODE_MAX_FAIL + ")");
		}
		if (p.temp()) {
			session.removeAttribute(CODE_KEY);
			PartnerLoginService.Current now = loginService.current(p.brandUserId());
			if (now == null) {
				return fail(HttpStatus.FORBIDDEN, "로그인할 수 없는 계정입니다.");
			}
			session.setAttribute(PASSWORD_KEY, new PendingPassword(p.brandUserId(), now.stamp(), LocalDateTime.now(clock).plusMinutes(PASSWORD_MINUTES)));
			return ResponseEntity.ok(Map.of("passwordRequired", true));
		}
		PartnerLoginService.Current user = loginService.complete(p.brandUserId(), request.getRemoteAddr(), request.getHeader("User-Agent"));
		session.removeAttribute(CODE_KEY);
		if (user == null) {
			return fail(HttpStatus.FORBIDDEN, "로그인할 수 없는 계정입니다.");
		}
		enter(user, p.brandUserId(), request, response);
		return ResponseEntity.ok(Map.of("user", user.user()));
	}

	/** 임시 비밀번호 대신 쓸 새 비밀번호를 정하고 로그인 */
	@PostMapping("/api/partner/login/password")
	public ResponseEntity<?> newPassword(@RequestBody PasswordBody body, HttpServletRequest request, HttpServletResponse response, HttpSession session) {
		if (!(session.getAttribute(PASSWORD_KEY) instanceof PendingPassword p) || p.expiresAt().isBefore(LocalDateTime.now(clock))) {
			session.removeAttribute(PASSWORD_KEY);
			return fail(HttpStatus.BAD_REQUEST, "시간이 지났습니다. 처음부터 다시 로그인해 주세요.");
		}
		PartnerLoginService.Current user = loginService.completeWithPassword(p.brandUserId(), p.stamp(), body.password(), body.passwordConfirm(),
				request.getRemoteAddr(), request.getHeader("User-Agent"));
		session.removeAttribute(PASSWORD_KEY);
		if (user == null) {
			return fail(HttpStatus.BAD_REQUEST, "계정 정보가 바뀌었습니다. 처음부터 다시 로그인해 주세요.");
		}
		enter(user, p.brandUserId(), request, response);
		return ResponseEntity.ok(Map.of("user", user.user()));
	}

	/** 로그인 끝: 세션을 만들고 고른 대로 아이디 저장·자동 로그인 쿠키 */
	private void enter(PartnerLoginService.Current c, String id, HttpServletRequest request, HttpServletResponse response) {
		Keep keep = request.getSession().getAttribute(KEEP_KEY) instanceof Keep k ? k : new Keep(false, false);
		request.getSession().removeAttribute(KEEP_KEY);
		partnerSession.start(request, c);
		device.saveId(request, response, Desk.PARTNER, id, keep.saveId());
		if (keep.autoLogin()) {
			device.remember(request, response, Desk.PARTNER, id, c.stamp());
		} else {
			device.forget(request, response, Desk.PARTNER);
		}
	}

	/** 비밀번호 바꾸기: 다른 브라우저의 로그인은 끊기고 이 브라우저만 이어 감 */
	@PostMapping("/api/partner/password")
	public ResponseEntity<Void> password(@RequestAttribute(PartnerInterceptor.USER_ATTR) PartnerUser user, @RequestBody PasswordBody body,
			HttpServletRequest request, HttpServletResponse response) {
		boolean auto = device.valid(request, Desk.PARTNER, user.brandUserId(), loginService.current(user.brandUserId()).stamp());
		PartnerLoginService.Current c = loginService.changePassword(user, body.current(), body.password(), body.passwordConfirm());
		partnerSession.start(request, c);
		if (auto) { // 비밀번호가 바뀌면 예전 쿠키는 못 쓰므로 이 기기는 새로 발급
			device.remember(request, response, Desk.PARTNER, user.brandUserId(), c.stamp());
		}
		return ResponseEntity.noContent().build();
	}

	@ExceptionHandler(PartnerException.class)
	public ResponseEntity<ApiError> badRequest(PartnerException e) {
		return fail(HttpStatus.BAD_REQUEST, e.getMessage());
	}

	@PostMapping("/api/partner/logout")
	public ResponseEntity<Void> logout(HttpServletRequest request, HttpServletResponse response, HttpSession session) {
		device.forget(request, response, Desk.PARTNER);
		partnerSession.end(session);
		session.removeAttribute(CODE_KEY);
		session.removeAttribute(PASSWORD_KEY);
		return ResponseEntity.noContent().build();
	}

	/** 연습용 인증번호: 실서비스라면 등록된 휴대폰으로 문자를 보내고 응답에는 넣지 않음 */
	private Map<String, Object> sendCode(HttpSession session, String brandUserId, boolean temp) {
		String code = String.format("%06d", RANDOM.nextInt(1_000_000));
		session.setAttribute(CODE_KEY, new PendingCode(brandUserId, code, LocalDateTime.now(clock).plusMinutes(CODE_MINUTES), 0, temp));
		return Map.of("codeRequired", true, "demoCode", code, "validMinutes", CODE_MINUTES);
	}

	private static ResponseEntity<ApiError> fail(HttpStatus status, String message) {
		return ResponseEntity.status(status).body(ApiError.of(message));
	}
}
