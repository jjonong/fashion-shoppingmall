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

import com.fashionmall.common.security.RateLimiter;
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
	private final RateLimiter rateLimiter;

	public RecoveryApiController(MemberRecoveryService recoveryService, java.time.Clock clock, RateLimiter rateLimiter) {
		this.recoveryService = recoveryService;
		this.clock = clock;
		this.rateLimiter = rateLimiter;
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

	/**
	 * 아이디·이메일이 맞든 틀리든 같은 문장 (회원인지 알 수 없게).
	 * @param demoLink 연습용: 메일 서버가 없어 맞았을 때만 화면에 보여 주는 재설정 링크(실서비스에서는 메일로만, 응답에 넣지 않음)
	 */
	public record ResetRequested(String message, int validMinutes, String demoLink) {
	}

	@PostMapping("/api/password/reset/request")
	public ResponseEntity<?> requestReset(@RequestBody ResetRequestBody body) {
		// 한 아이디에 메일을 퍼붓지 못하게 아이디별로도 제한 (IP 제한은 RateLimitFilter)
		String id = JoinApiController.s(body.memberId()).toLowerCase();
		long wait = id.isEmpty() ? 0 : rateLimiter.acquire("reset-member", id);
		if (wait > 0) {
			return ResponseEntity.status(429).header("Retry-After", String.valueOf(wait)).body(ApiError.of(RateLimiter.message(wait)));
		}
		MemberRecoveryService.ResetLink link = recoveryService.requestReset(body.memberId(), body.email());
		return ResponseEntity.ok(new ResetRequested("입력한 아이디와 가입 이메일이 맞으면 비밀번호 재설정 링크를 메일로 보냈습니다.",
				MemberRecoveryService.RESET_MINUTES, link == null ? null : "/password/reset?token=" + link.token()));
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


	private static ResponseEntity<ApiError> bad(String message) {
		return ResponseEntity.badRequest().body(ApiError.of(message));
	}

}
