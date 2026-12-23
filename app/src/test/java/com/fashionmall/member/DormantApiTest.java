package com.fashionmall.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.member.service.MemberJoinService;

import tools.jackson.databind.json.JsonMapper;

/** 휴면 계정 로그인 → 해제 링크 → 해제 → 로그인 (API) */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class DormantApiTest {

	@Autowired
	MockMvc mvc;
	@Autowired
	MemberJoinService joinService;
	@Autowired
	JdbcTemplate jdbc;

	private org.springframework.test.web.servlet.ResultActions send(MockHttpSession s, String path, String body) throws Exception {
		return mvc.perform(post(path).session(s).contentType(MediaType.APPLICATION_JSON).content(body));
	}

	private static String login(String password) {
		return "{\"memberId\":\"newbie01\",\"password\":\"" + password + "\"}";
	}

	@Test
	void 비밀번호를_맞힌_휴면_회원만_링크를_받아_해제하고_로그인한다() throws Exception {
		joinService.join(MemberTestData.join());
		jdbc.update("UPDATE member_account SET status = 'DORMANT' WHERE member_id = 'newbie01'");
		MockHttpSession s = new MockHttpSession();

		// 틀린 비밀번호로는 휴면인지도 알 수 없고 링크도 못 받음
		send(s, "/api/login", login("wrong!2026")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").doesNotExist());
		send(s, "/api/dormant/request", "{}").andExpect(status().isBadRequest());

		send(s, "/api/login", login(MemberTestData.PASSWORD)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("dormant"));
		mvc.perform(get("/api/me").session(s)).andExpect(jsonPath("$.member").doesNotExist());
		String sent = send(s, "/api/dormant/request", "{}").andExpect(status().isOk())
				.andExpect(header().string("Cache-Control", "no-store"))
				.andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.startsWith("ne******@example.com")))
				.andReturn().getResponse().getContentAsString();
		String link = JsonMapper.builder().build().readTree(sent).get("demoLink").asString();
		assertThat(link).startsWith("/dormant?token=");
		String token = link.substring(link.indexOf('=') + 1);

		mvc.perform(get("/api/dormant").param("token", token)).andExpect(status().isOk()).andExpect(jsonPath("$.memberId").value("newbie01"));
		mvc.perform(get("/api/dormant").param("token", "x")).andExpect(status().isBadRequest());
		send(new MockHttpSession(), "/api/dormant/release", "{\"token\":\"" + token + "\"}").andExpect(status().isOk());
		send(s, "/api/login", login(MemberTestData.PASSWORD)).andExpect(status().isOk()).andExpect(jsonPath("$.member.memberId").value("newbie01"));

		// 로그인해 있는 동안 등급이 바뀌면 머리말 등급도
		jdbc.update("UPDATE member_account SET grade_code = 'GOLD' WHERE member_id = 'newbie01'");
		mvc.perform(get("/api/me").session(s)).andExpect(jsonPath("$.member.gradeCode").value("GOLD"));
	}
}
