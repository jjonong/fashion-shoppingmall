package com.fashionmall.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.lessThanOrEqualTo;
import static org.hamcrest.Matchers.everyItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.json.JsonMapper;

/** 쇼핑 도우미 API: 연습용 응답으로 대화·상품 카드·횟수 제한 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@TestPropertySource(properties = { "fashionmall.rate.enabled=true", "fashionmall.rate.chat=100/10", "fashionmall.rate.chat-day=4/1440" })
class ChatApiTest {

	@Autowired
	MockMvc mvc;
	@Autowired
	JsonMapper json;

	private ResultActions ask(MockHttpSession s, String ip, String q, String productCode) throws Exception {
		return mvc.perform(post("/api/chat").session(s).with(r -> {
			r.setRemoteAddr(ip);
			return r;
		}).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(productCode == null ? Map.of("question", q) : Map.of("question", q, "productCode", productCode))));
	}

	@Test
	void 조건에_맞는_상품을_카드로_주고_대화는_세션에_남음() throws Exception {
		MockHttpSession s = new MockHttpSession();
		ask(s, "10.0.0.1", "코트 40만원 이하로 추천해 줘", null).andExpect(status().isOk())
				.andExpect(header().string("Cache-Control", "no-store"))
				.andExpect(jsonPath("$.answer", containsString("40만 원 이하")))
				.andExpect(jsonPath("$.products[0].productName").exists())
				.andExpect(jsonPath("$.products[*].salePrice", everyItem(lessThanOrEqualTo(400_000))))
				.andExpect(jsonPath("$.products.length()", lessThanOrEqualTo(4)));
		mvc.perform(get("/api/chat").session(s)).andExpect(jsonPath("$.enabled").value(true)).andExpect(jsonPath("$.demo").value(true))
				.andExpect(jsonPath("$.turns.length()").value(1)).andExpect(jsonPath("$.turns[0].products[0].productCode").exists());
		mvc.perform(post("/api/chat/clear").session(s)).andExpect(status().isOk());
		mvc.perform(get("/api/chat").session(s)).andExpect(jsonPath("$.turns.length()").value(0));
	}

	@Test
	void 이용_안내와_보고_있는_상품의_사이즈() throws Exception {
		MockHttpSession s = new MockHttpSession();
		ask(s, "10.0.0.2", "반품은 언제까지 돼요?", null).andExpect(jsonPath("$.answer", containsString("7일"))).andExpect(jsonPath("$.answer", containsString("90일")));
		ask(s, "10.0.0.2", "이거 사이즈 어때요?", "1000123").andExpect(jsonPath("$.answer", containsString("울 캐시미어 핸드메이드 코트")));
	}

	@Test
	void 빈_질문과_긴_질문은_400이고_개인정보는_가림() throws Exception {
		MockHttpSession s = new MockHttpSession();
		ask(s, "10.0.0.3", "  ", null).andExpect(status().isBadRequest());
		ask(s, "10.0.0.3", "가".repeat(301), null).andExpect(status().isBadRequest());
		ask(s, "10.0.0.3", "010-1234-5678 a.b@test.com 20261128000001 키 163 1000123 코트", null).andExpect(status().isOk())
				.andExpect(jsonPath("$.question").value("(번호) (이메일) (번호) 키 163 1000123 코트"));
	}

	@Test
	void 하루_횟수를_넘으면_429() throws Exception {
		MockHttpSession s = new MockHttpSession();
		for (int i = 0; i < 4; i++) {
			ask(s, "10.0.0.4", "니트", null).andExpect(status().isOk());
		}
		ask(new MockHttpSession(), "10.0.0.4", "니트", null).andExpect(status().isTooManyRequests()).andExpect(jsonPath("$.message", containsString("하루")));
		ask(new MockHttpSession(), "10.0.0.5", "니트", null).andExpect(status().isOk());
		assertThat(s.getAttribute("chatTurns")).asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.LIST).hasSize(4);
	}
}
