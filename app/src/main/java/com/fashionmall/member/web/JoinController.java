package com.fashionmall.member.web;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.Collections;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.fashionmall.member.dto.CheckResult;
import com.fashionmall.member.dto.JoinRequest;
import com.fashionmall.member.dto.VerifiedIdentity;
import com.fashionmall.member.service.MemberJoinException;
import com.fashionmall.member.service.MemberJoinService;
import com.fashionmall.member.service.MemberRules;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * 회원가입 (화면 시안 join.html: 본인인증 → 약관 동의 → 정보 입력 → 취향 선택).
 * <p>
 * 1단계 본인인증은 <b>연습용</b>: 실제로는 본인확인기관(PASS 등) 결과를 받지만 계약이 필요해서, 이름·휴대폰·생년월일·성별을
 * 입력하고 휴대폰 인증번호(문자 대신 화면에 표시)를 맞히면 인증된 것으로 보고 CI는 그 값으로 만든 가짜 값(같은 사람이면 같은 값)을 쓴다. 인증 결과는 세션에 두고 고객이 2~4단계에서 고칠 수
 * 없게 한다. 2~4단계는 한 화면(탭)에서 입력해 한 번에 가입한다. 체형 정보는 회원 체형 백엔드를 만든 뒤에 붙인다.
 */
@Controller
public class JoinController {

	static final String SESSION_IDENTITY = "joinIdentity";
	private static final SecureRandom RANDOM = new SecureRandom();
	private static final LocalDate BIRTH_MIN = LocalDate.of(1900, 1, 1);

	/**
	 * 통신사 (본인확인기관은 통신사 가입 정보와 대조해 인증번호를 보냄). 인증 요청에만 쓰고 회원 정보로 저장하지 않는다.
	 */
	static final Map<String, String> CARRIERS;
	static {
		Map<String, String> m = new LinkedHashMap<>();
		m.put("SKT", "SKT");
		m.put("KT", "KT");
		m.put("LGU", "LG U+");
		m.put("MVNO_SKT", "알뜰폰 (SKT)");
		m.put("MVNO_KT", "알뜰폰 (KT)");
		m.put("MVNO_LGU", "알뜰폰 (LG U+)");
		CARRIERS = Collections.unmodifiableMap(m);
	}

	private final MemberJoinService joinService;
	private final Clock clock;

	public JoinController(MemberJoinService joinService, Clock clock) {
		this.joinService = joinService;
		this.clock = clock;
	}

	// ---------------------------------------------------------------- 1단계: 본인인증 (연습용)

	@GetMapping("/join")
	public String identityForm(HttpSession session, Model model) {
		if (session.getAttribute(LoginMember.SESSION_KEY) != null) {
			return "redirect:/";
		}
		return identityPage(model, session);
	}

	/**
	 * 본인인증 화면의 두 버튼: [인증번호 받기] {@code action=send}, [본인인증 하고 다음] {@code action=verify}.
	 * 휴대폰 번호는 3·4·4칸({@code phone1~3})으로 받는다.
	 */
	@PostMapping("/join/identity")
	public String identity(@RequestParam(defaultValue = "verify") String action,
			@RequestParam(defaultValue = "") String name, @RequestParam(defaultValue = "") String phone1,
			@RequestParam(defaultValue = "") String phone2, @RequestParam(defaultValue = "") String phone3,
			@RequestParam(defaultValue = "") String birthDate, @RequestParam(defaultValue = "") String gender,
			@RequestParam(defaultValue = "") String carrier, @RequestParam(defaultValue = "") String smsCode,
			HttpSession session, Model model) {
		model.addAttribute("name", name);
		model.addAttribute("phone1", phone1);
		model.addAttribute("phone2", phone2);
		model.addAttribute("phone3", phone3);
		model.addAttribute("birthDate", birthDate);
		model.addAttribute("gender", gender);
		model.addAttribute("carrier", carrier);

		// 화면 순서(본인확인기관 화면과 같음): 이름 → 생년월일 → 성별 → 통신사 → 휴대폰 번호
		String n = name.strip();
		String p1 = phone1.strip(), p2 = phone2.strip(), p3 = phone3.strip();
		if (!n.matches("^[가-힣A-Za-z ]{2,20}$")) {
			return identityError(model, session, "이름을 2~20자 한글·영문으로 입력해 주세요.");
		}
		LocalDate birth;
		try {
			birth = LocalDate.parse(birthDate);
		} catch (DateTimeParseException e) {
			return identityError(model, session, "생년월일을 골라 주세요.");
		}
		if (birth.isBefore(BIRTH_MIN) || birth.isAfter(LocalDate.now(clock))) {
			return identityError(model, session, "생년월일을 확인해 주세요.");
		}
		if (!"F".equals(gender) && !"M".equals(gender)) {
			return identityError(model, session, "성별을 골라 주세요.");
		}
		if (!CARRIERS.containsKey(carrier)) {
			return identityError(model, session, "통신사를 골라 주세요.");
		}
		if (!p1.matches("^01[016789]$") || !p2.matches("^[0-9]{3,4}$") || !p3.matches("^[0-9]{4}$")) {
			return identityError(model, session, "휴대폰 번호를 숫자로 확인해 주세요. (예: 010 / 1234 / 5678)");
		}
		String digits = p1 + p2 + p3;
		// 인증번호는 이 사람(이름·생년월일·성별·통신사·번호)에게 보낸 것: 받은 뒤 하나라도 바꾸면 다시 받아야 함
		String target = String.join("|", carrier, n, birth.toString(), gender, digits);

		LocalDateTime now = LocalDateTime.now(clock).withNano(0);
		if ("send".equals(action)) {
			// 연습용: 문자 발송 서비스(유료) 대신 인증번호를 화면에 보여 준다
			String code = String.format("%06d", RANDOM.nextInt(1_000_000));
			session.setAttribute(JoinSmsCode.SESSION_KEY,
					new JoinSmsCode(target, code, now.plusMinutes(JoinSmsCode.VALID_MINUTES), 0));
			model.addAttribute("notice", "인증번호를 보냈습니다. " + JoinSmsCode.VALID_MINUTES + "분 안에 입력해 주세요.");
			return identityPage(model, session);
		}

		String smsError = checkSmsCode(session, target, smsCode.strip(), now);
		if (smsError != null) {
			return identityError(model, session, smsError);
		}

		VerifiedIdentity identity = new VerifiedIdentity(n, digits, birth, gender, demoCi(n, birth, digits), now);
		try {
			joinService.verifyIdentity(identity);
		} catch (MemberJoinException e) {
			return identityError(model, session, e.getMessage());
		}
		session.removeAttribute(JoinSmsCode.SESSION_KEY);
		session.setAttribute(SESSION_IDENTITY, identity);
		return "redirect:/join/form";
	}

	/** 인증번호 확인. 맞으면 null, 아니면 화면에 보일 문장 */
	private static String checkSmsCode(HttpSession session, String target, String input, LocalDateTime now) {
		JoinSmsCode sms = (JoinSmsCode) session.getAttribute(JoinSmsCode.SESSION_KEY);
		if (sms == null) {
			return "[인증번호 받기]를 눌러 휴대폰 인증을 해 주세요.";
		}
		if (!sms.target().equals(target)) {
			return "인증번호를 받은 뒤 입력 정보가 바뀌었습니다. 인증번호를 다시 받아 주세요.";
		}
		if (now.isAfter(sms.expiresAt())) {
			session.removeAttribute(JoinSmsCode.SESSION_KEY);
			return "인증 시간이 지났습니다. 인증번호를 다시 받아 주세요.";
		}
		if (!input.matches("^[0-9]{6}$") || !MessageDigest.isEqual(input.getBytes(StandardCharsets.US_ASCII),
				sms.code().getBytes(StandardCharsets.US_ASCII))) {
			JoinSmsCode failed = sms.failed();
			if (failed.failCount() >= JoinSmsCode.MAX_FAIL) {
				session.removeAttribute(JoinSmsCode.SESSION_KEY);
				return "인증번호를 " + JoinSmsCode.MAX_FAIL + "번 틀렸습니다. 인증번호를 다시 받아 주세요.";
			}
			session.setAttribute(JoinSmsCode.SESSION_KEY, failed);
			return "인증번호가 맞지 않습니다. (" + failed.failCount() + "/" + JoinSmsCode.MAX_FAIL + ")";
		}
		return null;
	}

	private String identityError(Model model, HttpSession session, String message) {
		model.addAttribute("error", message);
		return identityPage(model, session);
	}

	/** 보낸 인증번호가 아직 쓸 수 있으면 화면에 연습용 인증번호와 남은 시간을 넘긴다 */
	private String identityPage(Model model, HttpSession session) {
		model.addAttribute("carriers", CARRIERS);
		// 생년월일 칸 범위 (범위가 없으면 브라우저가 연도를 6자리까지 받음)
		model.addAttribute("birthMin", BIRTH_MIN.toString());
		model.addAttribute("today", LocalDate.now(clock).toString());
		JoinSmsCode sms = (JoinSmsCode) session.getAttribute(JoinSmsCode.SESSION_KEY);
		LocalDateTime now = LocalDateTime.now(clock);
		if (sms != null && now.isBefore(sms.expiresAt())) {
			model.addAttribute("smsSent", true);
			model.addAttribute("demoCode", sms.code());
			model.addAttribute("smsLeftSeconds", Duration.between(now, sms.expiresAt()).toSeconds());
		}
		return "member/join-identity";
	}

	/** 연습용 CI: 이름·생년월일·휴대폰으로 만든 값 (같은 사람 = 같은 값이라 같은 사람 가입 제한을 확인할 수 있음) */
	private static String demoCi(String name, LocalDate birth, String phone) {
		try {
			byte[] hash = MessageDigest.getInstance("SHA-256")
					.digest((name + "|" + birth + "|" + phone).getBytes(StandardCharsets.UTF_8));
			return "DEMO-" + HexFormat.of().formatHex(hash);
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	// ---------------------------------------------------------------- 2~4단계: 약관 · 정보 · 취향

	@GetMapping("/join/form")
	public String joinForm(HttpSession session, Model model) {
		VerifiedIdentity identity = (VerifiedIdentity) session.getAttribute(SESSION_IDENTITY);
		if (identity == null) {
			return "redirect:/join";
		}
		return showForm(model, identity, new JoinForm(), Map.of(), 2);
	}

	@PostMapping("/join/form")
	public String join(@ModelAttribute("form") JoinForm form, HttpSession session, HttpServletRequest request,
			Model model, RedirectAttributes redirect) {
		VerifiedIdentity identity = (VerifiedIdentity) session.getAttribute(SESSION_IDENTITY);
		if (identity == null) {
			return "redirect:/join";
		}
		if (form.getPassword() != null && !form.getPassword().equals(form.getPasswordConfirm())) {
			return showForm(model, identity, form, Map.of("passwordConfirm", "비밀번호가 서로 다릅니다."), 3);
		}

		JoinRequest req = new JoinRequest(identity, form.getMemberId(), form.getPassword(), form.getEmail(),
				form.getNickname(), Channels.of(request), new LinkedHashSet<>(form.getTerms()), form.isSmsMarketing(),
				form.isEmailMarketing(), form.isPushMarketing(), form.isNightPushMarketing(), form.getStyles(),
				request.getRemoteAddr());
		String memberId;
		try {
			memberId = joinService.join(req);
		} catch (MemberJoinException e) {
			if ("identity".equals(e.getField())) {
				// 본인인증 결과로 가입할 수 없음 → 1단계부터 다시
				session.removeAttribute(SESSION_IDENTITY);
				redirect.addFlashAttribute("error", e.getMessage());
				return "redirect:/join";
			}
			Map<String, String> errors = new HashMap<>();
			errors.put(e.getField(), e.getMessage());
			return showForm(model, identity, form, errors, stepOf(e.getField()));
		}

		session.removeAttribute(SESSION_IDENTITY);
		redirect.addFlashAttribute("joined", form.getNickname().strip());
		redirect.addFlashAttribute("memberId", memberId);
		return "redirect:/login";
	}

	private String showForm(Model model, VerifiedIdentity identity, JoinForm form, Map<String, String> errors, int step) {
		form.setPassword(null);
		form.setPasswordConfirm(null);
		model.addAttribute("form", form);
		model.addAttribute("errors", errors);
		model.addAttribute("step", step);
		model.addAttribute("terms", joinService.joinTerms());
		model.addAttribute("styles", joinService.joinStyles());
		model.addAttribute("maxStyles", MemberRules.MAX_STYLES);
		model.addAttribute("idName", identity.name());
		model.addAttribute("idPhone", maskPhone(identity.phone()));
		model.addAttribute("idBirth", identity.birthDate().toString());
		model.addAttribute("idGender", "F".equals(identity.gender()) ? "여" : "남");
		return "member/join";
	}

	/** 오류 칸이 있는 단계 (화면 탭) */
	private static int stepOf(String field) {
		return switch (field) {
		case "terms", "marketing" -> 2;
		case "style" -> 4;
		default -> 3; // memberId·password·email·nickname·joinChannel
		};
	}

	/** 010-****-5678 */
	private static String maskPhone(String digits) {
		return digits.substring(0, 3) + "-****-" + digits.substring(digits.length() - 4);
	}

	// ---------------------------------------------------------------- 중복 확인 (화면의 [중복 확인] 버튼)

	/** 응답: 첫 글자 Y(쓸 수 있음)/N + 탭 + 문장 (JSON 라이브러리 없이 글자로) */
	@GetMapping(value = "/join/check", produces = MediaType.TEXT_PLAIN_VALUE + ";charset=UTF-8")
	@ResponseBody
	public String check(@RequestParam String field, @RequestParam(defaultValue = "") String value, HttpSession session) {
		if (session.getAttribute(SESSION_IDENTITY) == null) {
			return "N\t본인인증을 먼저 해 주세요.";
		}
		CheckResult result = switch (field) {
		case "memberId" -> joinService.checkMemberId(value);
		case "email" -> joinService.checkEmail(value);
		case "nickname" -> joinService.checkNickname(value);
		default -> CheckResult.no("확인할 수 없는 항목입니다.");
		};
		return (result.available() ? "Y" : "N") + "\t" + result.message();
	}

}
