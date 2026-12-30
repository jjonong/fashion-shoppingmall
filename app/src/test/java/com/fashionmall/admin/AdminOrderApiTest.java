package com.fashionmall.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.admin.service.AdminLoginService;
import com.fashionmall.admin.web.AdminSession;
import com.fashionmall.common.crypto.PersonalDataCrypto;
import com.fashionmall.delivery.dto.ClaimRequest;
import com.fashionmall.delivery.service.ClaimService;
import com.fashionmall.order.dto.CancelOrderRequest;
import com.fashionmall.order.service.OrderCancelRequestService;
import com.fashionmall.payment.pg.TossPaymentsClient;

import tools.jackson.databind.json.JsonMapper;

/** 운영자 주문 처리: 찾기·상세·가림 해제, 상품 취소, 취소 신청, 퇴점 브랜드의 반품·교환. 결제사는 가짜 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminOrderApiTest {

	/** haeun21, 메종 포리 159,000원 1개, 상품 준비중, 카드 */
	private static final String PREPARING = "20261129000001";
	/** doha90, 아뜰리에 눈 코트 398,000원 1벌, 배송 완료, 카드 */
	private static final String DELIVERED = "20261117000001";
	private static final String GUEST = "20261128000001";

	@Autowired
	MockMvc mvc;
	@Autowired
	JdbcTemplate jdbc;
	@Autowired
	PersonalDataCrypto crypto;
	@Autowired
	AdminSession adminSession;
	@Autowired
	AdminLoginService adminLoginService;
	@Autowired
	ClaimService claims;
	@Autowired
	OrderCancelRequestService cancels;

	@MockitoBean
	TossPaymentsClient toss;

	@BeforeEach
	void setUp() {
		given(toss.clientKey()).willReturn("test_gck_fake");
		given(toss.cancel(anyString(), anyString(), anyLong(), anyString())).willAnswer(inv -> new TossPaymentsClient.Result(true,
				JsonMapper.builder().build().readTree("""
						{"status":"PARTIAL_CANCELED","cancels":[{"transactionKey":"tc_%s","cancelAmount":%d,"canceledAt":"2026-12-23T16:00:00+09:00"}]}"""
						.formatted(Integer.toHexString(inv.getArgument(3).hashCode()), (Long) inv.getArgument(2))), null, null));
	}

	private MockHttpSession admin(String id) {
		jdbc.update("UPDATE admin_user SET otp_secret_enc = ? WHERE admin_id = ?", crypto.encrypt("GEZDGNBVGY3TQOJQ"), id);
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.setSession(new MockHttpSession());
		adminSession.start(request, adminLoginService.current(id));
		return (MockHttpSession) request.getSession();
	}

	private ResultActions send(MockHttpSession s, String path, String json) throws Exception {
		return mvc.perform(post("/api/admin" + path).session(s).contentType(MediaType.APPLICATION_JSON).content(json.replace('\'', '"')));
	}

	private ResultActions read(MockHttpSession s, String path) throws Exception {
		return mvc.perform(get("/api/admin" + path).session(s));
	}

	private void bad(ResultActions r, String message) throws Exception {
		r.andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", containsString(message)));
	}

	private void ok(ResultActions r, String message) throws Exception {
		r.andExpect(status().isOk()).andExpect(jsonPath("$.message", containsString(message)));
	}

	private String one(String sql, Object... args) {
		return jdbc.queryForObject(sql, String.class, args);
	}

	private String lastLog(String adminId) {
		return one("SELECT CONCAT_WS('|', access_type, member_id, order_no, access_detail) FROM admin_access_log WHERE admin_id = ? ORDER BY log_no DESC LIMIT 1",
				adminId);
	}

	private int stock(String product, int option) {
		return jdbc.queryForObject("SELECT stock_qty FROM product_option_stock WHERE product_code = ? AND option_no = ?", Integer.class, product, option);
	}

	private static String pick(int qty, String type, String reason) {
		return "{'brandId':'maison-pori','lines':[{'itemNo':1,'quantity':" + qty + "}],'reasonType':'" + type + "','reason':'" + reason + "'}";
	}

	// ---------------------------------------------------------------- 권한 · 찾기 · 상세

	@Test
	void 주문_처리_권한이_없으면_모든_주소가_막힌다() throws Exception {
		MockHttpSession md = admin("md_admin");
		send(md, "/orders/search", "{}").andExpect(status().isForbidden());
		send(md, "/orders/" + PREPARING + "/view", "{}").andExpect(status().isForbidden());
		send(md, "/orders/" + PREPARING + "/cancel", pick(1, "ADMIN", "x")).andExpect(status().isForbidden());
		send(md, "/claims/" + DELIVERED + "/1/approve", "{'why':'x'}").andExpect(status().isForbidden());
		send(md, "/claims/" + DELIVERED + "/1/pickup", "{'reason':'x'}").andExpect(status().isForbidden());
		read(md, "/claims").andExpect(status().isForbidden());
		read(md, "/cancels").andExpect(status().isForbidden());
	}

	@Test
	void 주문은_번호_회원_휴대폰_카드_승인번호_송장으로_찾고_이름은_가린다() throws Exception {
		MockHttpSession s = admin("cs_admin");
		send(s, "/orders/search", "{'q':'20261117'}").andExpect(jsonPath("$.total").value(1)).andExpect(jsonPath("$.rows[0].ordererName").value("윤*하"))
				.andExpect(jsonPath("$.rows[0].memberId").value("doha90"));
		send(s, "/orders/search", "{'q':'20261117000001-1'}").andExpect(jsonPath("$.total").value(1));
		send(s, "/orders/search", "{'q':'doha90'}").andExpect(jsonPath("$.total").value(3));
		send(s, "/orders/search", "{'q':'doha9'}").andExpect(jsonPath("$.total").value(0));
		send(s, "/orders/search", "{'q':'30012345'}").andExpect(jsonPath("$.rows[0].orderNo").value("20261120000001"));
		send(s, "/orders/search", "{'q':'6000-0900-0027'}").andExpect(jsonPath("$.rows[0].orderNo").value(DELIVERED));
		jdbc.update("UPDATE orders SET orderer_phone_hash = ? WHERE order_no = ?", crypto.hmac("01077778888"), DELIVERED);
		send(s, "/orders/search", "{'q':'010-7777-8888'}").andExpect(jsonPath("$.total").value(1));
		send(s, "/orders/search", "{'q':'010-7777-888'}").andExpect(jsonPath("$.total").value(0));
		send(s, "/orders/search", "{'status':'CANCELLED'}").andExpect(jsonPath("$.total").value(0));
	}

	@Test
	void 상세는_가려서_보이고_가림_해제는_사유와_함께_기록에_남는다() throws Exception {
		MockHttpSession s = admin("cs_admin");
		String body = send(s, "/orders/" + DELIVERED + "/view", "{}").andExpect(status().isOk()).andExpect(jsonPath("$.ordererEmail").value("do***@example.com"))
				.andExpect(jsonPath("$.cancellable").isEmpty()).andExpect(jsonPath("$.histories").isNotEmpty())
				.andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		String address = one("SELECT address1 FROM order_delivery WHERE order_no = ?", DELIVERED);
		assertThat(body).doesNotContain("윤도하").doesNotContain("doha90@example.com").doesNotContain(address);
		assertThat(lastLog("cs_admin")).isEqualTo("VIEW|doha90|" + DELIVERED + "|주문 상세 조회");

		bad(send(s, "/orders/" + DELIVERED + "/unmask", "{'reason':' '}"), "사유");
		send(s, "/orders/" + DELIVERED + "/unmask", "{'reason':'배송지 문의'}").andExpect(jsonPath("$.ordererName").value("윤도하"))
				.andExpect(jsonPath("$.address1").value(address));
		assertThat(lastLog("cs_admin")).startsWith("UNMASK|doha90|" + DELIVERED).endsWith("사유: 배송지 문의");
		send(s, "/orders/20990101000001/view", "{}").andExpect(status().isNotFound());
		send(s, "/orders/" + GUEST + "/view", "{}").andExpect(jsonPath("$.guest").value(true)).andExpect(jsonPath("$.cancellable[0].quantity").value(1));
	}

	// ---------------------------------------------------------------- 운영자 취소

	@Test
	void 상품_준비중이어도_운영자는_바로_취소하고_환불한다() throws Exception {
		MockHttpSession s = admin("cs_admin");
		String path = "/orders/" + PREPARING + "/cancel";
		int before = stock("1000601", 1);
		bad(send(s, path, pick(1, "OUT_OF_STOCK", " ")), "사유");
		bad(send(s, path, pick(1, "RETURN", "x")), "취소 사유를 골라");
		bad(send(s, path, pick(2, "OUT_OF_STOCK", "x")), "1~1개");
		send(s, path + "/estimate", pick(1, "OUT_OF_STOCK", "")).andExpect(jsonPath("$.refundAmount").value(159000));
		verify(toss, never()).cancel(anyString(), anyString(), anyLong(), anyString());

		ok(send(s, path, pick(1, "OUT_OF_STOCK", "브랜드 재고 없음")), "159,000원");
		assertThat(one("SELECT CONCAT_WS('|', requester_type, cancel_reason_type, cancel_reason, is_approval_required, status, created_by) FROM order_cancel_request WHERE order_no = ?", PREPARING))
				.isEqualTo("ADMIN|OUT_OF_STOCK|브랜드 재고 없음|N|COMPLETED|A:cs_admin");
		assertThat(one("SELECT CONCAT_WS('|', status, updated_by) FROM orders WHERE order_no = ?", PREPARING)).isEqualTo("CANCELLED|A:cs_admin");
		assertThat(one("SELECT CONCAT_WS('|', status, actor_type, reason) FROM order_item_history WHERE order_no = ? ORDER BY history_no DESC LIMIT 1", PREPARING))
				.isEqualTo("CANCELLED|ADMIN|운영자 주문 취소 · 브랜드 재고 없음");
		assertThat(one("SELECT SUM(amount) FROM payment WHERE order_no = ? AND status = 'COMPLETED'", PREPARING)).isEqualTo("0");
		assertThat(one("SELECT COUNT(*) FROM delivery_shipment WHERE order_no = ?", PREPARING)).isEqualTo("0");
		assertThat(stock("1000601", 1)).isEqualTo(before + 1);
		assertThat(lastLog("cs_admin")).isEqualTo("UPDATE|haeun21|" + PREPARING + "|상품 취소 (취소 신청 1번). 사유: 브랜드 재고 없음");
		bad(send(s, path, pick(1, "OUT_OF_STOCK", "또")), "이미 취소된");
	}

	@Test
	void 품절_취소는_무료_배송이_깨져도_배송비를_빼지_않는다() throws Exception {
		MockHttpSession s = admin("cs_admin");
		jdbc.update("UPDATE order_item SET quantity = 2 WHERE order_no = ?", PREPARING);
		jdbc.update("UPDATE payment SET amount = 318000 WHERE order_no = ?", PREPARING);
		jdbc.update("UPDATE brand_shipping_policy SET free_shipping_min_amount = 200000 WHERE brand_id = 'maison-pori'");
		String path = "/orders/" + PREPARING + "/cancel";
		send(s, path + "/estimate", pick(1, "CHANGE_MIND", "")).andExpect(jsonPath("$.shippingDeduct").value(3000)).andExpect(jsonPath("$.refundAmount").value(156000));
		send(s, path + "/estimate", pick(1, "OUT_OF_STOCK", "")).andExpect(jsonPath("$.shippingDeduct").value(0)).andExpect(jsonPath("$.refundAmount").value(159000));
		ok(send(s, path, pick(1, "OUT_OF_STOCK", "1개만 품절")), "159,000원");
		assertThat(one("SELECT status FROM orders WHERE order_no = ?", PREPARING)).isEqualTo("PAID");
		assertThat(one("SELECT quantity FROM delivery_shipment_item WHERE order_no = ?", PREPARING)).isEqualTo("1");
	}

	@Test
	void 송장을_넣은_상품은_운영자도_취소할_수_없다() throws Exception {
		jdbc.update("UPDATE delivery_shipment SET status = 'INVOICED', carrier_code = 'CJ', invoice_no = '612345678901', invoiced_at = NOW() WHERE order_no = ?", PREPARING);
		bad(send(admin("cs_admin"), "/orders/" + PREPARING + "/cancel", pick(1, "ADMIN", "고객 요청")), "송장이 입력되어");
	}

	@Test
	void 계좌로_환불하는_비회원_주문은_적은_계좌로_환불한다() throws Exception {
		MockHttpSession s = admin("cs_admin");
		jdbc.update("UPDATE payment SET pay_method = 'VIRTUAL_ACCOUNT', easy_pay_provider = NULL WHERE order_no = ?", GUEST);
		send(s, "/orders/" + GUEST + "/view", "{}").andExpect(jsonPath("$.accountReason", containsString("가상계좌")));
		String body = "{'brandId':'mono-shoes','lines':[{'itemNo':1,'quantity':1}],'reasonType':'CHANGE_MIND','reason':'전화 요청'";
		bad(send(s, "/orders/" + GUEST + "/cancel", body + "}"), "환불 계좌를 입력");
		ok(send(s, "/orders/" + GUEST + "/cancel", body + ",'account':{'bankCode':'020','accountNo':'1002-123-456789','holder':'김손님'}}"), "환불");
		assertThat(one("SELECT CONCAT_WS('|', refund_method, bank_code, account_holder) FROM payment WHERE order_no = ? AND tx_type = 'CANCEL'", GUEST))
				.isEqualTo("ACCOUNT_TRANSFER|020|김손님");
		verify(toss, never()).cancel(anyString(), anyString(), anyLong(), anyString());
	}

	@Test
	void 결제_전_주문은_사유를_남기고_취소한다() throws Exception {
		MockHttpSession s = admin("cs_admin");
		bad(send(s, "/orders/" + PREPARING + "/cancel-unpaid", "{'reason':'고객 요청'}"), "그 사이 결제한");
		jdbc.update("UPDATE payment SET status = 'WAITING', completed_at = NULL WHERE order_no = ?", PREPARING);
		jdbc.update("UPDATE orders SET status = 'PAYMENT_WAITING', paid_at = NULL WHERE order_no = ?", PREPARING);
		int before = stock("1000601", 1);
		ok(send(s, "/orders/" + PREPARING + "/cancel-unpaid", "{'reason':'고객 요청'}"), "취소");
		assertThat(one("SELECT status FROM orders WHERE order_no = ?", PREPARING)).isEqualTo("CANCELLED");
		assertThat(stock("1000601", 1)).isEqualTo(before + 1);
		assertThat(one("SELECT CONCAT_WS('|', actor_type, reason) FROM product_stock_history WHERE order_no = ? ORDER BY created_at DESC, history_no DESC LIMIT 1", PREPARING))
				.isEqualTo("ADMIN|운영자 취소 · 고객 요청");
	}

	// ---------------------------------------------------------------- 취소 신청

	private int requestCancel() {
		return cancels.request("haeun21", new CancelOrderRequest(PREPARING, List.of(new CancelOrderRequest.Pick(1, 1)), "CHANGE_MIND", null, null))
				.cancelRequestNo();
	}

	@Test
	void 브랜드_대신_취소_신청을_승인하거나_거부한다() throws Exception {
		MockHttpSession s = admin("cs_admin");
		String path = "/cancels/" + PREPARING + "/" + requestCancel();
		read(s, "/cancels").andExpect(jsonPath("$.requests.length()").value(1));
		bad(send(s, path + "/reject", "{'reason':''}"), "사유");
		ok(send(s, path + "/reject", "{'reason':'이미 포장했습니다'}"), "거부");
		assertThat(one("SELECT CONCAT_WS('|', actor_type, reason, created_by) FROM order_cancel_request_history WHERE order_no = ? AND action_type = 'REJECT'", PREPARING))
				.isEqualTo("ADMIN|이미 포장했습니다|A:cs_admin");

		path = "/cancels/" + PREPARING + "/" + requestCancel();
		bad(send(s, path + "/approve", "{}"), "사유");
		ok(send(s, path + "/approve", "{'reason':'브랜드 응답 없음'}"), "159,000원");
		assertThat(one("SELECT CONCAT_WS('|', actor_type, reason) FROM order_cancel_request_history WHERE order_no = ? AND action_type = 'COMPLETE'", PREPARING))
				.isEqualTo("ADMIN|브랜드 응답 없음");
		bad(send(s, path + "/approve", "{'reason':'또'}"), "이미 처리된");
		send(s, "/orders/" + PREPARING + "/view", "{}").andExpect(jsonPath("$.cancels.length()").value(2));
	}

	// ---------------------------------------------------------------- 퇴점 브랜드의 반품 · 교환

	/** 구매 확정 뒤 브랜드가 퇴점하고 관리자도 퇴사 */
	private void closeBrand() {
		jdbc.update("UPDATE delivery_shipment SET delivered_at = NOW() - INTERVAL 20 DAY WHERE order_no = ?", DELIVERED);
		jdbc.update("UPDATE order_item SET status = 'CONFIRMED', confirmed_at = NOW() - INTERVAL 13 DAY WHERE order_no = ?", DELIVERED);
		jdbc.update("UPDATE brand SET status = 'CLOSED', closed_at = NOW() WHERE brand_id = 'atelier-noon'");
	}

	private String request(String type, Integer option) {
		int no = claims.request("doha90", new ClaimRequest(DELIVERED, 1, type, 1, "DEFECT", "단추가 떨어짐", option, "PICKUP", null, null, null, null, null))
				.claimNo();
		return "/claims/" + DELIVERED + "/" + no;
	}

	private List<String> steps() {
		return jdbc.queryForList("SELECT CONCAT(status, ':', actor_type) FROM delivery_claim_history WHERE order_no = ? ORDER BY history_no", String.class,
				DELIVERED);
	}

	@Test
	void 퇴점한_브랜드의_반품을_운영자가_끝까지_처리한다() throws Exception {
		MockHttpSession s = admin("op_admin");
		read(s, "/claims?closed=true").andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0));
		closeBrand();
		String path = request("RETURN", null);
		read(s, "/claims?closed=true&status=TODO").andExpect(jsonPath("$.total").value(1)).andExpect(jsonPath("$.claims[0].pickupName").value("윤*하"));
		read(s, "/dashboard").andExpect(jsonPath("$.todos[?(@.code == 'CLOSED_CLAIM')].count").value(1));
		send(s, path + "/pickup", "{'reason':'회수 예약'}").andExpect(jsonPath("$.name").value("윤도하"));
		assertThat(lastLog("op_admin")).startsWith("UNMASK|doha90|");

		bad(send(s, path + "/approve", "{}"), "사유");
		ok(send(s, path + "/approve", "{'why':'퇴점 브랜드 대신 처리'}"), "승인했습니다");
		ok(send(s, path + "/pickup-invoice", "{'why':'퇴점 브랜드 대신 처리','carrierCode':'CJ','invoiceNo':'612345678901'}"), "송장");
		ok(send(s, path + "/collected", "{'why':'퇴점 브랜드 대신 처리'}"), "입고");
		String lines = "'lines':[{'itemNo':1,'acceptedQuantity':1,'restockQty':0}],'faultType':'SELLER'";
		send(s, path + "/estimate", "{" + lines + "}").andExpect(jsonPath("$.refundAmount").value(398000));
		ok(send(s, path + "/inspect", "{'why':'불량 확인'," + lines + "}"), "398,000원");

		assertThat(steps()).containsExactly("REQUESTED:CUSTOMER", "COLLECTING:ADMIN", "COLLECTED:ADMIN", "COMPLETED:ADMIN");
		assertThat(one("SELECT reason FROM delivery_claim_history WHERE order_no = ? AND status = 'COMPLETED'", DELIVERED)).endsWith(" · 불량 확인");
		assertThat(one("SELECT CONCAT_WS('|', status, actor_type, created_by) FROM order_item_history WHERE order_no = ? ORDER BY history_no DESC LIMIT 1", DELIVERED))
				.isEqualTo("RETURNED|ADMIN|A:op_admin");
		assertThat(lastLog("op_admin")).isEqualTo("UPDATE|doha90|" + DELIVERED + "|반품·교환 신청 1번 검수. 사유: 불량 확인");
		assertThat(one("SELECT COUNT(*) FROM brand_user_access_log WHERE order_no = ? AND access_type = 'UPDATE' AND created_at > NOW() - INTERVAL 1 MINUTE", DELIVERED)).isEqualTo("0");
		send(s, path + "/nothing", "{'why':'x'}").andExpect(status().isNotFound());
	}

	@Test
	void 퇴점한_브랜드의_교환은_재배송까지_운영자가_한다() throws Exception {
		MockHttpSession s = admin("op_admin");
		closeBrand();
		String path = request("EXCHANGE", 6);
		int before = stock("1000123", 6);
		send(s, path + "/invoice", "{'why':'x','carrierCode':'CJ','invoiceNo':'612345678902'}").andExpect(status().isNotFound());
		ok(send(s, path + "/approve", "{'why':'대신 처리'}"), "재고를 확보");
		assertThat(stock("1000123", 6)).isEqualTo(before - 1);
		assertThat(one("SELECT CONCAT_WS('|', actor_type, created_by) FROM product_stock_history WHERE order_no = ? AND change_type = 'EXCHANGE'", DELIVERED))
				.isEqualTo("ADMIN|A:op_admin");
		ok(send(s, path + "/collected", "{'why':'대신 처리'}"), "입고");
		ok(send(s, path + "/inspect", "{'why':'대신 처리','lines':[{'itemNo':1,'acceptedQuantity':1,'restockQty':0}]}"), "재배송");
		ok(send(s, path + "/invoice", "{'why':'대신 처리','carrierCode':'CJ','invoiceNo':'612345678902'}"), "송장");
		ok(send(s, path + "/demo-pickup", "{}"), "집하");
		ok(send(s, path + "/demo-deliver", "{}"), "배송 완료");
		assertThat(steps()).containsExactly("REQUESTED:CUSTOMER", "COLLECTING:ADMIN", "COLLECTED:ADMIN", "RESHIPPING:ADMIN", "COMPLETED:SYSTEM");
	}

	@Test
	void 반품_거부는_거부_사유가_처리_사유가_된다() throws Exception {
		MockHttpSession s = admin("cs_admin");
		closeBrand();
		String path = request("RETURN", null);
		bad(send(s, path + "/reject", "{'why':'x'}"), "사유");
		ok(send(s, path + "/reject", "{'reason':'사진에서 불량을 확인할 수 없음'}"), "거부했습니다");
		assertThat(one("SELECT CONCAT_WS('|', reject_reason, (SELECT CONCAT(h.actor_type, '|', h.reason) FROM delivery_claim_history h WHERE h.order_no = c.order_no AND h.status = 'REJECTED')) FROM delivery_claim c WHERE c.order_no = ?", DELIVERED))
				.isEqualTo("사진에서 불량을 확인할 수 없음|ADMIN|사진에서 불량을 확인할 수 없음");
	}

	// ---------------------------------------------------------------- 배송지 변경

	@Test
	void 고객_요청으로_배송지를_바꾸고_예전_주소는_가림을_풀어야_보인다() throws Exception {
		String body = "{'zipcode':'06236','address1':'서울 강남구 테헤란로 1','address2':'3층','reason':'전화 요청'}";
		send(admin("md_admin"), "/orders/" + GUEST + "/address", body).andExpect(status().isForbidden());
		MockHttpSession s = admin("cs_admin");
		String before = one("SELECT address1 FROM order_delivery WHERE order_no = ?", GUEST);
		String who = one("SELECT CONCAT(recipient_name, recipient_phone_enc) FROM order_delivery WHERE order_no = ?", GUEST);
		bad(send(s, "/orders/" + GUEST + "/address", body.replace("전화 요청", "")), "사유");
		bad(send(s, "/orders/" + DELIVERED + "/address", body), "송장");
		bad(send(s, "/orders/" + GUEST + "/address", body.replace("06236", "63002")), "도서산간");
		send(s, "/orders/20990101000001/address", body).andExpect(status().isNotFound());
		ok(send(s, "/orders/" + GUEST + "/address", body), "변경했습니다");
		assertThat(one("SELECT CONCAT(recipient_name, recipient_phone_enc) FROM order_delivery WHERE order_no = ?", GUEST)).isEqualTo(who);
		assertThat(one("SELECT CONCAT_WS('|', actor_type, reason, created_by) FROM order_delivery_history WHERE order_no = ?", GUEST)).isEqualTo("ADMIN|전화 요청|A:cs_admin");
		assertThat(one("SELECT access_detail FROM admin_access_log WHERE admin_id = 'cs_admin' ORDER BY log_no DESC LIMIT 1")).isEqualTo("배송지 변경. 사유: 전화 요청");
		String view = send(s, "/orders/" + GUEST + "/view", "{}").andExpect(jsonPath("$.histories[0].kind").value("ADDRESS"))
				.andExpect(jsonPath("$.order.delivery.changedAt").isString()).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		assertThat(view).doesNotContain(before).doesNotContain("테헤란로 1");
		send(s, "/orders/" + GUEST + "/unmask", "{'reason':'확인'}").andExpect(jsonPath("$.previous[0].address1").value(before));
	}
}
