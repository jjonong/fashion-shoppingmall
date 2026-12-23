package com.fashionmall.member.web;

import com.fashionmall.common.web.Channels;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.fashionmall.common.web.ApiError;
import com.fashionmall.member.domain.Style;
import com.fashionmall.member.domain.Terms;
import com.fashionmall.member.dto.CheckResult;
import com.fashionmall.member.dto.JoinRequest;
import com.fashionmall.member.dto.VerifiedEmail;
import com.fashionmall.member.dto.VerifiedIdentity;
import com.fashionmall.member.service.MemberJoinException;
import com.fashionmall.member.service.MemberJoinService;
import com.fashionmall.member.service.MemberRules;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * 회원가입 API (화면은 React: frontend/src/pages/JoinIdentity.jsx → JoinForm.jsx).
 * <p>
 * 1단계 본인인증은 <b>연습용</b>: 실제로는 본인확인기관(PASS 등) 결과를 받지만 계약이 필요해서, 이름·생년월일·성별·통신사·휴대폰을
 * 입력하고 휴대폰 인증번호(문자 대신 화면에 표시)를 맞히면 인증된 것으로 보고 CI는 그 값으로 만든 가짜 값(같은 사람이면 같은 값)을 쓴다.
 * 인증 결과는 세션에 두고 고객이 2~4단계에서 고칠 수 없게 한다. 2~4단계는 한 화면에서 입력해 한 번에 가입한다.
 * <p>
 * 이메일도 가입할 때 인증번호로 확인한다(<b>연습용</b>: 메일 발송 서버가 없어 인증번호를 화면에 보여 줌). 확인한 주소는 세션에 두고,
 * 가입 요청의 이메일이 그 주소와 같아야 가입된다.
 */
@RestController
public class JoinApiController {

	static final String SESSION_IDENTITY = "joinIdentity";
	static final String SESSION_EMAIL = "joinEmail";
	static final SecureRandom RANDOM = new SecureRandom();

	/** 연습용 인증번호 6자리 */
	public static String newSmsCode() {
		return String.format("%06d", RANDOM.nextInt(1_000_000));
	}

	static final LocalDate BIRTH_MIN = LocalDate.of(1900, 1, 1);

	/** 통신사 (본인확인기관은 통신사 가입 정보와 대조해 인증번호를 보냄). 인증 요청에만 쓰고 회원 정보로 저장하지 않는다. */
	static final List<Code> CARRIERS = List.of(new Code("SKT", "SKT"), new Code("KT", "KT"), new Code("LGU", "LG U+"),
			new Code("MVNO_SKT", "알뜰폰 (SKT)"), new Code("MVNO_KT", "알뜰폰 (KT)"), new Code("MVNO_LGU", "알뜰폰 (LG U+)"));

	/** 이메일 도메인 고르기 목록 */
	static final List<String> EMAIL_DOMAINS = List.of("naver.com", "gmail.com", "daum.net", "hanmail.net", "kakao.com",
			"nate.com");

	private final MemberJoinService joinService;
	private final Clock clock;

	public JoinApiController(MemberJoinService joinService, Clock clock) {
		this.joinService = joinService;
		this.clock = clock;
	}

	public record Code(String code, String label) {
	}

	/** 보낸 연습용 인증번호와 남은 시간(초) */
	public record SmsInfo(String demoCode, long leftSeconds) {
	}

	/** 본인인증 화면 정보: 통신사 목록·생년월일 범위·보낸 인증번호(없으면 null) */
	public record IdentityInfo(List<Code> carriers, String birthMin, String today, SmsInfo sms) {
	}

	/** 본인인증 화면 입력값 (휴대폰은 3·4·4칸) */
	public record IdentityBody(String name, String phone1, String phone2, String phone3, String birthDate,
			String gender, String carrier, String smsCode) {
	}

	/** 가입 화면(2~4단계) 정보. 이메일은 보낸 인증번호(없으면 null)와 인증을 마친 주소(없으면 null) */
	public record FormInfo(Identity identity, List<Terms> terms, List<Style> styles, int maxStyles,
			List<String> emailDomains, EmailCodeInfo emailCode, String verifiedEmail) {
	}

	/** 이메일 인증 입력값 */
	public record EmailBody(String email, String code) {
	}

	/** 이메일로 보낸 연습용 인증번호와 남은 시간(초) */
	public record EmailCodeInfo(String email, String demoCode, long leftSeconds) {
	}

	/** 인증을 마친 이메일 */
	public record EmailVerified(String email) {
	}

	/** 본인인증 결과 (휴대폰은 가려서) */
	public record Identity(String name, String phone, String birthDate, String gender) {
	}

	public record Joined(String memberId, String nickname) {
	}

	// ---------------------------------------------------------------- 1단계: 본인인증 (연습용)

	@GetMapping("/api/join/identity")
	public IdentityInfo identityInfo(HttpSession session) {
		return new IdentityInfo(CARRIERS, BIRTH_MIN.toString(), LocalDate.now(clock).toString(), smsInfo(session));
	}

	/** [인증번호 받기] (연습용: 문자 발송 서비스는 유료라 인증번호를 응답으로 돌려주고 화면에 보여 준다) */
	@PostMapping("/api/join/identity/send")
	public ResponseEntity<?> send(@RequestBody IdentityBody body, HttpSession session) {
		Checked c = check(body, clock);
		if (c.error() != null) {
			return bad(c.error());
		}
		String code = String.format("%06d", RANDOM.nextInt(1_000_000));
		LocalDateTime now = LocalDateTime.now(clock).withNano(0);
		session.setAttribute(JoinSmsCode.SESSION_KEY,
				new JoinSmsCode(c.target(), code, now.plusMinutes(JoinSmsCode.VALID_MINUTES), 0));
		return ResponseEntity.ok(smsInfo(session));
	}

	/** [본인인증 하고 다음]: 인증번호가 맞으면 본인인증 결과를 세션에 둠 */
	@PostMapping("/api/join/identity/verify")
	public ResponseEntity<?> verify(@RequestBody IdentityBody body, HttpSession session) {
		Checked c = check(body, clock);
		if (c.error() != null) {
			return bad(c.error());
		}
		LocalDateTime now = LocalDateTime.now(clock).withNano(0);
		String smsError = checkSmsCode(session, JoinSmsCode.SESSION_KEY, c.target(), s(body.smsCode()), now);
		if (smsError != null) {
			return bad(smsError);
		}
		VerifiedIdentity identity = new VerifiedIdentity(c.name(), c.digits(), c.birth(), s(body.gender()),
				demoCi(c.name(), c.birth(), c.digits()), now);
		try {
			joinService.verifyIdentity(identity);
		} catch (MemberJoinException e) {
			return bad(e.getMessage());
		}
		session.removeAttribute(JoinSmsCode.SESSION_KEY);
		clearEmail(session); // 다른 사람으로 다시 본인인증하면 이메일도 처음부터
		session.setAttribute(SESSION_IDENTITY, identity);
		return ResponseEntity.ok(identityOf(identity));
	}

	/** 입력값 검사 결과: 오류 문장이 있으면 실패 */
	record Checked(String error, String name, LocalDate birth, String digits, String target) {
		static Checked fail(String error) {
			return new Checked(error, null, null, null, null);
		}
	}

	/** 화면 순서(본인확인기관 화면과 같음): 이름 → 생년월일 → 성별 → 통신사 → 휴대폰 번호 */
	static Checked check(IdentityBody b, Clock clock) {
		String n = s(b.name());
		if (!n.matches("^[가-힣A-Za-z ]{2,20}$")) {
			return Checked.fail("이름을 2~20자 한글·영문으로 입력해 주세요.");
		}
		LocalDate birth;
		try {
			birth = LocalDate.parse(s(b.birthDate()));
		} catch (DateTimeParseException e) {
			return Checked.fail("생년월일을 골라 주세요.");
		}
		if (birth.isBefore(BIRTH_MIN) || birth.isAfter(LocalDate.now(clock))) {
			return Checked.fail("생년월일을 확인해 주세요.");
		}
		String gender = s(b.gender());
		if (!"F".equals(gender) && !"M".equals(gender)) {
			return Checked.fail("성별을 골라 주세요.");
		}
		String carrier = s(b.carrier());
		if (CARRIERS.stream().noneMatch(x -> x.code().equals(carrier))) {
			return Checked.fail("통신사를 골라 주세요.");
		}
		String p1 = s(b.phone1()), p2 = s(b.phone2()), p3 = s(b.phone3());
		if (!p1.matches("^01[016789]$") || !p2.matches("^[0-9]{3,4}$") || !p3.matches("^[0-9]{4}$")) {
			return Checked.fail("휴대폰 번호를 숫자로 확인해 주세요. (예: 010 / 1234 / 5678)");
		}
		String digits = p1 + p2 + p3;
		// 인증번호는 이 사람(이름·생년월일·성별·통신사·번호)에게 보낸 것: 받은 뒤 하나라도 바꾸면 다시 받아야 함
		String target = String.join("|", carrier, n, birth.toString(), gender, digits);
		return new Checked(null, n, birth, digits, target);
	}

	/** 인증번호 확인. 맞으면 null, 아니면 화면에 보일 문장 */
	public static String checkSmsCode(HttpSession session, String key, String target, String input, LocalDateTime now) {
		JoinSmsCode sms = (JoinSmsCode) session.getAttribute(key);
		if (sms == null) {
			return "[인증번호 받기]를 눌러 휴대폰 인증을 해 주세요.";
		}
		if (!sms.target().equals(target)) {
			return "인증번호를 받은 뒤 입력 정보가 바뀌었습니다. 인증번호를 다시 받아 주세요.";
		}
		if (now.isAfter(sms.expiresAt())) {
			session.removeAttribute(key);
			return "인증 시간이 지났습니다. 인증번호를 다시 받아 주세요.";
		}
		if (!input.matches("^[0-9]{6}$") || !MessageDigest.isEqual(input.getBytes(StandardCharsets.US_ASCII),
				sms.code().getBytes(StandardCharsets.US_ASCII))) {
			JoinSmsCode failed = sms.failed();
			if (failed.failCount() >= JoinSmsCode.MAX_FAIL) {
				session.removeAttribute(key);
				return "인증번호를 " + JoinSmsCode.MAX_FAIL + "번 틀렸습니다. 인증번호를 다시 받아 주세요.";
			}
			session.setAttribute(key, failed);
			return "인증번호가 맞지 않습니다. (" + failed.failCount() + "/" + JoinSmsCode.MAX_FAIL + ")";
		}
		return null;
	}

	/** 보낸 인증번호가 아직 쓸 수 있으면 연습용 인증번호와 남은 시간 */
	private SmsInfo smsInfo(HttpSession session) {
		JoinSmsCode sms = (JoinSmsCode) session.getAttribute(JoinSmsCode.SESSION_KEY);
		LocalDateTime now = LocalDateTime.now(clock);
		if (sms == null || !now.isBefore(sms.expiresAt())) {
			return null;
		}
		return new SmsInfo(sms.code(), Duration.between(now, sms.expiresAt()).toSeconds());
	}

	/** 연습용 CI: 이름·생년월일·휴대폰으로 만든 값 (같은 사람 = 같은 값이라 같은 사람 가입 제한을 확인할 수 있음) */
	static String demoCi(String name, LocalDate birth, String phone) {
		try {
			byte[] hash = MessageDigest.getInstance("SHA-256")
					.digest((name + "|" + birth + "|" + phone).getBytes(StandardCharsets.UTF_8));
			return "DEMO-" + HexFormat.of().formatHex(hash);
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	// ---------------------------------------------------------------- 2~4단계: 약관 · 정보 · 취향

	@GetMapping("/api/join/form")
	public ResponseEntity<?> formInfo(HttpSession session) {
		VerifiedIdentity identity = (VerifiedIdentity) session.getAttribute(SESSION_IDENTITY);
		if (identity == null) {
			return needIdentity();
		}
		VerifiedEmail email = (VerifiedEmail) session.getAttribute(SESSION_EMAIL);
		return ResponseEntity.ok(new FormInfo(identityOf(identity), joinService.joinTerms(), joinService.joinStyles(),
				MemberRules.MAX_STYLES, EMAIL_DOMAINS, emailCodeInfo(session), email == null ? null : email.email()));
	}

	// ---------------------------------------------------------------- 이메일 인증 (연습용)

	/** [인증번호 받기]: 쓸 수 있는 이메일(형식·중복)이면 인증번호를 만들고, 전에 인증한 주소는 지움 */
	@PostMapping("/api/join/email/send")
	public ResponseEntity<?> sendEmailCode(@RequestBody EmailBody body, HttpSession session) {
		if (session.getAttribute(SESSION_IDENTITY) == null) {
			return needIdentity();
		}
		String email = s(body.email());
		CheckResult available = joinService.checkEmail(email);
		if (!available.available()) {
			return ResponseEntity.badRequest().body(new ApiError("email", available.message(), 3));
		}
		String code = String.format("%06d", RANDOM.nextInt(1_000_000));
		LocalDateTime now = LocalDateTime.now(clock).withNano(0);
		session.removeAttribute(SESSION_EMAIL);
		session.setAttribute(JoinEmailCode.SESSION_KEY,
				new JoinEmailCode(email, code, now.plusMinutes(JoinEmailCode.VALID_MINUTES), 0));
		return ResponseEntity.ok(emailCodeInfo(session));
	}

	/** [확인]: 인증번호를 받은 주소와 같고 번호가 맞으면 인증을 마친 이메일로 세션에 둠 */
	@PostMapping("/api/join/email/verify")
	public ResponseEntity<?> verifyEmailCode(@RequestBody EmailBody body, HttpSession session) {
		if (session.getAttribute(SESSION_IDENTITY) == null) {
			return needIdentity();
		}
		JoinEmailCode sent = (JoinEmailCode) session.getAttribute(JoinEmailCode.SESSION_KEY);
		LocalDateTime now = LocalDateTime.now(clock).withNano(0);
		String email = s(body.email());
		if (sent == null) {
			return emailBad("[인증번호 받기]를 눌러 이메일 인증을 해 주세요.");
		}
		if (!sent.email().equalsIgnoreCase(email)) {
			return emailBad("인증번호를 받은 뒤 이메일이 바뀌었습니다. 인증번호를 다시 받아 주세요.");
		}
		if (now.isAfter(sent.expiresAt())) {
			session.removeAttribute(JoinEmailCode.SESSION_KEY);
			return emailBad("인증 시간이 지났습니다. 인증번호를 다시 받아 주세요.");
		}
		String input = s(body.code());
		if (!input.matches("^[0-9]{6}$") || !MessageDigest.isEqual(input.getBytes(StandardCharsets.US_ASCII),
				sent.code().getBytes(StandardCharsets.US_ASCII))) {
			JoinEmailCode failed = sent.failed();
			if (failed.failCount() >= JoinEmailCode.MAX_FAIL) {
				session.removeAttribute(JoinEmailCode.SESSION_KEY);
				return emailBad("인증번호를 " + JoinEmailCode.MAX_FAIL + "번 틀렸습니다. 인증번호를 다시 받아 주세요.");
			}
			session.setAttribute(JoinEmailCode.SESSION_KEY, failed);
			return emailBad("인증번호가 맞지 않습니다. (" + failed.failCount() + "/" + JoinEmailCode.MAX_FAIL + ")");
		}
		session.removeAttribute(JoinEmailCode.SESSION_KEY);
		session.setAttribute(SESSION_EMAIL, new VerifiedEmail(sent.email(), now));
		return ResponseEntity.ok(new EmailVerified(sent.email()));
	}

	/** 보낸 이메일 인증번호가 아직 쓸 수 있으면 연습용 인증번호와 남은 시간 */
	private EmailCodeInfo emailCodeInfo(HttpSession session) {
		JoinEmailCode sent = (JoinEmailCode) session.getAttribute(JoinEmailCode.SESSION_KEY);
		LocalDateTime now = LocalDateTime.now(clock);
		if (sent == null || !now.isBefore(sent.expiresAt())) {
			return null;
		}
		return new EmailCodeInfo(sent.email(), sent.code(), Duration.between(now, sent.expiresAt()).toSeconds());
	}

	private static void clearEmail(HttpSession session) {
		session.removeAttribute(JoinEmailCode.SESSION_KEY);
		session.removeAttribute(SESSION_EMAIL);
	}

	private static ResponseEntity<ApiError> emailBad(String message) {
		return ResponseEntity.badRequest().body(new ApiError("emailCode", message, 3));
	}

	/** [가입 완료]: 약관·정보·취향을 한 번에. 오류면 그 칸과 열어야 할 단계(2 약관 / 3 정보 / 4 취향) */
	@PostMapping("/api/join")
	public ResponseEntity<?> join(@RequestBody JoinForm form, HttpSession session, HttpServletRequest request) {
		VerifiedIdentity identity = (VerifiedIdentity) session.getAttribute(SESSION_IDENTITY);
		if (identity == null) {
			return needIdentity();
		}
		if (form.getPassword() != null && !form.getPassword().equals(form.getPasswordConfirm())) {
			return ResponseEntity.badRequest().body(new ApiError("passwordConfirm", "비밀번호가 서로 다릅니다.", 3));
		}

		JoinRequest req = new JoinRequest(identity, form.getMemberId(), form.getPassword(), form.getEmail(),
				(VerifiedEmail) session.getAttribute(SESSION_EMAIL), form.getNickname(), Channels.of(request), new LinkedHashSet<>(form.getTerms()), form.isSmsMarketing(),
				form.isEmailMarketing(), form.isPushMarketing(), form.isNightPushMarketing(), form.getStyles(),
				request.getRemoteAddr());
		String memberId;
		try {
			memberId = joinService.join(req);
		} catch (MemberJoinException e) {
			if ("identity".equals(e.getField())) {
				// 본인인증 결과로 가입할 수 없음 → 1단계부터 다시
				session.removeAttribute(SESSION_IDENTITY);
				clearEmail(session);
				return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiError("identity", e.getMessage(), 1));
			}
			return ResponseEntity.badRequest().body(new ApiError(e.getField(), e.getMessage(), stepOf(e.getField())));
		}
		session.removeAttribute(SESSION_IDENTITY);
		clearEmail(session);
		return ResponseEntity.ok(new Joined(memberId, form.getNickname().strip()));
	}

	/** 오류 칸이 있는 단계 */
	private static int stepOf(String field) {
		return switch (field) {
		case "terms", "marketing" -> 2;
		case "style" -> 4;
		default -> 3; // memberId·password·email·nickname·joinChannel
		};
	}

	// ---------------------------------------------------------------- 중복 확인 (화면의 [중복 확인] 버튼)

	@GetMapping("/api/join/check")
	public CheckResult check(@RequestParam String field, @RequestParam(defaultValue = "") String value,
			HttpSession session) {
		if (session.getAttribute(SESSION_IDENTITY) == null) {
			return CheckResult.no("본인인증을 먼저 해 주세요.");
		}
		return switch (field) {
		case "memberId" -> joinService.checkMemberId(value);
		case "email" -> joinService.checkEmail(value);
		case "nickname" -> joinService.checkNickname(value);
		default -> CheckResult.no("확인할 수 없는 항목입니다.");
		};
	}

	// ----------------------------------------------------------------

	private static Identity identityOf(VerifiedIdentity id) {
		String p = id.phone();
		return new Identity(id.name(), p.substring(0, 3) + "-****-" + p.substring(p.length() - 4),
				id.birthDate().toString(), "F".equals(id.gender()) ? "여" : "남");
	}

	private static ResponseEntity<ApiError> needIdentity() {
		return ResponseEntity.status(HttpStatus.FORBIDDEN).body(new ApiError("identity", "본인인증을 먼저 해 주세요.", 1));
	}

	private static ResponseEntity<ApiError> bad(String message) {
		return ResponseEntity.badRequest().body(ApiError.of(message));
	}

	static String s(String v) {
		return v == null ? "" : v.strip();
	}
}
