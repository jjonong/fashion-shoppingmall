package com.fashionmall.member.web;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.SessionAttribute;

import com.fashionmall.common.web.ApiError;
import com.fashionmall.common.web.PageData;
import com.fashionmall.member.dto.CheckResult;
import com.fashionmall.member.dto.VerifiedIdentity;
import com.fashionmall.member.service.MemberInfoException;
import com.fashionmall.member.service.MemberInfoService;
import com.fashionmall.member.service.MemberJoinService;
import com.fashionmall.member.web.JoinApiController.Checked;
import com.fashionmall.member.web.JoinApiController.IdentityBody;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * 마이페이지 회원 정보 API (로그인 회원 본인만, 아니면 401). 고치는 요청은 고친 뒤의 회원 정보를 돌려준다(못 고치면 400 문장).
 * 이메일·휴대폰 변경은 가입 때와 같은 <b>연습용</b> 인증(인증번호를 화면에 보여 줌)을 거친 값만 받는다.
 */
@RestController
public class MyInfoApiController {

	static final String SESSION_EMAIL_CODE = "myEmailCode";
	static final String SESSION_SMS = "mySms";

	private final MemberInfoService service;
	private final MemberJoinService joinService;
	private final Clock clock;

	private final LoginSession loginSession;

	public MyInfoApiController(MemberInfoService service, MemberJoinService joinService, Clock clock, LoginSession loginSession) {
		this.loginSession = loginSession;
		this.service = service;
		this.joinService = joinService;
		this.clock = clock;
	}

	public record NicknameBody(String nickname) {
	}

	public record PasswordBody(String current, String password, String passwordConfirm) {
	}

	public record EmailBody(String email, String code) {
	}

	public record AccountBody(String bankCode, String accountNo, String holder) {
	}

	public record SocialBody(String account) {
	}

	/** 비밀번호를 바꾸면 끊은 다른 기기 자동 로그인 수와 회원 정보 */
	public record PasswordChanged(int revokedDevices, InfoPage info) {
	}

	/** 화면 데이터: 회원 정보 + 지금 쓸 수 있는 연습용 인증번호(없으면 null) */
	public record InfoPage(com.fashionmall.member.dto.MyInfoView.Info data, JoinApiController.EmailCodeInfo emailCode,
			JoinApiController.SmsInfo sms, java.util.List<String> photoCredits) {
	}

	// ---------------------------------------------------------------- 보기

	@GetMapping("/api/my/info")
	public ResponseEntity<?> info(@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login,
			HttpServletRequest request, HttpSession session) {
		if (login == null) {
			return needLogin();
		}
		return ResponseEntity.ok(view(login, request, session));
	}

	/** 본인인증(휴대폰 변경) 화면 정보: 통신사 목록·생년월일 범위·보낸 인증번호 */
	@GetMapping("/api/my/info/phone")
	public ResponseEntity<?> phoneForm(@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login,
			HttpSession session) {
		if (login == null) {
			return needLogin();
		}
		return ResponseEntity.ok(new JoinApiController.IdentityInfo(JoinApiController.CARRIERS, JoinApiController.BIRTH_MIN.toString(),
				LocalDate.now(clock).toString(), smsInfo(session)));
	}

	@GetMapping("/api/my/info/nickname/check")
	public ResponseEntity<?> checkNickname(@RequestParam(defaultValue = "") String value,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		if (login == null) {
			return needLogin();
		}
		if (value.strip().equals(login.getNickname())) {
			return ResponseEntity.ok(CheckResult.no("지금 쓰는 닉네임입니다."));
		}
		if (value.strip().equalsIgnoreCase(login.getNickname())) {
			return ResponseEntity.ok(CheckResult.ok("사용할 수 있는 닉네임입니다."));
		}
		return ResponseEntity.ok(joinService.checkNickname(value));
	}

	// ---------------------------------------------------------------- 회원 정보

	@PostMapping("/api/my/info/nickname")
	public ResponseEntity<?> nickname(@RequestBody NicknameBody body, @SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login,
			HttpServletRequest request, HttpSession session) {
		if (login == null) {
			return needLogin();
		}
		try {
			service.changeNickname(login.getMemberId(), body.nickname());
		} catch (MemberInfoException e) {
			return bad(e.getMessage());
		}
		// 머리말 닉네임도 바뀌게 세션의 로그인 회원을 새로
		LoginMember changed = new LoginMember(login.getMemberId(), body.nickname().strip(), login.getGradeCode());
		session.setAttribute(LoginMember.SESSION_KEY, changed);
		return ResponseEntity.ok(view(changed, request, session));
	}

	@PostMapping("/api/my/info/password")
	public ResponseEntity<?> password(@RequestBody PasswordBody body, @SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login,
			HttpServletRequest request, HttpSession session) {
		if (login == null) {
			return needLogin();
		}
		int revoked;
		try {
			revoked = service.changePassword(login.getMemberId(), body.current(), body.password(), body.passwordConfirm(),
					LoginCookies.read(request, LoginCookies.AUTO_LOGIN));
		} catch (MemberInfoException e) {
			return bad(e.getMessage());
		}
		loginSession.passwordChanged(request, login);
		return ResponseEntity.ok(new PasswordChanged(revoked, view(login, request, session)));
	}

	/** 새 이메일로 연습용 인증번호 받기 (메일 서버가 없어 화면에 보여 줌) */
	@PostMapping("/api/my/info/email/send")
	public ResponseEntity<?> sendEmailCode(@RequestBody EmailBody body,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login, HttpSession session) {
		if (login == null) {
			return needLogin();
		}
		String email;
		try {
			email = service.checkNewEmail(login.getMemberId(), body.email());
		} catch (MemberInfoException e) {
			return bad(e.getMessage());
		}
		String code = String.format("%06d", JoinApiController.RANDOM.nextInt(1_000_000));
		session.setAttribute(SESSION_EMAIL_CODE, new JoinEmailCode(email, code, now().plusMinutes(JoinEmailCode.VALID_MINUTES), 0));
		return ResponseEntity.ok(emailCodeInfo(session));
	}

	/** 인증번호가 맞으면 이메일을 바꿈 */
	@PostMapping("/api/my/info/email")
	public ResponseEntity<?> email(@RequestBody EmailBody body, @SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login,
			HttpServletRequest request, HttpSession session) {
		if (login == null) {
			return needLogin();
		}
		JoinEmailCode sent = (JoinEmailCode) session.getAttribute(SESSION_EMAIL_CODE);
		String email = JoinApiController.s(body.email());
		LocalDateTime now = now();
		if (sent == null) {
			return bad("[인증번호 받기]를 눌러 이메일 인증을 해 주세요.");
		}
		if (!sent.email().equalsIgnoreCase(email)) {
			return bad("인증번호를 받은 뒤 이메일이 바뀌었습니다. 인증번호를 다시 받아 주세요.");
		}
		if (now.isAfter(sent.expiresAt())) {
			session.removeAttribute(SESSION_EMAIL_CODE);
			return bad("인증 시간이 지났습니다. 인증번호를 다시 받아 주세요.");
		}
		String input = JoinApiController.s(body.code());
		if (!input.matches("^[0-9]{6}$") || !MessageDigest.isEqual(input.getBytes(StandardCharsets.US_ASCII),
				sent.code().getBytes(StandardCharsets.US_ASCII))) {
			JoinEmailCode failed = sent.failed();
			if (failed.failCount() >= JoinEmailCode.MAX_FAIL) {
				session.removeAttribute(SESSION_EMAIL_CODE);
				return bad("인증번호를 " + JoinEmailCode.MAX_FAIL + "번 틀렸습니다. 인증번호를 다시 받아 주세요.");
			}
			session.setAttribute(SESSION_EMAIL_CODE, failed);
			return bad("인증번호가 맞지 않습니다. (" + failed.failCount() + "/" + JoinEmailCode.MAX_FAIL + ")");
		}
		try {
			service.changeEmail(login.getMemberId(), sent.email());
		} catch (MemberInfoException e) {
			return bad(e.getMessage());
		}
		session.removeAttribute(SESSION_EMAIL_CODE);
		return ResponseEntity.ok(view(login, request, session));
	}

	/** 휴대폰 변경: 연습용 본인인증 인증번호 받기 */
	@PostMapping("/api/my/info/phone/send")
	public ResponseEntity<?> sendSms(@RequestBody IdentityBody body,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login, HttpSession session) {
		if (login == null) {
			return needLogin();
		}
		Checked c = JoinApiController.check(body, clock);
		if (c.error() != null) {
			return bad(c.error());
		}
		String code = String.format("%06d", JoinApiController.RANDOM.nextInt(1_000_000));
		session.setAttribute(SESSION_SMS, new JoinSmsCode(c.target(), code, now().plusMinutes(JoinSmsCode.VALID_MINUTES), 0));
		return ResponseEntity.ok(smsInfo(session));
	}

	/** 휴대폰 변경: 인증번호가 맞고 가입한 본인이면 번호를 바꿈 */
	@PostMapping("/api/my/info/phone")
	public ResponseEntity<?> phone(@RequestBody IdentityBody body, @SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login,
			HttpServletRequest request, HttpSession session) {
		if (login == null) {
			return needLogin();
		}
		Checked c = JoinApiController.check(body, clock);
		if (c.error() != null) {
			return bad(c.error());
		}
		LocalDateTime now = now();
		String smsError = JoinApiController.checkSmsCode(session, SESSION_SMS, c.target(), JoinApiController.s(body.smsCode()), now);
		if (smsError != null) {
			return bad(smsError);
		}
		VerifiedIdentity identity = new VerifiedIdentity(c.name(), c.digits(), c.birth(), JoinApiController.s(body.gender()),
				JoinApiController.demoCi(c.name(), c.birth(), c.digits()), now);
		try {
			service.changePhone(login.getMemberId(), identity);
		} catch (MemberInfoException e) {
			return bad(e.getMessage());
		}
		session.removeAttribute(SESSION_SMS);
		return ResponseEntity.ok(view(login, request, session));
	}

	// ---------------------------------------------------------------- 배송지 · 환불 계좌 · 체형 · 알림

	@PostMapping("/api/my/info/addresses")
	public ResponseEntity<?> addAddress(@RequestBody MemberInfoService.AddressInput body,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login, HttpServletRequest request, HttpSession session) {
		return run(login, request, session, () -> service.saveAddress(login.getMemberId(), null, body));
	}

	@PostMapping("/api/my/info/addresses/{addressNo}")
	public ResponseEntity<?> editAddress(@PathVariable int addressNo, @RequestBody MemberInfoService.AddressInput body,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login, HttpServletRequest request, HttpSession session) {
		return run(login, request, session, () -> service.saveAddress(login.getMemberId(), addressNo, body));
	}

	@PostMapping("/api/my/info/addresses/{addressNo}/delete")
	public ResponseEntity<?> deleteAddress(@PathVariable int addressNo,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login, HttpServletRequest request, HttpSession session) {
		return run(login, request, session, () -> service.deleteAddress(login.getMemberId(), addressNo));
	}

	@PostMapping("/api/my/info/refund-account")
	public ResponseEntity<?> refundAccount(@RequestBody AccountBody body,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login, HttpServletRequest request, HttpSession session) {
		return run(login, request, session, () -> service.saveRefundAccount(login.getMemberId(), body.bankCode(), body.accountNo(), body.holder()));
	}

	@PostMapping("/api/my/info/refund-account/delete")
	public ResponseEntity<?> deleteRefundAccount(@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login,
			HttpServletRequest request, HttpSession session) {
		return run(login, request, session, () -> service.deleteRefundAccount(login.getMemberId()));
	}

	@PostMapping("/api/my/info/body")
	public ResponseEntity<?> body(@RequestBody MemberInfoService.BodyInput body,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login, HttpServletRequest request, HttpSession session) {
		return run(login, request, session, () -> service.saveBody(login.getMemberId(), body));
	}

	@PostMapping("/api/my/info/notification")
	public ResponseEntity<?> notification(@RequestBody MemberInfoService.NotificationInput body,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login, HttpServletRequest request, HttpSession session) {
		return run(login, request, session, () -> service.saveNotification(login.getMemberId(), body, request.getRemoteAddr()));
	}

	// ---------------------------------------------------------------- 로그인 기기 · 소셜 연동

	@PostMapping("/api/my/info/devices/{sessionNo}/revoke")
	public ResponseEntity<?> revokeDevice(@PathVariable int sessionNo,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login, HttpServletRequest request,
			HttpServletResponse response, HttpSession session) {
		return run(login, request, session, () -> {
			service.revokeDevice(login.getMemberId(), sessionNo, null);
		});
	}

	@PostMapping("/api/my/info/devices/revoke-others")
	public ResponseEntity<?> revokeOthers(@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login,
			HttpServletRequest request, HttpSession session) {
		return run(login, request, session,
				() -> service.revokeDevice(login.getMemberId(), null, LoginCookies.read(request, LoginCookies.AUTO_LOGIN)));
	}

	/** 소셜 연동 (연습용 로그인 창에 적은 계정) */
	@PostMapping("/api/my/info/social/{provider}")
	public ResponseEntity<?> link(@PathVariable String provider, @RequestBody SocialBody body,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login, HttpServletRequest request, HttpSession session) {
		return run(login, request, session, () -> service.linkSocial(login.getMemberId(), provider, body.account()));
	}

	@PostMapping("/api/my/info/social/{provider}/unlink")
	public ResponseEntity<?> unlink(@PathVariable String provider,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login, HttpServletRequest request, HttpSession session) {
		return run(login, request, session, () -> service.unlinkSocial(login.getMemberId(), provider));
	}

	// ---------------------------------------------------------------- 탈퇴

	@PostMapping("/api/my/info/withdraw")
	public ResponseEntity<?> withdraw(@RequestBody MemberInfoService.WithdrawInput body,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login, HttpServletRequest request,
			HttpServletResponse response, HttpSession session) {
		if (login == null) {
			return needLogin();
		}
		try {
			service.withdraw(login.getMemberId(), body);
		} catch (MemberInfoException e) {
			return bad(e.getMessage());
		}
		LoginCookies.clear(request, response, LoginCookies.AUTO_LOGIN); // 세션 행은 탈퇴 때 지움
		session.invalidate();
		return ResponseEntity.ok(Map.of("withdrawn", true));
	}

	// ----------------------------------------------------------------

	private ResponseEntity<?> run(LoginMember login, HttpServletRequest request, HttpSession session, Runnable action) {
		if (login == null) {
			return needLogin();
		}
		try {
			action.run();
		} catch (MemberInfoException e) {
			return bad(e.getMessage());
		}
		return ResponseEntity.ok(view(login, request, session));
	}

	private InfoPage view(LoginMember login, HttpServletRequest request, HttpSession session) {
		var page = PageData.of(service.info(login.getMemberId(), LoginCookies.read(request, LoginCookies.AUTO_LOGIN)));
		return new InfoPage(page.data(), emailCodeInfo(session), smsInfo(session), page.photoCredits());
	}

	private JoinApiController.EmailCodeInfo emailCodeInfo(HttpSession session) {
		JoinEmailCode sent = (JoinEmailCode) session.getAttribute(SESSION_EMAIL_CODE);
		LocalDateTime now = LocalDateTime.now(clock);
		if (sent == null || !now.isBefore(sent.expiresAt())) {
			return null;
		}
		return new JoinApiController.EmailCodeInfo(sent.email(), sent.code(), Duration.between(now, sent.expiresAt()).toSeconds());
	}

	private JoinApiController.SmsInfo smsInfo(HttpSession session) {
		JoinSmsCode sms = (JoinSmsCode) session.getAttribute(SESSION_SMS);
		LocalDateTime now = LocalDateTime.now(clock);
		if (sms == null || !now.isBefore(sms.expiresAt())) {
			return null;
		}
		return new JoinApiController.SmsInfo(sms.code(), Duration.between(now, sms.expiresAt()).toSeconds());
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock).withNano(0);
	}

	private static ResponseEntity<ApiError> bad(String message) {
		return ResponseEntity.badRequest().body(ApiError.of(message));
	}

	private static ResponseEntity<ApiError> needLogin() {
		return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiError.of("로그인이 필요합니다."));
	}
}
