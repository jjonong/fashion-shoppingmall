package com.fashionmall.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.TestSessions;
import com.fashionmall.member.service.MemberJoinService;
import com.fashionmall.member.web.LoginMember;
import com.fashionmall.member.web.LoginSession;

import tools.jackson.databind.json.JsonMapper;

/** 회원 정보 API: 로그인 회원 본인, 이메일·휴대폰은 연습용 인증을 거친 값만, 탈퇴하면 세션을 끊음 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MyInfoApiTest {

	static final JsonMapper JSON = JsonMapper.builder().build();

	@Autowired
	MockMvc mvc;
	@Autowired
	LoginSession loginSession;
	@Autowired
	MemberJoinService joinService;
	@Autowired
	org.springframework.jdbc.core.JdbcTemplate jdbc;

	MockHttpSession session;

	@BeforeEach
	void 가입() {
		joinService.join(MemberTestData.join());
		session = new MockHttpSession();
		TestSessions.login(loginSession, session, new LoginMember("newbie01", "새봄옷장", "GREEN"));
	}

	private ResultActions post(String url, Object body) throws Exception {
		return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(url).session(session)
				.contentType(MediaType.APPLICATION_JSON).content(JSON.writeValueAsString(body)));
	}

	@Test
	void 로그인_회원만_보고_닉네임을_바꾸면_머리말_닉네임도() throws Exception {
		mvc.perform(get("/api/my/info")).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/my/info").session(session)).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.account.memberId").value("newbie01")).andExpect(jsonPath("$.data.account.phone").value("010-****-9876"));
		mvc.perform(get("/api/my/info/nickname/check").param("value", "새봄옷장").session(session)).andExpect(jsonPath("$.available").value(false));
		post("/api/my/info/nickname", Map.of("nickname", "봄날옷장")).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.account.nickname").value("봄날옷장"));
		mvc.perform(get("/api/me").session(session)).andExpect(jsonPath("$.member.nickname").value("봄날옷장"));
		post("/api/my/info/nickname", Map.of("nickname", "여름옷장")).andExpect(status().isBadRequest());
	}

	@Test
	void 이메일은_인증번호를_맞혀야_바뀐다() throws Exception {
		post("/api/my/info/email", Map.of("email", "spring@example.com", "code", "123456")).andExpect(status().isBadRequest());
		String body = post("/api/my/info/email/send", Map.of("email", "spring@example.com")).andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		String code = JSON.readTree(body).get("demoCode").asString();
		post("/api/my/info/email", Map.of("email", "other@example.com", "code", code)).andExpect(jsonPath("$.message").value(
				"인증번호를 받은 뒤 이메일이 바뀌었습니다. 인증번호를 다시 받아 주세요."));
		post("/api/my/info/email", Map.of("email", "spring@example.com", "code", code)).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.account.email").value("spring@example.com"));
	}

	@Test
	void 휴대폰은_가입한_본인으로_다시_인증해야_바뀐다() throws Exception {
		Map<String, String> other = Map.of("name", "김다른", "phone1", "010", "phone2", "5555", "phone3", "6666", "birthDate", "1999-03-15",
				"gender", "F", "carrier", "KT");
		String code = JSON.readTree(post("/api/my/info/phone/send", other).andReturn().getResponse().getContentAsString()).get("demoCode").asString();
		Map<String, String> otherWithCode = new java.util.HashMap<>(other);
		otherWithCode.put("smsCode", code);
		post("/api/my/info/phone", otherWithCode).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message",
				org.hamcrest.Matchers.startsWith("가입한 본인 정보")));

		Map<String, String> me = new java.util.HashMap<>(other);
		me.put("name", "박새봄");
		String code2 = JSON.readTree(post("/api/my/info/phone/send", me).andReturn().getResponse().getContentAsString()).get("demoCode").asString();
		me.put("smsCode", code2);
		post("/api/my/info/phone", me).andExpect(status().isOk()).andExpect(jsonPath("$.data.account.phone").value("010-****-6666"));
		assertThat(session.getAttribute("mySms")).isNull();
	}

	@Test
	void 소셜_연동한_계정으로_로그인하고_탈퇴하면_세션이_끊긴다() throws Exception {
		post("/api/my/info/social/GOOGLE", Map.of("account", "spring@gmail.com")).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.socials[2].linked").value(true));
		mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/login/social").contentType(MediaType.APPLICATION_JSON)
				.content("{\"provider\":\"GOOGLE\",\"account\":\"spring@gmail.com\"}"))
				.andExpect(status().isOk()).andExpect(jsonPath("$.member.memberId").value("newbie01"));
		mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/login/social").contentType(MediaType.APPLICATION_JSON)
				.content("{\"provider\":\"KAKAO\",\"account\":\"spring@gmail.com\"}"))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", org.hamcrest.Matchers.containsString("연동된 회원이 없습니다")));

		post("/api/my/info/withdraw", Map.of("password", MemberTestData.PASSWORD, "reasonType", "LOW_USAGE")).andExpect(status().isOk());
		assertThat(session.isInvalid()).isTrue();
	}

	@Test
	void 비밀번호를_바꾸면_이_브라우저만_남고_정지하면_모두_끝난다() throws Exception {
		MockHttpSession other = new MockHttpSession();
		TestSessions.login(loginSession, other, new LoginMember("newbie01", "새봄옷장", "GREEN"));
		mvc.perform(get("/api/my/info").session(other)).andExpect(status().isOk());

		post("/api/my/info/password", Map.of("current", "fashion!2026", "password", "Changed!2027", "passwordConfirm", "Changed!2027")).andExpect(status().isOk());
		mvc.perform(get("/api/my/info").session(session)).andExpect(status().isOk());
		mvc.perform(get("/api/my/info").session(other)).andExpect(status().isUnauthorized());
		assertThat(other.isInvalid()).isTrue();

		jdbc.update("UPDATE member_account SET status = 'SUSPENDED' WHERE member_id = 'newbie01'");
		mvc.perform(get("/api/me").session(session)).andExpect(status().isOk()).andExpect(jsonPath("$.member").doesNotExist());
	}
}
