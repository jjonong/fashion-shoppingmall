package com.fashionmall.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.TestSessions;
import com.fashionmall.brand.dto.PartnerClaimView;
import com.fashionmall.brand.service.PartnerClaimService;
import com.fashionmall.brand.service.PartnerOrderService;
import com.fashionmall.brand.web.PartnerUser;
import com.fashionmall.common.crypto.PersonalDataCrypto;
import com.fashionmall.member.service.MemberJoinService;
import com.fashionmall.member.web.LoginMember;
import com.fashionmall.member.web.LoginSession;
import com.fashionmall.payment.pg.TossPaymentsClient;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 비회원 주문: 장바구니 계산 → 주문서 → 휴대폰 인증 → 결제 → 조회 → 취소·반품·교환. 회원과 섞이지 않는지 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class GuestOrderApiTest {

	static final JsonMapper JSON = JsonMapper.builder().build();
	static final String SEED_GUEST_ORDER = "20261128000001";

	@Autowired
	MockMvc mvc;
	@Autowired
	LoginSession loginSession;
	@Autowired
	MemberJoinService joinService;
	@Autowired
	PersonalDataCrypto crypto;
	@Autowired
	JdbcTemplate jdbc;
	@Autowired
	PartnerOrderService orders;
	@Autowired
	PartnerClaimService claims;
	@MockitoBean
	TossPaymentsClient toss;

	MockHttpSession s = new MockHttpSession();

	@BeforeEach
	void setUp() {
		given(toss.clientKey()).willReturn("test_gck_fake");
	}

	private ResultActions send(MockHttpSession session, String url, String body) throws Exception {
		return mvc.perform(post(url).session(session).contentType(MediaType.APPLICATION_JSON).content(body));
	}

	private ResultActions send(String url, String body) throws Exception {
		return send(s, url, body);
	}

	private static JsonNode json(ResultActions r) throws Exception {
		return JSON.readTree(r.andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
	}

	private String sheet(String lines) throws Exception {
		return json(send("/api/order-sheets", "{\"lines\":[" + lines + "]}")).get("sheetKey").asString();
	}

	private static String line(String code, int option, int qty) {
		return "{\"productCode\":\"%s\",\"optionNo\":%d,\"quantity\":%d}".formatted(code, option, qty);
	}

	private void verifyPhone() throws Exception {
		String who = "\"name\":\"손님\",\"phone\":\"010-7777-8888\"";
		String code = json(send("/api/guest/phone/send", "{" + who + "}")).get("demoCode").asString();
		send("/api/guest/phone/verify", "{" + who + ",\"smsCode\":\"" + code + "\"}").andExpect(status().isOk())
				.andExpect(jsonPath("$.verified.phone").value("010-****-8888"));
	}

	private static String order(String key, String extra) {
		return """
				{"sheetKey":"%s","newAddress":{"recipientName":"손님","phone":"01077778888","zipcode":"04779",
				 "address1":"서울 성동구 왕십리로 50","address2":"1203호","save":true},"payMethod":{"method":"CARD"},
				 "agreedTerms":["ORDER_PURCHASE","ORDER_SELLER_PRIVACY","ORDER_GUEST_PRIVACY"],
				 "guest":{"email":"guest@example.com","password":"order!2026","passwordConfirm":"order!2026"}%s}""".formatted(key, extra);
	}

	private JsonNode place(String lines) throws Exception {
		return json(send("/api/orders", order(sheet(lines), "")));
	}

	private void pay(JsonNode start, String method, String methodJson) throws Exception {
		String orderId = start.get("orderId").asString();
		long amount = start.get("amount").asLong();
		String done = """
				{"paymentKey":"tgen_guest_1","orderId":"%s","status":"DONE","method":"%s","totalAmount":%d,
				 "approvedAt":"2026-12-23T16:00:00+09:00",%s}""".formatted(orderId, method, amount, methodJson);
		given(toss.confirm("tgen_guest_1", orderId, amount)).willReturn(new TossPaymentsClient.Result(true, JSON.readTree(done), null, null));
		send("/api/payments/confirm", "{\"orderId\":\"%s\",\"paymentKey\":\"tgen_guest_1\",\"amount\":%d}".formatted(orderId, amount))
				.andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PAID"))
				.andExpect(jsonPath("$.cartCount").doesNotExist());
	}

	private static final String CARD = "\"card\":{\"issuerCode\":\"41\",\"number\":\"54091234****123*\",\"installmentPlanMonths\":0,\"approveNo\":\"00012345\"}";

	private static final String ACCOUNT = ",\"refundAccount\":{\"bankCode\":\"088\",\"accountNo\":\"110-123-456789\",\"holder\":\"손님\"}}";
	private static final String VACCOUNT = "\"virtualAccount\":{\"bankCode\":\"20\",\"accountNumber\":\"X123\",\"dueDate\":\"2026-12-30T23:59:59+09:00\"}";

	private PartnerUser partner(String brandId) {
		return jdbc.queryForObject("""
				SELECT u.brand_user_id, u.brand_user_name, s.seller_id, s.seller_name FROM brand b JOIN seller s ON s.seller_id = b.seller_id
				  JOIN brand_user u ON u.seller_id = s.seller_id AND u.role_type = 'MASTER' WHERE b.brand_id = ?""",
				(rs, n) -> new PartnerUser(rs.getString(1), rs.getString(2), "MASTER", rs.getString(3), rs.getString(4), List.of(new PartnerUser.PartnerBrand(brandId, brandId, brandId))), brandId);
	}

	/** 신청에 적어 둔 계좌번호 (없으면 null) */
	private String savedAccount(String table, String no) {
		String enc = jdbc.queryForObject("SELECT MAX(account_no_enc) FROM " + table + " WHERE order_no = ?", String.class, no);
		return enc == null ? null : crypto.decrypt(enc);
	}

	/** 완료된 계좌 환불 행의 계좌번호 */
	private String refundedTo(String no) {
		return crypto.decrypt(jdbc.queryForObject("""
				SELECT account_no_enc FROM payment WHERE order_no = ? AND tx_type = 'CANCEL' AND refund_method = 'ACCOUNT_TRANSFER' AND status = 'COMPLETED'""",
				String.class, no));
	}

	private void cancelOk() {
		given(toss.cancel(anyString(), anyString(), anyLong(), anyString())).willAnswer(i -> new TossPaymentsClient.Result(true, JSON.readTree("""
				{"paymentKey":"tgen_guest_1","status":"PARTIAL_CANCELED","cancels":[{"transactionKey":"tx-guest-1",
				 "cancelAmount":%d,"canceledAt":"2026-12-23T17:00:00+09:00"}]}""".formatted((Long) i.getArgument(2))), null, null));
	}

	/** 결제한 주문을 며칠 전에 배송 완료된 것으로 */
	private void deliver(String orderNo, String brandId, int days) {
		jdbc.update("""
				INSERT INTO delivery_shipment (order_no, shipment_no, brand_id, carrier_code, invoice_no, status, invoiced_at, shipped_at, delivered_at, created_by, updated_by)
				SELECT ?, 1, ?, MIN(carrier_code), '123412341234', 'DELIVERED', NOW(), NOW(), NOW() - INTERVAL ? DAY, 'SYSTEM', 'SYSTEM' FROM delivery_carrier""",
				orderNo, brandId, days);
		jdbc.update("""
				INSERT INTO delivery_shipment_item (order_no, item_no, shipment_no, brand_id, quantity, created_by, updated_by)
				SELECT order_no, item_no, 1, brand_id, quantity, 'SYSTEM', 'SYSTEM' FROM order_item WHERE order_no = ?""", orderNo);
		jdbc.update("UPDATE order_item SET status = 'DELIVERED' WHERE order_no = ?", orderNo);
	}

	@Test
	void 비회원_장바구니는_저장하지_않고_계산만_로그인하면_합친다() throws Exception {
		String lines = line("1000501", 1, 1) + "," + line("1000126", 1, 30) + "," + line("9999999", 1, 1) + "," + line("1000501", 1, 5);
		send("/api/cart/guest", "{\"lines\":[" + lines + "],\"off\":[\"1000126-1\"]}").andExpect(status().isOk())
				.andExpect(jsonPath("$.data.lineCount").value(2)) // 없는 상품·겹친 줄은 뺌
				.andExpect(jsonPath("$.data.selectedCount").value(1))
				.andExpect(jsonPath("$.data.payAmount").value(239000 + 3000));
		send("/api/cart/merge", "{\"lines\":[" + lines + "]}").andExpect(status().isUnauthorized());

		joinService.join(OrderTestData.join("gstcart1"));
		TestSessions.login(loginSession, s, new LoginMember("gstcart1", "x", "GREEN"));
		send("/api/cart", "{\"lines\":[" + line("1000126", 1, 8) + "]}").andExpect(status().isOk());
		send("/api/cart/merge", "{\"lines\":[" + line("1000501", 1, 1) + "," + line("1000126", 1, 5) + "," + line("9999999", 1, 1) + "]}")
				.andExpect(status().isOk()).andExpect(jsonPath("$.cartCount").value(2));
		int stock = jdbc.queryForObject("SELECT stock_qty FROM product_option_stock WHERE product_code = '1000126' AND option_no = 1", Integer.class);
		assertThat(jdbc.queryForObject("SELECT quantity FROM cart_item WHERE member_id = 'gstcart1' AND product_code = '1000126'", Integer.class))
				.isEqualTo(Math.max(8, Math.min(10, stock))); // 8 + 5는 한도 10까지만
	}

	@Test
	void 주문서에서_인증하고_주문_결제_조회() throws Exception {
		String key = sheet(line("1000501", 1, 1));
		mvc.perform(get("/api/order-sheets/" + key).session(s)).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.guest").value(true)).andExpect(jsonPath("$.data.orderer").doesNotExist())
				.andExpect(jsonPath("$.data.addresses.length()").value(0)).andExpect(jsonPath("$.data.pointBalance").value(0))
				.andExpect(jsonPath("$.data.terms[2].termsType").value("ORDER_GUEST_PRIVACY"))
				.andExpect(jsonPath("$.data.calc.earnPoint").value(0))
				.andExpect(jsonPath("$.data.toss.customerKey").value(startsWith("g_")));

		// 인증 전 · 약관 · 이메일 · 비밀번호 · 쿠폰
		send("/api/orders", order(key, "")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value(containsString("휴대폰 인증")));
		send("/api/guest/phone/verify", "{\"name\":\"손님\",\"phone\":\"01077778888\",\"smsCode\":\"000000\"}").andExpect(status().isBadRequest());
		verifyPhone();
		send("/api/orders", order(key, "").replace(",\"ORDER_GUEST_PRIVACY\"", "")).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value(containsString("비회원 개인정보")));
		send("/api/orders", order(key, "").replace("guest@example.com", "guest")).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value(containsString("이메일")));
		send("/api/orders", order(key, "").replace("\"password\":\"order!2026\"", "\"password\":\"1234\"")).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value(startsWith("주문 비밀번호는")));
		send("/api/orders", order(key, "").replace("\"passwordConfirm\":\"order!2026\"", "\"passwordConfirm\":\"order!2027\""))
				.andExpect(status().isBadRequest());
		send("/api/orders", order(key, ",\"coupons\":{\"cart\":1}")).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value(containsString("로그인한 회원만")));
		send("/api/orders", order(key, ",\"point\":100")).andExpect(status().isBadRequest());

		JsonNode start = json(send("/api/orders", order(key, "")));
		String no = start.get("orderNo").asString();
		Map<String, Object> o = jdbc.queryForMap("SELECT * FROM orders WHERE order_no = ?", no);
		assertThat(o.get("member_id")).isNull();
		assertThat(o.get("orderer_name")).isEqualTo("손님");
		assertThat(o.get("orderer_email")).isEqualTo("guest@example.com");
		assertThat(crypto.decrypt((String) o.get("orderer_phone_enc"))).isEqualTo("01077778888");
		assertThat(o.get("orderer_verified_at")).isNotNull();
		assertThat((String) o.get("guest_password_hash")).startsWith("$2");
		assertThat(o.get("created_by")).isEqualTo("GUEST");
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM order_terms_agreement WHERE order_no = ?", Integer.class, no)).isEqualTo(3);
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM member_address WHERE created_by = 'GUEST'", Integer.class)).isZero();

		// 같은 주문서로 다시 = 같은 주문의 새 결제
		start = json(send("/api/orders", order(key, "")));
		assertThat(start.get("orderNo").asString()).isEqualTo(no);
		pay(start, "카드", CARD);
		mvc.perform(get("/api/orders/" + no + "/result").session(s)).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.guest").value(true)).andExpect(jsonPath("$.data.status").value("PAID"));
		mvc.perform(get("/api/guest/orders/" + no).session(s)).andExpect(status().isOk());

		// 다른 브라우저는 못 보고, 주문 번호 + 비밀번호로 조회하면 볼 수 있음
		MockHttpSession other = new MockHttpSession();
		mvc.perform(get("/api/orders/" + no + "/result").session(other)).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/guest/orders/" + no).session(other)).andExpect(status().isForbidden());
		send(other, "/api/guest/orders/lookup", "{\"orderNo\":\"" + no + "\",\"password\":\"order!2026\"}").andExpect(status().isOk());
		mvc.perform(get("/api/orders/" + no + "/result").session(other)).andExpect(status().isOk());
		// 로그인한 회원도 남의 비회원 주문은 없음
		MockHttpSession member = new MockHttpSession();
		TestSessions.login(loginSession, member, new LoginMember("hyunwoo88", "x", "GOLD"));
		mvc.perform(get("/api/orders/" + no + "/result").session(member)).andExpect(status().isNotFound());
		mvc.perform(get("/api/my/cancels/form").param("order", no).session(member)).andExpect(status().isNotFound());
	}

	@Test
	void 비회원_주문서를_열고_로그인하면_회원_주문서가_된다() throws Exception {
		String key = sheet(line("1000501", 1, 1));
		joinService.join(OrderTestData.join("gstlogin1"));
		TestSessions.login(loginSession, s, new LoginMember("gstlogin1", "x", "GREEN"));
		mvc.perform(get("/api/order-sheets/" + key).session(s)).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.guest").value(false)).andExpect(jsonPath("$.data.orderer.name").value("주문해"))
				.andExpect(jsonPath("$.data.pointBalance").value(3000));
	}

	@Test
	void 결제하지_않은_주문은_번호마다_3건까지_결제_전_취소와_다시_결제() throws Exception {
		verifyPhone();
		String no = null;
		for (int i = 0; i < 3; i++) {
			no = place(line("1000501", 1, 1)).get("orderNo").asString();
		}
		send("/api/orders", order(sheet(line("1000501", 1, 1)), "")).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value(containsString("3건")));
		send("/api/orders/" + no + "/payments", "{\"payMethod\":{\"method\":\"CARD\"}}").andExpect(status().isOk());
		send(new MockHttpSession(), "/api/orders/" + no + "/cancel", "{}").andExpect(status().isUnauthorized());
		send("/api/orders/" + no + "/cancel", "{}").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED"));
		send("/api/orders", order(sheet(line("1000501", 1, 1)), "")).andExpect(status().isOk());
	}

	@Test
	void 카드_결제는_바로_취소하고_환불() throws Exception {
		verifyPhone();
		JsonNode start = place(line("1000501", 1, 2));
		String no = start.get("orderNo").asString();
		pay(start, "카드", CARD);
		cancelOk();
		mvc.perform(get("/api/my/cancels/form").param("order", no).session(s)).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.summary").doesNotExist()).andExpect(jsonPath("$.data.needsAccount").value(false));
		String body = "{\"orderNo\":\"" + no + "\",\"lines\":[{\"itemNo\":1,\"quantity\":2}],\"reasonType\":\"CHANGE_MIND\"}";
		send(new MockHttpSession(), "/api/my/cancels", body).andExpect(status().isUnauthorized());
		send("/api/my/cancels", body).andExpect(status().isOk()).andExpect(jsonPath("$.completed").value(true))
				.andExpect(jsonPath("$.refundAmount").value(start.get("amount").asLong()));
		assertThat(jdbc.queryForObject("SELECT status FROM orders WHERE order_no = ?", String.class, no)).isEqualTo("CANCELLED");
		mvc.perform(get("/api/my/claims").param("order", no).session(s)).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.cancels.length()").value(1)).andExpect(jsonPath("$.data.cancels[0].orderNo").value(no));
	}

	@Test
	void 가상계좌는_입력한_계좌로_환불하고_회원_계좌로_저장하지_않음() throws Exception {
		verifyPhone();
		JsonNode start = place(line("1000501", 1, 1) + "," + line("1000126", 1, 1));
		String no = start.get("orderNo").asString();
		pay(start, "가상계좌", "\"virtualAccount\":{\"bankCode\":\"20\",\"accountNumber\":\"X123\",\"dueDate\":\"2026-12-30T23:59:59+09:00\"}");
		int before = jdbc.queryForObject("SELECT COUNT(*) FROM member_refund_account", Integer.class);
		String lines = "{\"orderNo\":\"" + no + "\",\"lines\":[{\"itemNo\":1,\"quantity\":1},{\"itemNo\":2,\"quantity\":1}],\"reasonType\":\"CHANGE_MIND\"";
		send("/api/my/cancels", lines + "}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value(containsString("계좌")));

		String account = ACCOUNT;
		// 브랜드 둘 모두 같은 계좌로
		send("/api/my/cancels", lines + account).andExpect(status().isOk()).andExpect(jsonPath("$.parts.length()").value(2))
				.andExpect(jsonPath("$.failed").doesNotExist());
		assertThat(jdbc.queryForObject("""
				SELECT COUNT(*) FROM payment WHERE order_no = ? AND tx_type = 'CANCEL' AND refund_method = 'ACCOUNT_TRANSFER'
				 AND account_holder = '손님' AND status = 'COMPLETED'""", Integer.class, no)).isEqualTo(2);
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM member_refund_account", Integer.class)).isEqualTo(before);
	}

	@Test
	void 배송_완료_뒤_반품_신청과_철회() throws Exception {
		verifyPhone();
		JsonNode start = place(line("1000501", 1, 1));
		String no = start.get("orderNo").asString();
		pay(start, "카드", CARD);
		deliver(no, "tread-lab", 1);
		mvc.perform(get("/api/my/claims/form").param("order", no).param("item", "1").session(s)).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.needsAccount").value(false)).andExpect(jsonPath("$.data.toss.customerKey").value(startsWith("g_")));
		String body = "{\"orderNo\":\"" + no + "\",\"itemNo\":1,\"claimType\":\"RETURN\",\"quantity\":1,\"reasonType\":\"SIZE\",\"pickupMethod\":\"PICKUP\"}";
		send(new MockHttpSession(), "/api/my/claims", body).andExpect(status().isUnauthorized());
		send("/api/my/claims", body).andExpect(status().isOk()).andExpect(jsonPath("$.claimNo").value(1));
		mvc.perform(get("/api/my/claims").param("order", no).session(s)).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.claims.length()").value(1)).andExpect(jsonPath("$.data.claims[0].lines.length()").value(1))
				.andExpect(jsonPath("$.data.claims[0].steps.length()").value(1));
		mvc.perform(get("/api/my/claims").session(s)).andExpect(status().isUnauthorized());
		send("/api/my/claims/" + no + "/1/withdraw", "{}").andExpect(status().isOk());
	}

	@Test
	void 조회한_비회원_주문만_회원_주문은_열리지_않음() throws Exception {
		send("/api/guest/orders/lookup", "{\"orderNo\":\"" + SEED_GUEST_ORDER + "\",\"password\":\"guest1234!\"}").andExpect(status().isOk());
		mvc.perform(get("/api/orders/" + SEED_GUEST_ORDER + "/result").session(s)).andExpect(status().isOk());
		mvc.perform(get("/api/orders/20261117000001/result").session(s)).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/my/claims").param("order", "20261117000001").session(s)).andExpect(status().isUnauthorized());
	}

	@Test
	void 상품_준비중_취소는_계좌를_신청에_두었다가_브랜드가_승인하면_환불하고_비움() throws Exception {
		verifyPhone();
		JsonNode start = place(line("1000501", 1, 1));
		String no = start.get("orderNo").asString();
		pay(start, "가상계좌", VACCOUNT);
		jdbc.update("UPDATE order_item SET status = 'PREPARING' WHERE order_no = ?", no);
		String body = "{\"orderNo\":\"" + no + "\",\"lines\":[{\"itemNo\":1,\"quantity\":1}],\"reasonType\":\"CHANGE_MIND\"";
		send("/api/my/cancels", body + "}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value(containsString("환불 계좌")));
		send("/api/my/cancels", body + ACCOUNT).andExpect(status().isOk()).andExpect(jsonPath("$.completed").value(false));
		assertThat(savedAccount("order_cancel_request", no)).isEqualTo("110123456789");
		mvc.perform(get("/api/my/claims").param("order", no).session(s)).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.cancels[0].refundAccount.accountNo").value("********6789"))
				.andExpect(jsonPath("$.data.cancels[0].accountReason").value(containsString("가상계좌")));

		// 철회하면 비우고, 다시 신청해 계좌를 바꾼 뒤 브랜드가 승인
		send("/api/my/cancels/" + no + "/1/withdraw", "{}").andExpect(status().isOk());
		assertThat(savedAccount("order_cancel_request", no)).isNull();
		send("/api/my/cancels", body + ACCOUNT).andExpect(status().isOk());
		String url = "/api/my/cancels/" + no + "/2/refund-account";
		String changed = "{" + ACCOUNT.substring(1).replace("456789", "456000");
		send(new MockHttpSession(), url, changed).andExpect(status().isUnauthorized());
		send(url, changed.replace("088", "999")).andExpect(status().isBadRequest());
		send(url, changed).andExpect(status().isOk());

		orders.approveCancel(partner("tread-lab"), no, 2);
		assertThat(refundedTo(no)).isEqualTo("110123456000");
		assertThat(savedAccount("order_cancel_request", no)).isNull();
		send(url, changed).andExpect(status().isBadRequest());
	}

	@Test
	void 계좌_환불_반품은_신청에_둔_계좌로_검수_뒤_환불하고_비움() throws Exception {
		verifyPhone();
		JsonNode start = place(line("1000501", 1, 1));
		String no = start.get("orderNo").asString();
		pay(start, "가상계좌", VACCOUNT);
		deliver(no, "tread-lab", 1);
		String body = "{\"orderNo\":\"" + no + "\",\"itemNo\":1,\"claimType\":\"RETURN\",\"quantity\":1,\"reasonType\":\"SIZE\",\"pickupMethod\":\"PICKUP\"";
		send("/api/my/claims", body + "}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value(containsString("환불 계좌")));
		send("/api/my/claims", body + ACCOUNT).andExpect(status().isOk());
		assertThat(savedAccount("delivery_claim", no)).isEqualTo("110123456789");

		PartnerUser user = partner("tread-lab");
		claims.approve(user, no, 1);
		claims.collected(user, no, 1);
		var ok = new PartnerClaimView.Inspect(List.of(new PartnerClaimView.InspectLine(1, 1, 1)), "CUSTOMER", null);
		// 계좌가 비어 있으면(달이 바뀐 휴대폰 결제, 교환에서 바뀐 반품) 환불을 막고, 고객이 내역에서 넣으면 진행
		jdbc.update("UPDATE delivery_claim SET bank_code = NULL, account_no_enc = NULL, account_holder = NULL, holder_verified_at = NULL WHERE order_no = ?", no);
		assertThat(claims.estimate(user, no, 1, ok).accountProblem()).contains("비회원 주문");
		assertThatThrownBy(() -> claims.inspect(user, no, 1, ok)).hasMessageContaining("환불 계좌가 없습니다");
	}

	@Test
	void 반품_계좌를_내역에서_넣으면_검수_완료_때_그_계좌로_환불() throws Exception {
		verifyPhone();
		JsonNode start = place(line("1000501", 1, 1));
		String no = start.get("orderNo").asString();
		pay(start, "카드", CARD);
		deliver(no, "tread-lab", 1);
		String body = "{\"orderNo\":\"" + no + "\",\"itemNo\":1,\"claimType\":\"RETURN\",\"quantity\":1,\"reasonType\":\"SIZE\",\"pickupMethod\":\"PICKUP\"}";
		send("/api/my/claims", body).andExpect(status().isOk());
		String url = "/api/my/claims/" + no + "/1/refund-account";
		String account = "{" + ACCOUNT.substring(1);
		send(url, account).andExpect(status().isBadRequest()); // 카드 결제는 계좌가 필요 없음
		jdbc.update("UPDATE payment SET pay_method = 'MOBILE', completed_at = NOW() - INTERVAL 40 DAY WHERE order_no = ?", no); // 달이 바뀜
		mvc.perform(get("/api/my/claims").param("order", no).session(s)).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.claims[0].accountReason").value(containsString("휴대폰")))
				.andExpect(jsonPath("$.data.claims[0].refundAccount").doesNotExist());
		send(url, account).andExpect(status().isOk());

		PartnerUser user = partner("tread-lab");
		claims.approve(user, no, 1);
		claims.collected(user, no, 1);
		claims.inspect(user, no, 1, new PartnerClaimView.Inspect(List.of(new PartnerClaimView.InspectLine(1, 1, 1)), "CUSTOMER", null));
		assertThat(refundedTo(no)).isEqualTo("110123456789");
		assertThat(savedAccount("delivery_claim", no)).isNull();
		assertThat(jdbc.queryForObject("SELECT status FROM delivery_claim WHERE order_no = ?", String.class, no)).isEqualTo("COMPLETED");
	}

	@Test
	void 비회원도_조회한_주문의_배송지를_바꾼다() throws Exception {
		String url = "/api/my/orders/20261128000001/delivery";
		String body = "{\"recipientName\":\"손님\",\"zipcode\":\"06236\",\"address1\":\"서울 강남구 테헤란로 1\"}";
		MockHttpSession s = new MockHttpSession();
		send(s, url, body).andExpect(status().isUnauthorized());
		send(s, "/api/guest/orders/lookup", "{\"orderNo\":\"20261128000001\",\"password\":\"guest1234!\"}").andExpect(status().isOk());
		send(s, url, "{\"addressNo\":1}").andExpect(status().isBadRequest());
		send(s, url, body).andExpect(status().isOk());
		assertThat(jdbc.queryForObject("SELECT CONCAT_WS('|', actor_type, created_by) FROM order_delivery_history WHERE order_no = '20261128000001'", String.class))
				.isEqualTo("CUSTOMER|GUEST");
	}
}
