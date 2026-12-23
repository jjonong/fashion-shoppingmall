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

/** 주문 취소 API: 로그인 회원 본인 주문만. 기초 데이터 haeun21의 상품 준비중 주문으로 취소 신청 → 철회 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CancelApiTest {

	static final String BODY = """
			{"orderNo":"20261129000001","lines":[{"itemNo":1,"quantity":1}],"reasonType":"CHANGE_MIND"}""";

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
		mvc.perform(get("/api/my/cancels/form").param("order", "20261129000001").param("item", "1")).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/my/cancels/form").param("order", "20261129000001").param("item", "1").session(as("hyunwoo88")))
				.andExpect(status().isNotFound());
		mvc.perform(post("/api/my/cancels").session(as("hyunwoo88")).contentType(MediaType.APPLICATION_JSON).content(BODY))
				.andExpect(status().isNotFound());
	}

	@Test
	void 취소_화면_예상_환불_신청_철회() throws Exception {
		MockHttpSession s = as("haeun21");
		mvc.perform(get("/api/my/cancels/form").param("order", "20261129000001").param("item", "1").session(s)).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.picked[0]").value(1))
				.andExpect(jsonPath("$.data.lines[0].cancellable").value(1))
				.andExpect(jsonPath("$.data.lines[0].preparing").value(true));
		mvc.perform(post("/api/my/cancels/estimate").session(s).contentType(MediaType.APPLICATION_JSON).content(BODY))
				.andExpect(status().isOk()).andExpect(jsonPath("$.refundAmount").value(159000))
				.andExpect(jsonPath("$.needsApproval").value(true));
		mvc.perform(post("/api/my/cancels").session(s).contentType(MediaType.APPLICATION_JSON).content(BODY))
				.andExpect(status().isOk()).andExpect(jsonPath("$.completed").value(false))
				.andExpect(jsonPath("$.cancelRequestNo").value(1));
		mvc.perform(post("/api/my/cancels").session(s).contentType(MediaType.APPLICATION_JSON).content(BODY))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").isString());
		mvc.perform(post("/api/my/cancels/20261129000001/1/withdraw").session(s).contentType(MediaType.APPLICATION_JSON).content("{}"))
				.andExpect(status().isOk());
	}
}
