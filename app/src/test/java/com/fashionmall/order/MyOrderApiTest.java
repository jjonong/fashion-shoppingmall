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
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.TestSessions;
import com.fashionmall.member.web.LoginMember;
import com.fashionmall.member.web.LoginSession;

/** 마이페이지 주문 API: 로그인 회원 본인 주문만, 주문 번호는 보여도 결제 키·암호문은 보내지 않음 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MyOrderApiTest {

	@Autowired
	MockMvc mvc;
	@Autowired
	LoginSession loginSession;

	private MockHttpSession as(String memberId) {
		MockHttpSession s = new MockHttpSession();
		TestSessions.login(loginSession, s, new LoginMember(memberId, memberId, "GREEN"));
		return s;
	}

	@Test
	void 로그인_회원_본인만() throws Exception {
		mvc.perform(get("/api/my/orders")).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/my/orders/20261120000001").session(as("hyunwoo88"))).andExpect(status().isNotFound());
		mvc.perform(post("/api/my/orders/20261120000001/items/1/confirm").session(as("hyunwoo88"))
				.contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isNotFound());
	}

	@Test
	void 주문_내역과_상세와_구매_확정() throws Exception {
		MockHttpSession s = as("doha90");
		mvc.perform(get("/api/my/orders").param("period", "3").param("status", "ALL").session(s)).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.total").value(3))
				.andExpect(jsonPath("$.data.orders[0].items[0].canConfirm").value(true))
				.andExpect(jsonPath("$.data.summary.gradeName").isString())
				.andExpect(jsonPath("$.photoCredits").isArray());
		mvc.perform(get("/api/my/orders").param("period", "abc").param("page", "x").session(s)).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.period").value(3));
		mvc.perform(get("/api/my/orders/20261117000001").session(s)).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.groups[0].shipments[0].carrierName").isString())
				.andExpect(jsonPath("$.data.ledger[0].amount").value(398000));
		mvc.perform(post("/api/my/orders/20261117000001/items/1/confirm").session(s).contentType(MediaType.APPLICATION_JSON).content("{}"))
				.andExpect(status().isOk()).andExpect(jsonPath("$.earnPoint").isNumber());
		mvc.perform(post("/api/my/orders/20261117000001/items/1/confirm").session(s).contentType(MediaType.APPLICATION_JSON).content("{}"))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").isString());
	}
}
