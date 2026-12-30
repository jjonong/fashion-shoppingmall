package com.fashionmall.order;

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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.TestSessions;
import com.fashionmall.member.web.LoginMember;
import com.fashionmall.member.web.LoginSession;

/** 장바구니 API: 로그인 회원만, JSON 본문만, 오류는 문장과 상태 코드 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CartApiTest {

	@Autowired
	MockMvc mvc;
	@Autowired
	LoginSession loginSession;

	private MockHttpSession loggedIn(String memberId) {
		MockHttpSession session = new MockHttpSession();
		TestSessions.login(loginSession, session, new LoginMember(memberId, memberId, "GREEN"));
		return session;
	}

	private static MockHttpServletRequestBuilder json(String url, MockHttpSession s, String body) {
		MockHttpServletRequestBuilder b = post(url).contentType(MediaType.APPLICATION_JSON).content(body);
		return s == null ? b : b.session(s);
	}

	@Test
	void 로그인_회원만() throws Exception {
		mvc.perform(get("/api/cart")).andExpect(status().isUnauthorized());
		mvc.perform(json("/api/cart", null, "{\"lines\":[{\"productCode\":\"1000123\",\"optionNo\":1,\"quantity\":1}]}"))
				.andExpect(status().isUnauthorized());
		mvc.perform(post("/api/cart").session(loggedIn("hyunwoo88")).contentType(MediaType.TEXT_PLAIN)
				.content("{\"lines\":[]}")).andExpect(status().isUnsupportedMediaType());
		mvc.perform(get("/api/me")).andExpect(jsonPath("$.cartCount").value(0));
	}

	@Test
	void 담고_보고_고치고_지운다() throws Exception {
		MockHttpSession s = loggedIn("hyunwoo88");
		mvc.perform(json("/api/cart", s, "{\"lines\":[{\"productCode\":\"1000501\",\"optionNo\":1,\"quantity\":1},"
				+ "{\"productCode\":\"1000124\",\"optionNo\":1,\"quantity\":1}]}"))
				.andExpect(status().isOk()).andExpect(jsonPath("$.cartCount").value(2));
		mvc.perform(get("/api/me").session(s)).andExpect(jsonPath("$.cartCount").value(2));

		mvc.perform(get("/api/cart").session(s)).andExpect(jsonPath("$.data.lineCount").value(2))
				.andExpect(jsonPath("$.data.payAmount").value(239000 + 99000 + 3000))
				.andExpect(jsonPath("$.data.groups[0].lines[0].key").isString())
				.andExpect(jsonPath("$.data.groups[0].lines[0].status").value("ON_SALE"))
				.andExpect(jsonPath("$.photoCredits").isArray());
		mvc.perform(get("/api/cart").session(s).param("off", "1000501-1"))
				.andExpect(jsonPath("$.data.payAmount").value(99000));

		mvc.perform(json("/api/cart/lines/1000501-1/quantity", s, "{\"quantity\":2,\"off\":[]}")).andExpect(status().isOk())
				.andExpect(jsonPath("$.shippingFee").value(0));
		mvc.perform(json("/api/cart/lines/1000501-1/quantity", s, "{\"quantity\":9,\"off\":[]}"))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("재고가 6개")));
		mvc.perform(json("/api/cart/lines/1000501-1/option", s, "{\"optionNo\":2,\"off\":[]}")).andExpect(status().isOk())
				.andExpect(jsonPath("$.lineCount").value(2));
		mvc.perform(json("/api/cart/lines/1000501-1/quantity", s, "{\"quantity\":1}")).andExpect(status().isNotFound());
		mvc.perform(json("/api/cart/lines/abc/quantity", s, "{\"quantity\":1}")).andExpect(status().isNotFound());

		mvc.perform(json("/api/cart/remove", s, "{\"keys\":[\"1000501-2\"],\"off\":[]}")).andExpect(status().isOk())
				.andExpect(jsonPath("$.lineCount").value(1));
	}

	@Test
	void 담을_수_없으면_400과_문장() throws Exception {
		mvc.perform(json("/api/cart", loggedIn("hyunwoo88"), "{\"lines\":[{\"productCode\":\"1000202\",\"optionNo\":3,\"quantity\":1}]}"))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("품절")));
	}
}
