package com.fashionmall.order;

import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.TestSessions;
import com.fashionmall.member.service.MemberJoinService;
import com.fashionmall.member.web.LoginMember;
import com.fashionmall.member.web.LoginSession;
import com.fashionmall.payment.pg.TossPaymentsClient;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 주문서·주문·결제 API: 장바구니 → 주문서 → 결제하기 → 승인 → 장바구니에서 빠짐 → 주문 결과 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class OrderApiTest {

	static final String ME = "ordapi01";
	static final JsonMapper JSON = JsonMapper.builder().build();

	@Autowired
	MockMvc mvc;
	@Autowired
	LoginSession loginSession;
	@Autowired
	MemberJoinService joinService;
	@Autowired
	JdbcTemplate jdbc;
	@MockitoBean
	TossPaymentsClient toss;

	MockHttpSession s;

	@BeforeEach
	void setUp() {
		given(toss.clientKey()).willReturn("test_gck_fake");
		joinService.join(OrderTestData.join(ME));
		s = new MockHttpSession();
		TestSessions.login(loginSession, s, new LoginMember(ME, ME + "닉", "GREEN"));
	}

	private MockHttpServletRequestBuilder json(String url, String body) {
		return post(url).session(s).contentType(MediaType.APPLICATION_JSON).content(body);
	}

	private JsonNode body(MockHttpServletRequestBuilder req) throws Exception {
		return JSON.readTree(mvc.perform(req).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
	}

	@Test
	void 장바구니_주문서는_로그인_회원만_남의_주문서는_없음() throws Exception {
		mvc.perform(post("/api/order-sheets").contentType(MediaType.APPLICATION_JSON).content("{\"cartKeys\":[\"1000501-1\"]}"))
				.andExpect(status().isUnauthorized());
		mvc.perform(get("/api/order-sheets/abc")).andExpect(status().isNotFound());
		mvc.perform(get("/api/order-sheets/abc").session(s)).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.message").value(startsWith("주문서가 만료")));
	}

	@Test
	void 장바구니에서_주문하고_결제하면_장바구니에서_빠진다() throws Exception {
		mvc.perform(json("/api/cart", "{\"lines\":[{\"productCode\":\"1000501\",\"optionNo\":1,\"quantity\":1},"
				+ "{\"productCode\":\"1000124\",\"optionNo\":1,\"quantity\":1}]}")).andExpect(status().isOk());

		String key = body(json("/api/order-sheets", "{\"cartKeys\":[\"1000501-1\"]}")).get("sheetKey").asString();
		mvc.perform(get("/api/order-sheets/" + key).session(s)).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.groups[0].lines[0].productCode").value("1000501"))
				.andExpect(jsonPath("$.data.calc.payAmount").value(239000 + 3000))
				.andExpect(jsonPath("$.data.pointBalance").value(3000))
				.andExpect(jsonPath("$.data.toss.customerKey").value(startsWith("m_")));
		mvc.perform(json("/api/order-sheets/" + key + "/calc", "{\"zipcode\":\"63002\",\"coupons\":{\"cart\":1},\"point\":1000}"))
				.andExpect(status().isOk()).andExpect(jsonPath("$.couponDiscount").value(10000))
				.andExpect(jsonPath("$.shippingFee").value(3000 + 4000))
				.andExpect(jsonPath("$.payAmount").value(239000 - 10000 - 1000 + 7000));

		String place = """
				{"sheetKey":"%s","newAddress":{"recipientName":"주문해","phone":"010-2222-3333","zipcode":"04779",
				 "address1":"서울 성동구 왕십리로 50","address2":"1203호","save":false},
				 "coupons":{"cart":1},"point":1000,"payMethod":{"method":"CARD"},
				 "agreedTerms":["ORDER_PURCHASE","ORDER_SELLER_PRIVACY"]}""".formatted(key);
		JsonNode start = body(json("/api/orders", place));
		String orderNo = start.get("orderNo").asString();
		String orderId = start.get("orderId").asString();
		long amount = start.get("amount").asLong();
		org.assertj.core.api.Assertions.assertThat(amount).isEqualTo(239000 - 10000 - 1000 + 3000);

		String done = """
				{"paymentKey":"tgen_api_1","orderId":"%s","status":"DONE","method":"간편결제","totalAmount":%d,
				 "approvedAt":"2026-12-21T16:00:00+09:00","card":null,
				 "easyPay":{"provider":"토스페이","amount":%d,"discountAmount":0}}""".formatted(orderId, amount, amount);
		given(toss.confirm("tgen_api_1", orderId, amount)).willReturn(new TossPaymentsClient.Result(true, JSON.readTree(done), null, null));
		mvc.perform(json("/api/payments/confirm", "{\"orderId\":\"%s\",\"paymentKey\":\"tgen_api_1\",\"amount\":%d}".formatted(orderId, amount)))
				.andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PAID")).andExpect(jsonPath("$.cartCount").value(1));

		mvc.perform(get("/api/orders/" + orderNo + "/result").session(s)).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.status").value("PAID"))
				.andExpect(jsonPath("$.data.payment.method").value("토스페이"))
				.andExpect(jsonPath("$.data.payAmount").value(amount))
				.andExpect(jsonPath("$.data.delivery.recipientName").value("주문해"));
		// 다른 회원은 볼 수 없음
		MockHttpSession other = new MockHttpSession();
		TestSessions.login(loginSession, other, new LoginMember("hyunwoo88", "x", "GREEN"));
		mvc.perform(get("/api/orders/" + orderNo + "/result").session(other)).andExpect(status().isNotFound());
	}

	@Test
	void 결제_실패_뒤_다시_결제하거나_취소한다() throws Exception {
		String key = body(json("/api/order-sheets", "{\"lines\":[{\"productCode\":\"1000126\",\"optionNo\":1,\"quantity\":1}]}"))
				.get("sheetKey").asString();
		String place = """
				{"sheetKey":"%s","newAddress":{"recipientName":"주문해","phone":"01022223333","zipcode":"04779",
				 "address1":"서울 성동구 왕십리로 50","save":true},"payMethod":{"method":"CARD"},
				 "agreedTerms":["ORDER_PURCHASE","ORDER_SELLER_PRIVACY"]}""".formatted(key);
		JsonNode start = body(json("/api/orders", place));
		String orderNo = start.get("orderNo").asString();
		String orderId = start.get("orderId").asString();

		given(toss.confirm(anyString(), anyString(), anyLong()))
				.willReturn(new TossPaymentsClient.Result(false, null, "REJECT_CARD_PAYMENT", "한도가 초과되었습니다."));
		mvc.perform(json("/api/payments/confirm", "{\"orderId\":\"%s\",\"paymentKey\":\"k\",\"amount\":79000}".formatted(orderId)))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("한도가 초과되었습니다."))
				.andExpect(jsonPath("$.orderNo").value(orderNo));

		mvc.perform(get("/api/orders/" + orderNo + "/result").session(s))
				.andExpect(jsonPath("$.data.status").value("PAYMENT_WAITING"))
				.andExpect(jsonPath("$.data.payment.status").value("FAILED"))
				.andExpect(jsonPath("$.data.toss.clientKey").value("test_gck_fake"));
		mvc.perform(json("/api/orders/" + orderNo + "/payments", "{\"payMethod\":{\"method\":\"EASY_PAY\",\"easyPay\":\"KAKAOPAY\"}}"))
				.andExpect(status().isOk()).andExpect(jsonPath("$.orderId").value(startsWith(orderNo + "-2-")));
		mvc.perform(json("/api/payments/fail", "{\"orderId\":\"%s-2-x\",\"code\":\"PAY_PROCESS_CANCELED\"}".formatted(orderNo)))
				.andExpect(status().isBadRequest());

		mvc.perform(json("/api/orders/" + orderNo + "/cancel", "{}")).andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("CANCELLED"));
		mvc.perform(json("/api/orders/" + orderNo + "/cancel", "{}")).andExpect(status().isBadRequest());
		// 같은 주문서로 다시 결제하기: 취소된 주문이라 막음
		mvc.perform(json("/api/orders", place)).andExpect(status().isBadRequest());
	}

	@Test
	void 웹훅은_로그인_없이_늘_200() throws Exception {
		mvc.perform(post("/api/payments/toss/webhook").contentType(MediaType.APPLICATION_JSON)
				.content("{\"orderId\":\"bogus\",\"status\":\"DONE\"}")).andExpect(status().isOk());
		mvc.perform(post("/api/payments/toss/webhook").contentType(MediaType.APPLICATION_JSON)
				.content("{\"eventType\":\"PAYMENT_STATUS_CHANGED\",\"data\":{}}")).andExpect(status().isOk());
	}
}
