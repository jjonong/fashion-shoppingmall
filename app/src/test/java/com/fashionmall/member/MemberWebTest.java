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

	/** 1단계 연습용 본인인증을 통과한 세션 */
	private MockHttpSession verified() throws Exception {
		MockHttpSession session = new MockHttpSession();
		mvc.perform(post("/join/identity").session(session).param("name", "박새봄").param("phone", "010-1234-9876")
				.param("birthDate", "1999-03-15").param("gender", "F")).andExpect(redirectedUrl("/join/form"));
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
		mvc.perform(post("/join/identity").param("name", "어린이").param("phone", "010-2222-3333")
				.param("birthDate", "2020-01-01").param("gender", "M"))
				.andExpect(view().name("member/join-identity"))
				.andExpect(model().attribute("error", "만 14세 미만은 가입할 수 없습니다."));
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
