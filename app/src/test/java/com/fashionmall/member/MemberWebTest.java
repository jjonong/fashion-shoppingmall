package com.fashionmall.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.member.web.LoginMember;

/**
 * 회원가입·로그인 화면 흐름 (컨트롤러 → 서비스 → 테스트 DB, 테스트마다 롤백).
 * MockMvc는 JSP를 그리지 않아 어느 화면으로 가는지·화면에 넘기는 값·세션만 확인한다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MemberWebTest {

	@Autowired
	MockMvc mvc;

	@Autowired
	com.fashionmall.member.service.MemberJoinService joinService;

	/** 본인인증 화면 입력값 (휴대폰 3·4·4칸) */
	private static MockHttpServletRequestBuilder identity(MockHttpSession session, String action, String name,
			String p1, String p2, String p3, String birth) {
		return identity(session, action, name, p1, p2, p3, birth, "SKT");
	}

	private static MockHttpServletRequestBuilder identity(MockHttpSession session, String action, String name,
			String p1, String p2, String p3, String birth, String carrier) {
		return post("/join/identity").session(session).param("action", action).param("name", name)
				.param("phone1", p1).param("phone2", p2).param("phone3", p3).param("birthDate", birth)
				.param("gender", "F").param("carrier", carrier);
	}

	/** [인증번호 받기]를 누르고 화면에 보인 연습용 인증번호 */
	private String sendCode(MockHttpSession session, String p2, String p3, String birth) throws Exception {
		MvcResult r = mvc.perform(identity(session, "send", "박새봄", "010", p2, p3, birth))
				.andExpect(view().name("member/join-identity")).andExpect(model().attribute("smsSent", true))
				.andReturn();
		return (String) r.getModelAndView().getModel().get("demoCode");
	}

	/** 1단계 연습용 본인인증을 통과한 세션 */
	private MockHttpSession verified() throws Exception {
		MockHttpSession session = new MockHttpSession();
		String code = sendCode(session, "1234", "9876", "1999-03-15");
		mvc.perform(identity(session, "verify", "박새봄", "010", "1234", "9876", "1999-03-15").param("smsCode", code))
				.andExpect(redirectedUrl("/join/form"));
		assertThat(session.getAttribute("joinSms")).isNull();
		return session;
	}

	private MockHttpSession joined() throws Exception {
		MockHttpSession session = verified();
		mvc.perform(post("/join/form").session(session).param("terms", "SERVICE", "PRIVACY", "AGE_14")
				.param("memberId", "newbie01").param("password", MemberTestData.PASSWORD)
				.param("passwordConfirm", MemberTestData.PASSWORD).param("email", "newbie01@example.com")
				.param("nickname", "새봄옷장").param("styles", "MINIMAL")).andExpect(redirectedUrl("/login"));
		return session;
	}

	@Test
	void 본인인증을_안_하면_약관_단계로_갈_수_없다() throws Exception {
		mvc.perform(get("/join/form")).andExpect(redirectedUrl("/join"));
	}

	@Test
	void 만_14세_미만은_본인인증_단계에서_막힌다() throws Exception {
		MockHttpSession session = new MockHttpSession();
		String code = sendCode(session, "2222", "3333", "2020-01-01");
		mvc.perform(identity(session, "verify", "박새봄", "010", "2222", "3333", "2020-01-01").param("smsCode", code))
				.andExpect(view().name("member/join-identity"))
				.andExpect(model().attribute("error", "만 14세 미만은 가입할 수 없습니다."));
	}

	@Test
	void 휴대폰_번호는_칸마다_숫자_자릿수를_확인한다() throws Exception {
		String msg = "휴대폰 번호를 숫자로 확인해 주세요. (예: 010 / 1234 / 5678)";
		mvc.perform(identity(new MockHttpSession(), "send", "박새봄", "010", "12a4", "9876", "1999-03-15"))
				.andExpect(model().attribute("error", msg)).andExpect(model().attributeDoesNotExist("smsSent"));
		mvc.perform(identity(new MockHttpSession(), "send", "박새봄", "010", "1234", "98765", "1999-03-15"))
				.andExpect(model().attribute("error", msg));
		mvc.perform(identity(new MockHttpSession(), "send", "박새봄", "020", "1234", "9876", "1999-03-15"))
				.andExpect(model().attribute("error", msg));
	}

	@Test
	void 생년월일은_1900년부터_오늘까지만_받는다() throws Exception {
		for (String birth : new String[] { "1899-12-31", "2999-01-01", "+275760-01-01", "19990315" }) {
			mvc.perform(identity(new MockHttpSession(), "send", "박새봄", "010", "1234", "9876", birth))
					.andExpect(model().attribute("error", org.hamcrest.Matchers.startsWith("생년월일을")))
					.andExpect(model().attributeDoesNotExist("smsSent"));
		}
		mvc.perform(get("/join")).andExpect(model().attribute("birthMin", "1900-01-01"))
				.andExpect(model().attributeExists("today"));
	}

	@Test
	void 인증번호를_받으려면_통신사를_골라야_한다() throws Exception {
		mvc.perform(post("/join/identity").param("action", "send").param("name", "박새봄").param("birthDate", "1999-03-15")
				.param("gender", "F").param("phone1", "010").param("phone2", "1234").param("phone3", "9876"))
				.andExpect(model().attribute("error", "통신사를 골라 주세요."))
				.andExpect(model().attributeExists("carriers"));
		mvc.perform(identity(new MockHttpSession(), "send", "박새봄", "010", "1234", "9876", "1999-03-15", "LGT")).andExpect(model().attribute("error", "통신사를 골라 주세요."));
	}

	@Test
	void 인증번호를_받지_않거나_틀리면_다음으로_갈_수_없다() throws Exception {
		MockHttpSession session = new MockHttpSession();
		mvc.perform(identity(session, "verify", "박새봄", "010", "1234", "9876", "1999-03-15").param("smsCode", "123456"))
				.andExpect(model().attribute("error", "[인증번호 받기]를 눌러 휴대폰 인증을 해 주세요."));

		String code = sendCode(session, "1234", "9876", "1999-03-15");
		String wrong = code.equals("000000") ? "111111" : "000000";
		mvc.perform(identity(session, "verify", "박새봄", "010", "1234", "9876", "1999-03-15").param("smsCode", wrong))
				.andExpect(model().attribute("error", "인증번호가 맞지 않습니다. (1/5)"))
				.andExpect(model().attribute("smsSent", true));
		assertThat(session.getAttribute("joinIdentity")).isNull();
	}

	@Test
	void 인증번호는_받은_사람_정보가_그대로일_때만_쓸_수_있고_5번_틀리면_다시_받는다() throws Exception {
		MockHttpSession session = new MockHttpSession();
		String code = sendCode(session, "1234", "9876", "1999-03-15");
		String changed = "인증번호를 받은 뒤 입력 정보가 바뀌었습니다. 인증번호를 다시 받아 주세요.";
		mvc.perform(identity(session, "verify", "박새봄", "010", "5555", "9876", "1999-03-15").param("smsCode", code))
				.andExpect(model().attribute("error", changed));
		mvc.perform(identity(session, "verify", "김새봄", "010", "1234", "9876", "1999-03-15").param("smsCode", code))
				.andExpect(model().attribute("error", changed));
		mvc.perform(identity(session, "verify", "박새봄", "010", "1234", "9876", "1999-03-15", "KT")
				.param("smsCode", code)).andExpect(model().attribute("error", changed));

		String wrong = code.equals("000000") ? "111111" : "000000";
		for (int i = 1; i < 5; i++) {
			mvc.perform(identity(session, "verify", "박새봄", "010", "1234", "9876", "1999-03-15").param("smsCode", wrong));
		}
		mvc.perform(identity(session, "verify", "박새봄", "010", "1234", "9876", "1999-03-15").param("smsCode", wrong))
				.andExpect(model().attribute("error", "인증번호를 5번 틀렸습니다. 인증번호를 다시 받아 주세요."))
				.andExpect(model().attributeDoesNotExist("smsSent"));
		// 틀린 뒤에는 맞는 번호를 넣어도 다시 받아야 한다
		mvc.perform(identity(session, "verify", "박새봄", "010", "1234", "9876", "1999-03-15").param("smsCode", code))
				.andExpect(model().attribute("error", "[인증번호 받기]를 눌러 휴대폰 인증을 해 주세요."));
	}

	@Test
	void 가입_화면에는_본인인증_결과가_가려져_보인다() throws Exception {
		mvc.perform(get("/join/form").session(verified())).andExpect(view().name("member/join"))
				.andExpect(model().attribute("idPhone", "010-****-9876")).andExpect(model().attribute("step", 2));
	}

	@Test
	void 비밀번호_오류는_정보_입력_단계를_열고_입력값을_되돌려준다() throws Exception {
		mvc.perform(post("/join/form").session(verified()).param("terms", "SERVICE", "PRIVACY", "AGE_14")
				.param("memberId", "newbie01").param("password", "short").param("passwordConfirm", "short")
				.param("email", "newbie01@example.com").param("nickname", "새봄옷장"))
				.andExpect(view().name("member/join")).andExpect(model().attribute("step", 3))
				.andExpect(model().attributeExists("errors"))
				.andExpect(model().attribute("form", org.hamcrest.Matchers.hasProperty("memberId", org.hamcrest.Matchers.is("newbie01"))));
	}

	@Test
	void 비밀번호_확인이_다르면_가입되지_않고_정보_입력_단계를_연다() throws Exception {
		mvc.perform(post("/join/form").session(verified()).param("terms", "SERVICE", "PRIVACY", "AGE_14")
				.param("memberId", "newbie01").param("password", MemberTestData.PASSWORD)
				.param("passwordConfirm", MemberTestData.PASSWORD + "x").param("email", "newbie01@example.com")
				.param("nickname", "새봄옷장"))
				.andExpect(view().name("member/join")).andExpect(model().attribute("step", 3))
				.andExpect(model().attribute("errors", org.hamcrest.Matchers.hasEntry("passwordConfirm", "비밀번호가 서로 다릅니다.")));
		mvc.perform(post("/join/form").session(verified()).param("terms", "SERVICE", "PRIVACY", "AGE_14")
				.param("memberId", "newbie01").param("password", MemberTestData.PASSWORD)
				.param("email", "newbie01@example.com").param("nickname", "새봄옷장"))
				.andExpect(model().attribute("step", 3));
		assertThat(joinService.checkMemberId("newbie01").available()).isTrue();
	}

	@Test
	void 스타일을_4개_고르면_가입되지_않고_취향_단계를_연다() throws Exception {
		mvc.perform(post("/join/form").session(verified()).param("terms", "SERVICE", "PRIVACY", "AGE_14")
				.param("memberId", "newbie01").param("password", MemberTestData.PASSWORD)
				.param("passwordConfirm", MemberTestData.PASSWORD).param("email", "newbie01@example.com")
				.param("nickname", "새봄옷장").param("styles", "MINIMAL", "CASUAL", "CLASSIC", "STREET"))
				.andExpect(view().name("member/join")).andExpect(model().attribute("step", 4))
				.andExpect(model().attribute("maxStyles", 3))
				.andExpect(model().attribute("errors", org.hamcrest.Matchers.hasEntry("style", "스타일은 최대 3개까지 고를 수 있습니다.")));
	}

	@Test
	void 필수_약관을_빠뜨리면_약관_단계를_연다() throws Exception {
		mvc.perform(post("/join/form").session(verified()).param("terms", "SERVICE").param("memberId", "newbie01")
				.param("password", MemberTestData.PASSWORD).param("passwordConfirm", MemberTestData.PASSWORD)
				.param("email", "newbie01@example.com").param("nickname", "새봄옷장"))
				.andExpect(model().attribute("step", 2));
	}

	@Test
	void 가입하면_로그인_화면으로_가고_본인인증_결과는_세션에서_지운다() throws Exception {
		MockHttpSession session = verified();
		mvc.perform(post("/join/form").session(session).param("terms", "SERVICE", "PRIVACY", "AGE_14")
				.param("memberId", "newbie01").param("password", MemberTestData.PASSWORD)
				.param("passwordConfirm", MemberTestData.PASSWORD).param("email", "newbie01@example.com")
				.param("nickname", "새봄옷장")).andExpect(redirectedUrl("/login"))
				.andExpect(flash().attribute("memberId", "newbie01"));
		assertThat(session.getAttribute("joinIdentity")).isNull();
	}

	@Test
	void 이메일은_아이디_칸과_도메인_칸을_합쳐_가입하고_오류면_두_칸을_되돌린다() throws Exception {
		// 도메인 칸이 비면 형식 오류, 입력값은 칸 그대로 되돌림
		mvc.perform(post("/join/form").session(verified()).param("terms", "SERVICE", "PRIVACY", "AGE_14")
				.param("memberId", "newbie01").param("password", MemberTestData.PASSWORD)
				.param("passwordConfirm", MemberTestData.PASSWORD).param("emailLocal", "newbie01")
				.param("emailDomain", "").param("nickname", "새봄옷장"))
				.andExpect(model().attribute("step", 3))
				.andExpect(model().attribute("errors", org.hamcrest.Matchers.hasEntry("email", "이메일 주소를 확인해 주세요.")))
				.andExpect(model().attribute("form", org.hamcrest.Matchers.hasProperty("emailLocal", org.hamcrest.Matchers.is("newbie01"))));

		mvc.perform(post("/join/form").session(verified()).param("terms", "SERVICE", "PRIVACY", "AGE_14")
				.param("memberId", "newbie01").param("password", MemberTestData.PASSWORD)
				.param("passwordConfirm", MemberTestData.PASSWORD).param("emailLocal", " newbie01 ")
				.param("emailDomain", "example.com").param("nickname", "새봄옷장"))
				.andExpect(redirectedUrl("/login"));
		assertThat(joinService.checkEmail("newbie01@example.com").message()).isEqualTo("이미 가입된 이메일입니다.");
	}

	@Test
	void 중복_확인() throws Exception {
		mvc.perform(get("/join/check").session(verified()).param("field", "memberId").param("value", "jiwoo01"))
				.andExpect(content().string("N\t이미 사용 중인 아이디입니다."));
		mvc.perform(get("/join/check").param("field", "memberId").param("value", "newbie01"))
				.andExpect(content().string("N\t본인인증을 먼저 해 주세요."));
	}

	@Test
	void 로그인하면_세션에_회원이_들어가고_로그아웃하면_빠진다() throws Exception {
		joined();
		MockHttpSession session = new MockHttpSession();
		mvc.perform(post("/login").session(session).param("memberId", "newbie01").param("password", MemberTestData.PASSWORD)
				.param("redirect", "/cart")).andExpect(redirectedUrl("/cart"))
				.andExpect(request().sessionAttribute(LoginMember.SESSION_KEY,
						org.hamcrest.Matchers.hasProperty("nickname", org.hamcrest.Matchers.is("새봄옷장"))));

		mvc.perform(post("/logout").session(session)).andExpect(redirectedUrl("/"));
		assertThat(session.isInvalid()).isTrue();
	}

	@Test
	void 로그인_후_다른_사이트로는_보내지_않는다() throws Exception {
		joined();
		mvc.perform(post("/login").param("memberId", "newbie01").param("password", MemberTestData.PASSWORD)
				.param("redirect", "//evil.com")).andExpect(redirectedUrl("/"));
	}

	@Test
	void 틀린_비밀번호와_없는_아이디는_같은_문장() throws Exception {
		joined();
		mvc.perform(post("/login").param("memberId", "newbie01").param("password", "wrong!1234"))
				.andExpect(model().attribute("error", "아이디 또는 비밀번호가 맞지 않습니다."));
		mvc.perform(post("/login").param("memberId", "nobody99").param("password", "wrong!1234"))
				.andExpect(model().attribute("error", "아이디 또는 비밀번호가 맞지 않습니다."));
	}

}
