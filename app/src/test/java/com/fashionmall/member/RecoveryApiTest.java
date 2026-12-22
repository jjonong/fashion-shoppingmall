package com.fashionmall.member;

import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 비회원 주문 조회 · 아이디 찾기 · 비밀번호 재설정 API */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RecoveryApiTest {

	@Autowired
	MockMvc mvc;

	private static final String GUEST_ORDER = "20261128000001"; // 기초 데이터 비회원 주문, 비밀번호 guest1234!

	private String json(Object... kv) {
		StringBuilder sb = new StringBuilder("{");
		for (int i = 0; i < kv.length; i += 2) {
			sb.append(i == 0 ? "" : ",").append('"').append(kv[i]).append("\":\"").append(kv[i + 1]).append('"');
		}
		return sb.append('}').toString();
	}

	@Test
	void 비회원_주문_조회() throws Exception {
		MockHttpSession s = new MockHttpSession();
		mvc.perform(get("/api/guest/orders/" + GUEST_ORDER).session(s)).andExpect(status().isForbidden());
		mvc.perform(post("/api/guest/orders/lookup").session(s).contentType(MediaType.APPLICATION_JSON).content(json("orderNo", GUEST_ORDER, "password", "wrong")))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("주문 번호 또는 주문 비밀번호가 맞지 않습니다. (1/5)"));
		// 회원 주문은 이 방법으로 못 봄
		mvc.perform(post("/api/guest/orders/lookup").session(s).contentType(MediaType.APPLICATION_JSON).content(json("orderNo", "20261104000002", "password", "guest1234!")))
				.andExpect(status().isBadRequest());
		mvc.perform(post("/api/guest/orders/lookup").session(s).contentType(MediaType.APPLICATION_JSON).content(json("orderNo", GUEST_ORDER, "password", "guest1234!")))
				.andExpect(status().isOk()).andExpect(jsonPath("$.orderNo").value(GUEST_ORDER));
		mvc.perform(get("/api/guest/orders/" + GUEST_ORDER).session(s)).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.orderNo").value(GUEST_ORDER))
				.andExpect(jsonPath("$.data.summary").doesNotExist());
	}

	@Test
	void 다섯_번_틀리면_막음() throws Exception {
		MockHttpSession s = new MockHttpSession();
		for (int i = 0; i < 5; i++) {
			mvc.perform(post("/api/guest/orders/lookup").session(s).contentType(MediaType.APPLICATION_JSON).content(json("orderNo", GUEST_ORDER, "password", "x")));
		}
		mvc.perform(post("/api/guest/orders/lookup").session(s).contentType(MediaType.APPLICATION_JSON).content(json("orderNo", GUEST_ORDER, "password", "guest1234!")))
				.andExpect(status().isTooManyRequests());
	}

	@Test
	void 아이디_찾기는_인증번호가_맞아야() throws Exception {
		MockHttpSession s = new MockHttpSession();
		String body = json("name", "홍길동", "birthDate", "1990-01-01", "gender", "M", "carrier", "SKT", "phone1", "010", "phone2", "1234", "phone3", "5678");
		mvc.perform(post("/api/find/id").session(s).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
		String sent = mvc.perform(post("/api/find/identity/send").session(s).contentType(MediaType.APPLICATION_JSON).content(body))
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		String code = JsonMapper.builder().build().readTree(sent).get("demoCode").asString();
		mvc.perform(post("/api/find/id").session(s).contentType(MediaType.APPLICATION_JSON).content(body.replace("}", ",\"smsCode\":\"" + code + "\"}")))
				.andExpect(status().isNotFound()).andExpect(jsonPath("$.message").value("본인인증한 정보로 가입한 회원이 없습니다."));
	}

	@Test
	void 재설정_링크() throws Exception {
		// 틀려도 같은 문장 (회원인지 알 수 없게), 연습용 링크만 없음
		String same = "입력한 아이디와 가입 이메일이 맞으면 비밀번호 재설정 링크를 메일로 보냈습니다.";
		mvc.perform(post("/api/password/reset/request").contentType(MediaType.APPLICATION_JSON).content(json("memberId", "jiwoo01", "email", "nope@example.com")))
				.andExpect(status().isOk()).andExpect(jsonPath("$.message").value(same)).andExpect(jsonPath("$.demoLink").doesNotExist());
		mvc.perform(post("/api/password/reset/request").contentType(MediaType.APPLICATION_JSON).content(json("memberId", "nobody99", "email", "nope@example.com")))
				.andExpect(status().isOk()).andExpect(jsonPath("$.message").value(same));
		String res = mvc.perform(post("/api/password/reset/request").contentType(MediaType.APPLICATION_JSON)
				.content(json("memberId", "jiwoo01", "email", "jiwoo01@example.com")))
				.andExpect(status().isOk()).andExpect(jsonPath("$.message").value(same)).andExpect(jsonPath("$.demoLink", startsWith("/password/reset?token=")))
				.andReturn().getResponse().getContentAsString();
		JsonNode n = JsonMapper.builder().build().readTree(res);
		String token = n.get("demoLink").asString().substring("/password/reset?token=".length());
		mvc.perform(get("/api/password/reset").param("token", token)).andExpect(jsonPath("$.memberId").value("jiwoo01"));
		mvc.perform(post("/api/password/reset").contentType(MediaType.APPLICATION_JSON).content(json("token", token, "password", "Reset!2026", "passwordConfirm", "Reset!2026")))
				.andExpect(status().isOk()).andExpect(jsonPath("$.memberId").value("jiwoo01"));
		mvc.perform(post("/api/password/reset").contentType(MediaType.APPLICATION_JSON).content(json("token", token, "password", "Reset!2027", "passwordConfirm", "Reset!2027")))
				.andExpect(status().isBadRequest());
	}

}
