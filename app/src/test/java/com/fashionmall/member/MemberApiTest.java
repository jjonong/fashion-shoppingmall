package com.fashionmall.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import jakarta.servlet.http.Cookie;

import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.member.service.MemberJoinService;
import com.fashionmall.member.web.LoginMember;

import tools.jackson.databind.json.JsonMapper;

/**
 * 회원가입·로그인 API (컨트롤러 → 서비스 → 테스트 DB, 테스트마다 롤백). 화면(React)이 받는 JSON과 세션을 확인한다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MemberApiTest {

	private static final JsonMapper JSON = JsonMapper.builder().build();

	@Autowired
	MockMvc mvc;

	@Autowired
	MemberJoinService joinService;

	private ResultActions postJson(String url, MockHttpSession session, Object body) throws Exception {
		return mvc.perform(post(url).session(session).contentType(MediaType.APPLICATION_JSON)
				.content(JSON.writeValueAsString(body)));
	}

	/** 본인인증 화면 입력값 (휴대폰 3·4·4칸) */
	private static Map<String, Object> identity(String name, String p1, String p2, String p3, String birth,
			String carrier) {
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("name", name);
		m.put("phone1", p1);
		m.put("phone2", p2);
		m.put("phone3", p3);
		m.put("birthDate", birth);
		m.put("gender", "F");
		m.put("carrier", carrier);
		return m;
	}

	private static Map<String, Object> identity(String p2, String p3, String birth) {
		return identity("박새봄", "010", p2, p3, birth, "SKT");
	}

	private static Map<String, Object> withCode(Map<String, Object> m, String code) {
		m.put("smsCode", code);
		return m;
	}

	/** [인증번호 받기]를 누르고 화면에 보인 연습용 인증번호 */
	private String sendCode(MockHttpSession session, String p2, String p3, String birth) throws Exception {
		String body = postJson("/api/join/identity/send", session, identity(p2, p3, birth))
				.andExpect(status().isOk()).andExpect(jsonPath("$.leftSeconds").isNumber())
				.andReturn().getResponse().getContentAsString();
		return JSON.readTree(body).get("demoCode").asString();
	}

	/** 1단계 연습용 본인인증만 통과한 세션 (이메일 인증 전) */
	private MockHttpSession identityOnly() throws Exception {
		MockHttpSession session = new MockHttpSession();
		String code = sendCode(session, "1234", "9876", "1999-03-15");
		postJson("/api/join/identity/verify", session, withCode(identity("1234", "9876", "1999-03-15"), code))
				.andExpect(status().isOk()).andExpect(jsonPath("$.phone").value("010-****-9876"));
		assertThat(session.getAttribute("joinSms")).isNull();
		return session;
	}

	/** [인증번호 받기]를 누르고 화면에 보인 연습용 이메일 인증번호 */
	private String sendEmailCode(MockHttpSession session, String email) throws Exception {
		String body = postJson("/api/join/email/send", session, Map.of("email", email)).andExpect(status().isOk())
				.andExpect(jsonPath("$.email").value(email)).andExpect(jsonPath("$.leftSeconds").isNumber())
				.andReturn().getResponse().getContentAsString();
		return JSON.readTree(body).get("demoCode").asString();
	}

	private ResultActions verifyEmail(MockHttpSession session, String email, String code) throws Exception {
		return postJson("/api/join/email/verify", session, Map.of("email", email, "code", code));
	}

	/** 본인인증과 이메일 인증(newbie01@example.com)을 통과한 세션 */
	private MockHttpSession verified() throws Exception {
		MockHttpSession session = identityOnly();
		verifyEmail(session, "newbie01@example.com", sendEmailCode(session, "newbie01@example.com"))
				.andExpect(status().isOk()).andExpect(jsonPath("$.email").value("newbie01@example.com"));
		return session;
	}

	/** 가입 화면 입력값 (바꿀 칸만 덮어씀) */
	private static Map<String, Object> form(Object... overrides) {
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("terms", List.of("SERVICE", "PRIVACY", "AGE_14"));
		m.put("memberId", "newbie01");
		m.put("password", MemberTestData.PASSWORD);
		m.put("passwordConfirm", MemberTestData.PASSWORD);
		m.put("emailLocal", "newbie01");
		m.put("emailDomain", "example.com");
		m.put("nickname", "새봄옷장");
		for (int i = 0; i < overrides.length; i += 2) {
			m.put((String) overrides[i], overrides[i + 1]);
		}
		return m;
	}

	private void joined() throws Exception {
		postJson("/api/join", verified(), form("styles", List.of("MINIMAL"))).andExpect(status().isOk());
	}

	private ResultActions login(MockHttpSession session, String memberId, String password) throws Exception {
		return postJson("/api/login", session, Map.of("memberId", memberId, "password", password));
	}

	// ---------------------------------------------------------------- 1단계: 본인인증

	@Test
	void 본인인증을_안_하면_가입_화면_정보를_주지_않는다() throws Exception {
		mvc.perform(get("/api/join/form")).andExpect(status().isForbidden())
				.andExpect(jsonPath("$.field").value("identity"));
		postJson("/api/join", new MockHttpSession(), form()).andExpect(status().isForbidden());
	}

	@Test
	void 만_14세_미만은_본인인증_단계에서_막힌다() throws Exception {
		MockHttpSession session = new MockHttpSession();
		String code = sendCode(session, "2222", "3333", "2020-01-01");
		postJson("/api/join/identity/verify", session, withCode(identity("2222", "3333", "2020-01-01"), code))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("만 14세 미만은 가입할 수 없습니다."));
	}

	@Test
	void 휴대폰_번호는_칸마다_숫자_자릿수를_확인한다() throws Exception {
		String msg = "휴대폰 번호를 숫자로 확인해 주세요. (예: 010 / 1234 / 5678)";
		MockHttpSession session = new MockHttpSession();
		postJson("/api/join/identity/send", session, identity("박새봄", "010", "12a4", "9876", "1999-03-15", "SKT"))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value(msg));
		assertThat(session.getAttribute("joinSms")).isNull();
		postJson("/api/join/identity/send", session, identity("박새봄", "010", "1234", "98765", "1999-03-15", "SKT"))
				.andExpect(jsonPath("$.message").value(msg));
		postJson("/api/join/identity/send", session, identity("박새봄", "020", "1234", "9876", "1999-03-15", "SKT"))
				.andExpect(jsonPath("$.message").value(msg));
	}

	@Test
	void 생년월일은_1900년부터_오늘까지만_받는다() throws Exception {
		for (String birth : new String[] { "1899-12-31", "2999-01-01", "+275760-01-01", "19990315" }) {
			MockHttpSession session = new MockHttpSession();
			postJson("/api/join/identity/send", session, identity("1234", "9876", birth))
					.andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", startsWith("생년월일을")));
			assertThat(session.getAttribute("joinSms")).isNull();
		}
		mvc.perform(get("/api/join/identity")).andExpect(jsonPath("$.birthMin").value("1900-01-01"))
				.andExpect(jsonPath("$.today").isString()).andExpect(jsonPath("$.sms").doesNotExist());
	}

	@Test
	void 인증번호를_받으려면_통신사를_골라야_한다() throws Exception {
		Map<String, Object> noCarrier = identity("1234", "9876", "1999-03-15");
		noCarrier.remove("carrier");
		postJson("/api/join/identity/send", new MockHttpSession(), noCarrier)
				.andExpect(jsonPath("$.message").value("통신사를 골라 주세요."));
		postJson("/api/join/identity/send", new MockHttpSession(),
				identity("박새봄", "010", "1234", "9876", "1999-03-15", "LGT"))
				.andExpect(jsonPath("$.message").value("통신사를 골라 주세요."));
		mvc.perform(get("/api/join/identity")).andExpect(jsonPath("$.carriers.length()").value(6))
				.andExpect(jsonPath("$.carriers[2].label").value("LG U+"));
	}

	@Test
	void 인증번호를_받지_않거나_틀리면_다음으로_갈_수_없다() throws Exception {
		MockHttpSession session = new MockHttpSession();
		postJson("/api/join/identity/verify", session, withCode(identity("1234", "9876", "1999-03-15"), "123456"))
				.andExpect(jsonPath("$.message").value("[인증번호 받기]를 눌러 휴대폰 인증을 해 주세요."));

		String code = sendCode(session, "1234", "9876", "1999-03-15");
		String wrong = code.equals("000000") ? "111111" : "000000";
		postJson("/api/join/identity/verify", session, withCode(identity("1234", "9876", "1999-03-15"), wrong))
				.andExpect(jsonPath("$.message").value("인증번호가 맞지 않습니다. (1/5)"));
		// 틀려도 받은 인증번호는 그대로 (화면이 다시 물어보면 남은 시간과 함께 줌)
		mvc.perform(get("/api/join/identity").session(session)).andExpect(jsonPath("$.sms.demoCode").value(code));
		assertThat(session.getAttribute("joinIdentity")).isNull();
	}

	@Test
	void 인증번호는_받은_사람_정보가_그대로일_때만_쓸_수_있고_5번_틀리면_다시_받는다() throws Exception {
		MockHttpSession session = new MockHttpSession();
		String code = sendCode(session, "1234", "9876", "1999-03-15");
		String changed = "인증번호를 받은 뒤 입력 정보가 바뀌었습니다. 인증번호를 다시 받아 주세요.";
		postJson("/api/join/identity/verify", session, withCode(identity("5555", "9876", "1999-03-15"), code))
				.andExpect(jsonPath("$.message").value(changed));
		postJson("/api/join/identity/verify", session,
				withCode(identity("김새봄", "010", "1234", "9876", "1999-03-15", "SKT"), code))
				.andExpect(jsonPath("$.message").value(changed));
		postJson("/api/join/identity/verify", session,
				withCode(identity("박새봄", "010", "1234", "9876", "1999-03-15", "KT"), code))
				.andExpect(jsonPath("$.message").value(changed));

		String wrong = code.equals("000000") ? "111111" : "000000";
		for (int i = 1; i < 5; i++) {
			postJson("/api/join/identity/verify", session, withCode(identity("1234", "9876", "1999-03-15"), wrong));
		}
		postJson("/api/join/identity/verify", session, withCode(identity("1234", "9876", "1999-03-15"), wrong))
				.andExpect(jsonPath("$.message").value("인증번호를 5번 틀렸습니다. 인증번호를 다시 받아 주세요."));
		mvc.perform(get("/api/join/identity").session(session)).andExpect(jsonPath("$.sms").doesNotExist());
		// 틀린 뒤에는 맞는 번호를 넣어도 다시 받아야 한다
		postJson("/api/join/identity/verify", session, withCode(identity("1234", "9876", "1999-03-15"), code))
				.andExpect(jsonPath("$.message").value("[인증번호 받기]를 눌러 휴대폰 인증을 해 주세요."));
	}

	// ---------------------------------------------------------------- 2~4단계: 약관 · 정보 · 취향

	@Test
	void 가입_화면에는_본인인증_결과가_가려져_보이고_약관_스타일이_온다() throws Exception {
		mvc.perform(get("/api/join/form").session(verified())).andExpect(status().isOk())
				.andExpect(jsonPath("$.identity.phone").value("010-****-9876"))
				.andExpect(jsonPath("$.identity.gender").value("여")).andExpect(jsonPath("$.maxStyles").value(3))
				.andExpect(jsonPath("$.terms[0].termsType").isString())
				.andExpect(jsonPath("$.terms[0].createdBy").doesNotExist())
				.andExpect(jsonPath("$.styles[0].styleCode").isString());
	}

	@Test
	void 비밀번호_규칙_오류는_정보_입력_단계() throws Exception {
		postJson("/api/join", verified(), form("password", "short", "passwordConfirm", "short"))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("password"))
				.andExpect(jsonPath("$.step").value(3));
	}

	@Test
	void 비밀번호_확인이_다르면_가입되지_않고_정보_입력_단계() throws Exception {
		postJson("/api/join", verified(), form("passwordConfirm", MemberTestData.PASSWORD + "x"))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("passwordConfirm"))
				.andExpect(jsonPath("$.message").value("비밀번호가 서로 다릅니다.")).andExpect(jsonPath("$.step").value(3));
		postJson("/api/join", verified(), form("passwordConfirm", null)).andExpect(jsonPath("$.step").value(3));
		assertThat(joinService.checkMemberId("newbie01").available()).isTrue();
	}

	@Test
	void 스타일을_4개_고르면_가입되지_않고_취향_단계() throws Exception {
		postJson("/api/join", verified(), form("styles", List.of("MINIMAL", "CASUAL", "CLASSIC", "STREET")))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("style"))
				.andExpect(jsonPath("$.message").value("스타일은 최대 3개까지 고를 수 있습니다."))
				.andExpect(jsonPath("$.step").value(4));
	}

	@Test
	void 필수_약관을_빠뜨리면_약관_단계() throws Exception {
		postJson("/api/join", verified(), form("terms", List.of("SERVICE"))).andExpect(jsonPath("$.step").value(2));
	}

	@Test
	void 가입하면_본인인증_결과는_세션에서_지운다() throws Exception {
		MockHttpSession session = verified();
		postJson("/api/join", session, form()).andExpect(status().isOk())
				.andExpect(jsonPath("$.memberId").value("newbie01")).andExpect(jsonPath("$.nickname").value("새봄옷장"));
		assertThat(session.getAttribute("joinIdentity")).isNull();
	}

	@Test
	void 이메일은_아이디_칸과_도메인_칸을_합쳐_가입한다() throws Exception {
		postJson("/api/join", verified(), form("emailDomain", "")).andExpect(jsonPath("$.field").value("email"))
				.andExpect(jsonPath("$.message").value("이메일 주소를 확인해 주세요.")).andExpect(jsonPath("$.step").value(3));
		postJson("/api/join", verified(), form("emailLocal", " newbie01 ")).andExpect(status().isOk());
		assertThat(joinService.checkEmail("newbie01@example.com").message()).isEqualTo("이미 가입된 이메일입니다.");
	}

	// ---------------------------------------------------------------- 이메일 인증

	@Test
	void 이메일_인증을_안_하면_가입되지_않고_정보_입력_단계() throws Exception {
		postJson("/api/join", identityOnly(), form()).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.field").value("email")).andExpect(jsonPath("$.message").value("이메일 인증을 해 주세요."))
				.andExpect(jsonPath("$.step").value(3));
		// 인증한 주소와 다른 이메일로 가입해도 안 됨
		postJson("/api/join", verified(), form("emailLocal", "newbie02")).andExpect(jsonPath("$.field").value("email"));
	}

	@Test
	void 이미_가입된_이메일과_본인인증_전에는_인증번호를_보내지_않는다() throws Exception {
		postJson("/api/join/email/send", identityOnly(), Map.of("email", "JIWOO01@example.com"))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("이미 가입된 이메일입니다."));
		postJson("/api/join/email/send", identityOnly(), Map.of("email", "no-at-sign"))
				.andExpect(jsonPath("$.message").value("이메일 주소를 확인해 주세요."));
		postJson("/api/join/email/send", new MockHttpSession(), Map.of("email", "newbie01@example.com"))
				.andExpect(status().isForbidden());
	}

	@Test
	void 이메일_인증번호는_받은_주소에만_5번_틀리면_다시() throws Exception {
		MockHttpSession session = identityOnly();
		String code = sendEmailCode(session, "newbie01@example.com");
		// 가입 화면을 다시 열어도 보낸 인증번호가 보임
		mvc.perform(get("/api/join/form").session(session)).andExpect(jsonPath("$.emailCode.demoCode").value(code))
				.andExpect(jsonPath("$.verifiedEmail").doesNotExist());
		verifyEmail(session, "newbie02@example.com", code).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.field").value("emailCode"))
				.andExpect(jsonPath("$.message").value(startsWith("인증번호를 받은 뒤 이메일이 바뀌었습니다")));
		String wrong = code.equals("000000") ? "111111" : "000000";
		for (int i = 1; i < 5; i++) {
			verifyEmail(session, "newbie01@example.com", wrong).andExpect(jsonPath("$.message").value("인증번호가 맞지 않습니다. (" + i + "/5)"));
		}
		verifyEmail(session, "newbie01@example.com", wrong).andExpect(jsonPath("$.message").value(startsWith("인증번호를 5번 틀렸습니다")));
		verifyEmail(session, "newbie01@example.com", code).andExpect(jsonPath("$.message").value(startsWith("[인증번호 받기]")));
		// 다시 받으면 인증되고, 가입 화면에 인증한 주소가 보임
		verifyEmail(session, "NEWBIE01@example.com", sendEmailCode(session, "newbie01@example.com")).andExpect(status().isOk());
		mvc.perform(get("/api/join/form").session(session)).andExpect(jsonPath("$.verifiedEmail").value("newbie01@example.com"))
				.andExpect(jsonPath("$.emailCode").doesNotExist());
		// 다른 주소로 인증번호를 다시 받으면 앞의 인증은 지워짐
		sendEmailCode(session, "newbie02@example.com");
		mvc.perform(get("/api/join/form").session(session)).andExpect(jsonPath("$.verifiedEmail").doesNotExist());
	}

	@Test
	void 가입하면_이메일_인증_결과도_세션에서_지운다() throws Exception {
		MockHttpSession session = verified();
		postJson("/api/join", session, form()).andExpect(status().isOk());
		assertThat(session.getAttribute("joinEmail")).isNull();
	}

	@Test
	void 중복_확인() throws Exception {
		mvc.perform(get("/api/join/check").session(verified()).param("field", "memberId").param("value", "jiwoo01"))
				.andExpect(jsonPath("$.available").value(false))
				.andExpect(jsonPath("$.message").value("이미 사용 중인 아이디입니다."));
		mvc.perform(get("/api/join/check").param("field", "memberId").param("value", "newbie01"))
				.andExpect(jsonPath("$.message").value("본인인증을 먼저 해 주세요."));
	}

	// ---------------------------------------------------------------- 로그인

	@Test
	void 로그인하면_세션에_회원이_들어가고_로그아웃하면_빠진다() throws Exception {
		joined();
		MockHttpSession session = new MockHttpSession();
		mvc.perform(get("/api/me").session(session)).andExpect(jsonPath("$.member").doesNotExist());
		login(session, "newbie01", MemberTestData.PASSWORD).andExpect(status().isOk())
				.andExpect(jsonPath("$.member.nickname").value("새봄옷장"))
				.andExpect(request().sessionAttribute(LoginMember.SESSION_KEY,
						org.hamcrest.Matchers.hasProperty("gradeCode", org.hamcrest.Matchers.is("GREEN"))));
		mvc.perform(get("/api/me").session(session)).andExpect(jsonPath("$.member.memberId").value("newbie01"));

		mvc.perform(post("/api/logout").session(session)).andExpect(status().isNoContent());
		assertThat(session.isInvalid()).isTrue();
	}

	@Test
	void 틀린_비밀번호와_없는_아이디는_같은_문장() throws Exception {
		joined();
		login(new MockHttpSession(), "newbie01", "wrong!1234").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("아이디 또는 비밀번호가 맞지 않습니다."));
		login(new MockHttpSession(), "nobody99", "wrong!1234")
				.andExpect(jsonPath("$.message").value("아이디 또는 비밀번호가 맞지 않습니다."));
		login(new MockHttpSession(), "", "").andExpect(jsonPath("$.message").value("아이디와 비밀번호를 입력해 주세요."));
	}

	@Test
	void 폼으로_보낸_로그인은_받지_않는다() throws Exception {
		// 다른 사이트의 폼이 로그인·가입을 대신 보내지 못하게 JSON만 받음
		joined();
		MockHttpSession session = new MockHttpSession();
		mvc.perform(post("/api/login").session(session).param("memberId", "newbie01")
				.param("password", MemberTestData.PASSWORD)).andExpect(status().is4xxClientError());
		// 폼이 JSON처럼 보이는 글을 text/plain으로 보내도 받지 않음
		mvc.perform(post("/api/login").session(session).contentType(MediaType.TEXT_PLAIN)
				.content("{\"memberId\":\"newbie01\",\"password\":\"" + MemberTestData.PASSWORD + "\"}"))
				.andExpect(status().isUnsupportedMediaType());
		assertThat(session.getAttribute(LoginMember.SESSION_KEY)).isNull();
	}

	@Test
	void 아이디_저장과_자동_로그인_쿠키() throws Exception {
		joined();
		mvc.perform(get("/api/login/form")).andExpect(jsonPath("$.savedId").doesNotExist());
		var res = postJson("/api/login", new MockHttpSession(),
				Map.of("memberId", "newbie01", "password", MemberTestData.PASSWORD, "saveId", true, "autoLogin", true))
				.andExpect(status().isOk())
				.andExpect(cookie().value("SAVED_ID", "newbie01")).andExpect(cookie().httpOnly("SAVED_ID", true))
				.andExpect(cookie().httpOnly("AUTO_LOGIN", true)).andExpect(cookie().maxAge("AUTO_LOGIN", 30 * 24 * 3600))
				.andReturn().getResponse();
		String token = res.getCookie("AUTO_LOGIN").getValue();
		mvc.perform(get("/api/login/form").cookie(new Cookie("SAVED_ID", "newbie01"))).andExpect(jsonPath("$.savedId").value("newbie01"));
		mvc.perform(get("/api/login/form").cookie(new Cookie("SAVED_ID", "<script>"))).andExpect(jsonPath("$.savedId").doesNotExist());

		// 세션이 없어도(브라우저를 다시 열면) 자동 로그인 쿠키로 로그인, 새 토큰으로 바꿔 줌
		var me = mvc.perform(get("/api/me").cookie(new Cookie("AUTO_LOGIN", token)))
				.andExpect(jsonPath("$.member.memberId").value("newbie01")).andReturn();
		String next = me.getResponse().getCookie("AUTO_LOGIN").getValue();
		assertThat(next).isNotEqualTo(token);

		// 로그아웃하면 자동 로그인을 끊고 쿠키를 지움 (저장한 아이디는 그대로)
		MockHttpSession s = (MockHttpSession) me.getRequest().getSession();
		mvc.perform(post("/api/logout").session(s).cookie(new Cookie("AUTO_LOGIN", next)))
				.andExpect(cookie().maxAge("AUTO_LOGIN", 0)).andExpect(cookie().doesNotExist("SAVED_ID"));
		mvc.perform(get("/api/me").cookie(new Cookie("AUTO_LOGIN", next))).andExpect(jsonPath("$.member").doesNotExist())
				.andExpect(cookie().maxAge("AUTO_LOGIN", 0));

		// 아이디 저장을 끄고 로그인하면 지움
		postJson("/api/login", new MockHttpSession(), Map.of("memberId", "newbie01", "password", MemberTestData.PASSWORD))
				.andExpect(cookie().maxAge("SAVED_ID", 0)).andExpect(cookie().maxAge("AUTO_LOGIN", 0));
	}
}
