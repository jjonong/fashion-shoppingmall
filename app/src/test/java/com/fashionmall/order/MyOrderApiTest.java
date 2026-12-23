package com.fashionmall.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.TestSessions;
import com.fashionmall.common.crypto.PersonalDataCrypto;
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

	@Autowired
	JdbcTemplate jdbc;
	@Autowired
	PersonalDataCrypto crypto;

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

	// ---------------------------------------------------------------- 배송지 변경

	/** haeun21, 메종 포리 1개, 상품 준비중 (출고 준비) */
	private static final String PREPARING = "20261129000001";
	private static final String NEW = "{\"recipientName\":\"김새집\",\"phone\":\"010-2222-3333\",\"zipcode\":\"06236\",\"address1\":\"서울 강남구 테헤란로 1\",\"address2\":\"3층\",\"deliveryRequest\":\"문 앞\"}";

	private ResultActions change(MockHttpSession s, String orderNo, String json) throws Exception {
		return mvc.perform(post("/api/my/orders/" + orderNo + "/delivery").session(s).contentType(MediaType.APPLICATION_JSON).content(json));
	}

	private String one(String sql) {
		return jdbc.queryForObject(sql, String.class);
	}

	@Test
	void 송장_입력_전에는_배송지를_바꾸고_바뀌기_전_값이_이력에_남는다() throws Exception {
		change(new MockHttpSession(), PREPARING, NEW).andExpect(status().isUnauthorized());
		change(as("doha90"), PREPARING, NEW).andExpect(status().isNotFound());
		MockHttpSession s = as("haeun21");
		mvc.perform(get("/api/my/orders/" + PREPARING).session(s)).andExpect(jsonPath("$.data.delivery.changeable").value(true))
				.andExpect(jsonPath("$.data.delivery.changedAt").doesNotExist());
		String before = one("SELECT CONCAT_WS('|', recipient_name, recipient_phone_enc, zipcode, address1, address2, delivery_request) FROM order_delivery WHERE order_no = '" + PREPARING + "'");

		change(s, PREPARING, NEW.replace("김새집", " ")).andExpect(status().isBadRequest());
		change(s, PREPARING, NEW.replace("010-2222-3333", "02-123-4567")).andExpect(status().isBadRequest());
		change(s, PREPARING, NEW.replace("06236", "0623")).andExpect(status().isBadRequest());
		change(s, PREPARING, NEW.replace("06236", "63002")).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message", containsString("도서산간")));
		change(s, PREPARING, NEW).andExpect(status().isOk());
		assertThat(one("SELECT CONCAT_WS('|', recipient_name, zipcode, address1, address2, delivery_request, updated_by) FROM order_delivery WHERE order_no = '" + PREPARING + "'"))
				.isEqualTo("김새집|06236|서울 강남구 테헤란로 1|3층|문 앞|haeun21");
		assertThat(crypto.decrypt(one("SELECT recipient_phone_enc FROM order_delivery WHERE order_no = '" + PREPARING + "'"))).isEqualTo("01022223333");
		assertThat(one("SELECT CONCAT_WS('|', recipient_name, recipient_phone_enc, zipcode, address1, address2, delivery_request) FROM order_delivery_history WHERE order_no = '" + PREPARING + "'"))
				.isEqualTo(before);
		assertThat(one("SELECT CONCAT_WS('|', history_no, actor_type, IFNULL(reason, '-'), created_by) FROM order_delivery_history WHERE order_no = '" + PREPARING + "'"))
				.isEqualTo("1|CUSTOMER|-|haeun21");
		mvc.perform(get("/api/my/orders/" + PREPARING).session(s)).andExpect(jsonPath("$.data.delivery.changedAt").isString())
				.andExpect(jsonPath("$.data.delivery.phone").value("010-****-3333"));

		change(s, PREPARING, NEW).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", containsString("바뀐 내용이 없습니다")));
		// 연락처를 비우면 지금 번호 그대로
		change(s, PREPARING, NEW.replace("010-2222-3333", "").replace("3층", "4층")).andExpect(status().isOk());
		assertThat(crypto.decrypt(one("SELECT recipient_phone_enc FROM order_delivery WHERE order_no = '" + PREPARING + "'"))).isEqualTo("01022223333");
		assertThat(one("SELECT MAX(history_no) FROM order_delivery_history WHERE order_no = '" + PREPARING + "'")).isEqualTo("2");
	}

	@Test
	void 저장된_배송지로_바꾸기와_바꿀_수_없는_주문() throws Exception {
		MockHttpSession s = as("haeun21");
		mvc.perform(get("/api/my/orders/addresses")).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/my/orders/addresses").session(s)).andExpect(jsonPath("$[0].addressNo").isNumber());
		jdbc.update("UPDATE member_address SET recipient_name = '저장된분', zipcode = '04043' WHERE member_id = 'haeun21' AND address_no = 1");
		change(s, PREPARING, "{\"addressNo\":99}").andExpect(status().isBadRequest());
		change(s, PREPARING, "{\"addressNo\":1}").andExpect(status().isOk());
		assertThat(one("SELECT CONCAT_WS('|', recipient_name, zipcode) FROM order_delivery WHERE order_no = '" + PREPARING + "'")).isEqualTo("저장된분|04043");

		jdbc.update("UPDATE delivery_shipment SET status = 'INVOICED', carrier_code = 'CJ', invoice_no = '123456789012', invoiced_at = NOW() WHERE order_no = ?", PREPARING);
		change(s, PREPARING, NEW).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", containsString("송장")));
		mvc.perform(get("/api/my/orders/" + PREPARING).session(s)).andExpect(jsonPath("$.data.delivery.changeable").value(false));
		change(as("doha90"), "20261117000001", NEW).andExpect(status().isBadRequest());
	}
}
