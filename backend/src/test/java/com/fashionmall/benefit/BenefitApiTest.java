package com.fashionmall.benefit;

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
import com.fashionmall.member.service.MemberJoinService;
import com.fashionmall.member.web.LoginMember;
import com.fashionmall.member.web.LoginSession;

/** 혜택 API: 로그인 회원만, 실패는 400 문장 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class BenefitApiTest {

	@Autowired
	MockMvc mvc;
	@Autowired
	LoginSession loginSession;
	@Autowired
	MemberJoinService joinService;

	@Test
	void 비로그인은_401() throws Exception {
		mvc.perform(get("/api/my/benefit")).andExpect(status().isUnauthorized());
		mvc.perform(post("/api/coupons/CP2026120004/download")).andExpect(status().isUnauthorized());
		mvc.perform(post("/api/brands/atelier-noon/like").contentType(MediaType.APPLICATION_JSON).content("{\"liked\":true}"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void 쿠폰_받기_재입고_알림_브랜드_찜() throws Exception {
		joinService.join(BenefitServiceTest.join("benefit02"));
		MockHttpSession s = new MockHttpSession();
		TestSessions.login(loginSession, s, new LoginMember("benefit02", "benefit02닉", "GREEN"));
		mvc.perform(post("/api/coupons/CP2026120004/download").session(s)).andExpect(status().isOk())
				.andExpect(jsonPath("$.state").value("DOWNLOADED"));
		mvc.perform(post("/api/coupons/CP2026120004/download").session(s)).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("이미 받은 쿠폰입니다."));
		mvc.perform(post("/api/my/coupons/register").session(s).contentType(MediaType.APPLICATION_JSON).content("{\"promoCode\":\"hmallwinter\"}"))
				.andExpect(status().isOk());
		mvc.perform(post("/api/products/1000202/restock-alert").session(s).contentType(MediaType.APPLICATION_JSON)
				.content("{\"optionNo\":3,\"on\":true}")).andExpect(jsonPath("$.alerted").value(true));
		mvc.perform(post("/api/brands/atelier-noon/like").session(s).contentType(MediaType.APPLICATION_JSON).content("{\"liked\":true}"))
				.andExpect(jsonPath("$.liked").value(true));
		mvc.perform(get("/api/my/benefit").session(s)).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.coupons.length()").value(5))
				.andExpect(jsonPath("$.data.alerts[0].row.optionNo").value(3))
				.andExpect(jsonPath("$.data.brands[0].brandId").value("atelier-noon"))
				.andExpect(jsonPath("$.data.points.balance").value(3000));
		mvc.perform(get("/api/my/benefit/points").param("page", "x").session(s)).andExpect(jsonPath("$.page").value(1));
	}
}
