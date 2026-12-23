package com.fashionmall.delivery;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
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

import com.fashionmall.TestSessions;
import com.fashionmall.member.web.LoginMember;
import com.fashionmall.member.web.LoginSession;

/** 반품·교환 API: 로그인 회원 본인 주문만, 암호문(연락처·계좌)은 보내지 않음 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ClaimApiTest {

	@Autowired
	MockMvc mvc;
	@Autowired
	LoginSession loginSession;

	@Autowired
	JdbcTemplate jdbc;

	private MockHttpSession as(String memberId) {
		MockHttpSession s = new MockHttpSession();
		TestSessions.login(loginSession, s, new LoginMember(memberId, memberId, "GREEN"));
		return s;
	}

	@Test
	void 로그인_회원_본인만() throws Exception {
		mvc.perform(get("/api/my/claims")).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/my/claims/form").param("order", "20261117000001").param("item", "1").session(as("hyunwoo88")))
				.andExpect(status().isNotFound());
		mvc.perform(post("/api/my/claims/20261125000001/1/withdraw").session(as("hyunwoo88")).contentType(MediaType.APPLICATION_JSON)
				.content("{}")).andExpect(status().isNotFound());
	}

	@Test
	void 신청_화면_신청_내역_철회() throws Exception {
		jdbc.update("UPDATE delivery_shipment SET delivered_at = NOW() - INTERVAL 1 DAY WHERE order_no = '20261117000001'");
		MockHttpSession s = as("doha90");
		mvc.perform(get("/api/my/claims/form").param("order", "20261117000001").param("item", "1").session(s)).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.item.claimable").value(1)).andExpect(jsonPath("$.data.exchangeOptions.length()").value(5))
				.andExpect(jsonPath("$.data.toss.clientKey").isString())
				.andExpect(content().string(not(containsString("PhoneEnc"))));
		mvc.perform(post("/api/my/claims").session(s).contentType(MediaType.APPLICATION_JSON).content("""
				{"orderNo":"20261117000001","itemNo":1,"claimType":"RETURN","quantity":1,"reasonType":"SIZE","pickupMethod":"PICKUP"}"""))
				.andExpect(status().isOk()).andExpect(jsonPath("$.claimNo").value(1));
		mvc.perform(post("/api/my/claims").session(s).contentType(MediaType.APPLICATION_JSON).content("""
				{"orderNo":"20261117000001","itemNo":1,"claimType":"RETURN","quantity":1,"reasonType":"SIZE"}"""))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").isString());
		mvc.perform(get("/api/my/claims").session(s)).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.claims[0].statusText").value("신청"))
				.andExpect(jsonPath("$.data.claims[0].canWithdraw").value(true));
		mvc.perform(post("/api/my/claims/20261117000001/1/withdraw").session(s).contentType(MediaType.APPLICATION_JSON).content("{}"))
				.andExpect(status().isOk()).andExpect(jsonPath("$.refunded").value(0));

		// 다른 회원의 신청 내역에는 기초 데이터의 반품 완료와 취소 신청
		mvc.perform(get("/api/my/claims").session(as("minseo22"))).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.claims[0].statusText").value("완료"))
				.andExpect(jsonPath("$.data.claims[0].steps.length()").value(4))
				.andExpect(content().string(not(containsString("accountNo"))));
		mvc.perform(get("/api/my/claims").session(as("jiwoo01"))).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.cancels[0].statusText").value("취소 완료"));
	}
}
