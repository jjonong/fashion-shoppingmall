package com.fashionmall.member.web;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.fashionmall.common.web.ApiError;
import com.fashionmall.member.dto.VerifiedIdentity;
import com.fashionmall.member.service.MemberInfoException;
import com.fashionmall.member.service.MemberRecoveryService;
import com.fashionmall.member.web.JoinApiController.Checked;
import com.fashionmall.member.web.JoinApiController.IdentityBody;

import jakarta.servlet.http.HttpSession;

/**
 * 아이디 찾기(연습용 휴대폰 본인인증) · 비밀번호 재설정(아이디 + 가입 이메일 → 재설정 링크).
 * 화면 frontend/src/pages/FindId.jsx · PasswordReset.jsx
 */
@RestController
public class RecoveryApiController {

	static final String SESSION_SMS = "findSms";

	private final MemberRecoveryService recoveryService;
	private final java.time.Clock clock;

	public RecoveryApiController(MemberRecoveryService recoveryService, java.time.Clock clock) {
		this.recoveryService = recoveryService;
		this.clock = clock;
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock);
	}

	// ---------------------------------------------------------------- 아이디 찾기

	@GetMapping("/api/find/identity")
	public JoinApiController.IdentityInfo identityForm(HttpSession session) {
		return new JoinApiController.IdentityInfo(JoinApiController.CARRIERS, JoinApiController.BIRTH_MIN.toString(),
				LocalDate.now(clock).toString(), smsInfo(session));
	}

	@PostMapping("/api/find/identity/send")
	public ResponseEntity<?> send(@RequestBody IdentityBody body, HttpSession session) {
		Checked c = JoinApiController.check(body, clock);
		if (c.error() != null) {
			return bad(c.error());
		}
		String code = String.format("%06d", JoinApiController.RANDOM.nextInt(1_000_000));
		session.setAttribute(SESSION_SMS, new JoinSmsCode(c.target(), code, now().plusMinutes(JoinSmsCode.VALID_MINUTES), 0));
		return ResponseEntity.ok(smsInfo(session));
	}

	/** 인증번호가 맞으면 본인인증 결과로 회원을 찾음 */
	@PostMapping("/api/find/id")
	public ResponseEntity<?> findId(@RequestBody IdentityBody body, HttpSession session) {
		Checked c = JoinApiController.check(body, clock);
		if (c.error() != null) {
			return bad(c.error());
		}
		LocalDateTime now = now();
		String smsError = JoinApiController.checkSmsCode(session, SESSION_SMS, c.target(), JoinApiController.s(body.smsCode()), now);
		if (smsError != null) {
			return bad(smsError);
		}
		session.removeAttribute(SESSION_SMS);
		VerifiedIdentity identity = new VerifiedIdentity(c.name(), c.digits(), c.birth(), JoinApiController.s(body.gender()),
				JoinApiController.demoCi(c.name(), c.birth(), c.digits()), now);
		try {
			return ResponseEntity.ok(recoveryService.findId(identity));
		} catch (MemberInfoException e) {
			return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiError.of(e.getMessage()));
		}
	}

	private JoinApiController.SmsInfo smsInfo(HttpSession session) {
		JoinSmsCode sms = (JoinSmsCode) session.getAttribute(SESSION_SMS);
		LocalDateTime now = now();
		if (sms == null || !now.isBefore(sms.expiresAt())) {
			return null;
		}
		return new JoinApiController.SmsInfo(sms.code(), Duration.between(now, sms.expiresAt()).toSeconds());
	}

	// ---------------------------------------------------------------- 비밀번호 재설정

	public record ResetRequestBody(String memberId, String email) {
	}

	/** @param demoLink 연습용: 메일 대신 화면에 보여 주는 재설정 링크 */
	public record ResetRequested(String email, LocalDateTime expiresAt, String demoLink) {
	}

	@PostMapping("/api/password/reset/request")
	public ResponseEntity<?> requestReset(@RequestBody ResetRequestBody body) {
		try {
			MemberRecoveryService.ResetLink link = recoveryService.requestReset(body.memberId(), body.email());
			return ResponseEntity.ok(new ResetRequested(maskEmail(link.email()), link.expiresAt(), "/password/reset?token=" + link.token()));
		} catch (MemberInfoException e) {
			return bad(e.getMessage());
		}
	}

	@GetMapping("/api/password/reset")
	public ResponseEntity<?> checkReset(@RequestParam(defaultValue = "") String token) {
		try {
			return ResponseEntity.ok(recoveryService.checkReset(token));
		} catch (MemberInfoException e) {
			return bad(e.getMessage());
		}
	}

	public record ResetBody(String token, String password, String passwordConfirm) {
	}

	public record ResetDone(String memberId, int revokedDevices) {
	}

	@PostMapping("/api/password/reset")
	public ResponseEntity<?> reset(@RequestBody ResetBody body) {
		try {
			String memberId = recoveryService.checkReset(body.token()).memberId();
			int revoked = recoveryService.reset(body.token(), JoinApiController.s(body.password()), JoinApiController.s(body.passwordConfirm()));
			return ResponseEntity.ok(new ResetDone(memberId, revoked));
		} catch (MemberInfoException e) {
			return bad(e.getMessage());
		}
	}

	/** ab****@gmail.com: 앞 2글자만 */
	static String maskEmail(String email) {
		int at = email.indexOf('@');
		if (at <= 0) {
			return email;
		}
		String local = email.substring(0, at);
		String keep = local.length() <= 2 ? local.substring(0, 1) : local.substring(0, 2);
		return keep + "*".repeat(Math.max(2, local.length() - keep.length())) + email.substring(at);
	}

	private static ResponseEntity<ApiError> bad(String message) {
		return ResponseEntity.badRequest().body(ApiError.of(message));
	}

}
