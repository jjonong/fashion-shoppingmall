package com.fashionmall.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.brand.dto.PartnerView;
import com.fashionmall.brand.service.PartnerException;
import com.fashionmall.brand.service.PartnerLoginService;
import com.fashionmall.brand.service.PartnerOrderService;
import com.fashionmall.brand.web.PartnerUser;
import com.fashionmall.member.service.MemberJoinService;
import com.fashionmall.order.dto.AddressChange;
import com.fashionmall.order.dto.CancelOrderRequest;
import com.fashionmall.order.dto.CancelView;
import com.fashionmall.order.dto.CartAddLine;
import com.fashionmall.order.dto.OrderSheet;
import com.fashionmall.order.dto.PaymentStart;
import com.fashionmall.order.service.OrderAddressService;
import com.fashionmall.order.service.OrderCancelRequestService;
import com.fashionmall.order.service.OrderPlaceService;
import com.fashionmall.order.service.OrderPricing;
import com.fashionmall.order.service.OrderSheetService;
import com.fashionmall.payment.pg.TossPaymentsClient;
import com.fashionmall.payment.service.PaymentService;

import tools.jackson.databind.json.JsonMapper;

/**
 * 브랜드 관리자 센터: 로그인(잠금·접속 기록), 주문 접수 → 상품 준비중(출고 준비) → 송장 입력 → 집하 → 배송 완료, 받는 분 열람 기록, 취소 신청 승인·거부.
 * 새 회원이 부츠(트레드 랩 · 모노웍스) + 셔츠(아뜰리에 눈 · 눈컴퍼니)를 카드로 결제. 결제사는 가짜. 브랜드 관리자 비밀번호는 기초 데이터 partner1234!
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class PartnerOrderServiceTest {

	static final String ME = "pbuyer";
	static final String IP = "198.51.100.20";

	@Autowired
	MemberJoinService joinService;
	@Autowired
	OrderSheetService sheetService;
	@Autowired
	OrderPlaceService placeService;
	@Autowired
	PaymentService paymentService;
	@Autowired
	OrderCancelRequestService cancelService;
	@Autowired
	PartnerLoginService loginService;
	@Autowired
	OrderAddressService addressService;
	@Autowired
	PartnerOrderService partner;
	@Autowired
	JdbcTemplate jdbc;

	@MockitoBean
	TossPaymentsClient toss;

	@BeforeEach
	void join() {
		given(toss.clientKey()).willReturn("test_gck_fake");
		given(toss.cancel(anyString(), anyString(), anyLong(), anyString())).willAnswer(inv -> cancelled(inv.getArgument(2)));
		joinService.join(OrderTestData.join(ME));
	}

	private static TossPaymentsClient.Result done(String orderId, long amount) {
		String json = """
				{"paymentKey":"tgen_partner_key","orderId":"%s","status":"DONE","method":"카드","totalAmount":%d,
				 "approvedAt":"2026-12-22T15:30:00+09:00",
				 "card":{"issuerCode":"41","number":"54091234****123*","installmentPlanMonths":0,"approveNo":"00088888"},
				 "easyPay":null,"virtualAccount":null,"transfer":null}""".formatted(orderId, amount);
		return new TossPaymentsClient.Result(true, JsonMapper.builder().build().readTree(json), null, null);
	}

	private static TossPaymentsClient.Result cancelled(long amount) {
		String json = """
				{"paymentKey":"tgen_partner_key","status":"PARTIAL_CANCELED",
				 "cancels":[{"transactionKey":"tcancel_partner","cancelAmount":%d,"canceledAt":"2026-12-22T16:00:00+09:00"}]}"""
				.formatted(amount);
		return new TossPaymentsClient.Result(true, JsonMapper.builder().build().readTree(json), null, null);
	}

	private String paidOrder() {
		OrderSheet sheet = sheetService.open(ME, List.of(new CartAddLine("1000501", 1, 1), new CartAddLine("1000126", 1, 1)), null);
		PaymentStart s = placeService.place(sheet, OrderTestData.place(sheet.key(), new OrderPricing.Choice(Map.of(), null, null), 0),
				"PC_WEB", IP);
		given(toss.confirm("tgen_partner_key", s.orderId(), s.amount())).willReturn(done(s.orderId(), s.amount()));
		paymentService.confirm(ME, s.orderId(), "tgen_partner_key", s.amount());
		return s.orderNo();
	}

	private PartnerUser login(String id) {
		assertThat(loginService.checkPassword(id, "partner1234!", IP, "JUnit").result()).isEqualTo(PartnerLoginService.Result.PASSWORD_OK);
		return loginService.complete(id, IP, "JUnit").user();
	}

	private String itemStatus(String orderNo, String productCode) {
		return jdbc.queryForObject("SELECT status FROM order_item WHERE order_no = ? AND product_code = ?", String.class, orderNo, productCode);
	}

	private int itemNo(String orderNo, String productCode) {
		return jdbc.queryForObject("SELECT item_no FROM order_item WHERE order_no = ? AND product_code = ?", Integer.class, orderNo, productCode);
	}

	private List<String> updates(String orderNo) {
		return jdbc.queryForList("SELECT access_detail FROM brand_user_access_log WHERE order_no = ? AND access_type = 'UPDATE' AND created_by = 'B:ms_admin' ORDER BY log_no",
				String.class, orderNo);
	}

	private int logs(String id, String type) {
		return jdbc.queryForObject("SELECT COUNT(*) FROM brand_user_access_log WHERE brand_user_id = ? AND access_type = ?", Integer.class, id,
				type);
	}

	@Test
	void 비밀번호를_5번_틀리면_30분_잠기고_접속_기록이_남는다() {
		int fails = logs("ms_admin", "LOGIN_FAIL");
		for (int i = 1; i <= 4; i++) {
			PartnerLoginService.LoginResult r = loginService.checkPassword("ms_admin", "wrong-pass", IP, "JUnit");
			assertThat(r.result()).isEqualTo(PartnerLoginService.Result.WRONG_PASSWORD);
			assertThat(r.remaining()).isEqualTo(5 - i);
		}
		assertThat(loginService.checkPassword("ms_admin", "wrong-pass", IP, "JUnit").result()).isEqualTo(PartnerLoginService.Result.LOCKED);
		// 잠긴 동안은 맞는 비밀번호도 막힘
		assertThat(loginService.checkPassword("ms_admin", "partner1234!", IP, "JUnit").result())
				.isEqualTo(PartnerLoginService.Result.LOCKED);
		assertThat(logs("ms_admin", "LOGIN_FAIL")).isEqualTo(fails + 6);
		// 퇴사 계정·없는 아이디는 같은 실패, 기록 없음
		assertThat(loginService.checkPassword("an_staff", "partner1234!", IP, "JUnit").result())
				.isEqualTo(PartnerLoginService.Result.NOT_FOUND);
		assertThat(loginService.checkPassword("nobody_here", "partner1234!", IP, "JUnit").result())
				.isEqualTo(PartnerLoginService.Result.NOT_FOUND);
	}

	@Test
	void 대표_관리자는_입점사_브랜드_전체_담당자는_담당_브랜드만() {
		int before = logs("an_admin", "LOGIN");
		PartnerUser master = login("an_admin");
		assertThat(master.brandIds()).containsExactly("atelier-noon", "sora-studio");
		assertThat(master.sellerName()).isNotBlank();
		assertThat(logs("an_admin", "LOGIN")).isEqualTo(before + 1);
		PartnerUser staff = login("ss_admin");
		assertThat(staff.brandIds()).containsExactly("sora-studio");
		assertThat(partner.dashboard(staff, null).settle()).isNull(); // 정산은 대표 관리자만
	}

	@Test
	void 주문_접수부터_배송_완료까지() {
		String orderNo = paidOrder();
		PartnerUser mono = login("ms_admin");
		PartnerUser noon = login("an_admin");
		int newBefore = partner.dashboard(mono, null).counts().newOrders();

		// 모노웍스는 부츠만 보임, 신규 주문
		PartnerView.OrderPage page = partner.orders(mono, null, "NEW", orderNo, 1);
		assertThat(page.rows()).hasSize(1);
		PartnerView.OrderRow row = page.rows().get(0);
		assertThat(row.brandId()).isEqualTo("tread-lab");
		assertThat(row.items()).extracting(PartnerView.Item::productCode).containsExactly("1000501");
		assertThat(row.canPrepare()).isTrue();
		assertThat(row.recipientPhone()).isEqualTo("010-****-3333");
		assertThat(newBefore).isGreaterThanOrEqualTo(1);

		// 다른 입점사 브랜드는 처리할 수 없음
		assertThatThrownBy(() -> partner.prepare(noon, orderNo, "tread-lab")).isInstanceOf(PartnerException.NotFound.class);

		int shipmentNo = partner.prepare(mono, orderNo, "tread-lab");
		assertThat(itemStatus(orderNo, "1000501")).isEqualTo("PREPARING");
		assertThat(itemStatus(orderNo, "1000126")).isEqualTo("ORDERED"); // 다른 브랜드 상품은 그대로
		assertThat(jdbc.queryForObject("SELECT status FROM delivery_shipment WHERE order_no = ? AND shipment_no = ?", String.class, orderNo,
				shipmentNo)).isEqualTo("READY");
		assertThatThrownBy(() -> partner.prepare(mono, orderNo, "tread-lab")).hasMessageContaining("주문 접수 상태인 상품이 없습니다");

		assertThatThrownBy(() -> partner.invoice(mono, orderNo, shipmentNo, "CJ", "12-34")).hasMessageContaining("숫자 8~20자리");
		partner.invoice(mono, orderNo, shipmentNo, "CJ", "6000-1234-5678");
		PartnerView.OrderRow invoiced = partner.orders(mono, null, "INVOICED", orderNo, 1).rows().get(0);
		assertThat(invoiced.shipments().get(0).invoiceNo()).isEqualTo("600012345678");
		assertThat(invoiced.shipments().get(0).carrierName()).isEqualTo("CJ대한통운");
		assertThat(itemStatus(orderNo, "1000501")).isEqualTo("PREPARING"); // 배송 대기는 출고에서만 구분

		assertThatThrownBy(() -> partner.demoDeliver(mono, orderNo, shipmentNo)).hasMessageContaining("배송중인 출고만");
		partner.demoPickup(mono, orderNo, shipmentNo);
		assertThat(itemStatus(orderNo, "1000501")).isEqualTo("SHIPPING");
		assertThatThrownBy(() -> partner.invoice(mono, orderNo, shipmentNo, "CJ", "600012345679")).hasMessageContaining("배송이 시작된");
		partner.demoDeliver(mono, orderNo, shipmentNo);
		assertThat(itemStatus(orderNo, "1000501")).isEqualTo("DELIVERED");
		assertThat(jdbc.queryForList("SELECT event_type FROM delivery_tracking WHERE order_no = ? ORDER BY tracking_no", String.class, orderNo))
				.containsExactly("PICKED_UP", "DELIVERED");
		assertThat(jdbc.queryForList(
				"SELECT CONCAT(status, ':', actor_type) FROM order_item_history WHERE order_no = ? AND item_no = ? ORDER BY history_no",
				String.class, orderNo, itemNo(orderNo, "1000501"))).containsExactly("ORDERED:CUSTOMER", "PREPARING:BRAND", "SHIPPING:SYSTEM",
						"DELIVERED:SYSTEM");
	}

	@Test
	void 받는_분_연락처를_열면_접속_기록() {
		String orderNo = paidOrder();
		PartnerUser mono = login("ms_admin");
		int before = logs("ms_admin", "VIEW");
		PartnerView.Receiver r = partner.receiver(mono, orderNo, IP, "JUnit");
		assertThat(r.recipientPhone()).isEqualTo("010-2222-3333");
		assertThat(r.address1()).isEqualTo("서울 성동구 왕십리로 50");
		assertThat(logs("ms_admin", "VIEW")).isEqualTo(before + 1);
		assertThat(jdbc.queryForObject("SELECT order_no FROM brand_user_access_log WHERE brand_user_id = 'ms_admin' ORDER BY log_no DESC LIMIT 1",
				String.class)).isEqualTo(orderNo);
		// 맡지 않은 입점사 주문은 볼 수 없음
		assertThatThrownBy(() -> partner.receiver(login("hb_admin"), orderNo, IP, "JUnit")).isInstanceOf(PartnerException.NotFound.class);
	}

	@Test
	void 상품_준비중에_온_취소_신청을_승인하면_환불하고_출고를_지운다() {
		String orderNo = paidOrder();
		PartnerUser mono = login("ms_admin");
		int shipmentNo = partner.prepare(mono, orderNo, "tread-lab");
		int stock = jdbc.queryForObject("SELECT stock_qty FROM product_option_stock WHERE product_code = '1000501' AND option_no = 1",
				Integer.class);
		int boots = itemNo(orderNo, "1000501");
		CancelView.Done d = cancelService.request(ME,
				new CancelOrderRequest(orderNo, List.of(new CancelOrderRequest.Pick(boots, 1)), "CHANGE_MIND", null, null));
		assertThat(d.completed()).isFalse();
		int requestNo = d.parts().get(0).cancelRequestNo();

		// 처리 전 취소 신청이 있으면 송장을 넣을 수 없음
		assertThatThrownBy(() -> partner.invoice(mono, orderNo, shipmentNo, "CJ", "600012345678")).hasMessageContaining("취소 신청을 먼저");
		PartnerView.CancelPage cancels = partner.cancels(mono, null, null);
		assertThat(cancels.requests()).anyMatch(c -> c.orderNo().equals(orderNo) && c.cancelRequestNo() == requestNo);
		// 다른 입점사는 승인할 수 없음
		assertThatThrownBy(() -> partner.approveCancel(login("an_admin"), orderNo, requestNo)).isInstanceOf(PartnerException.NotFound.class);

		CancelView.Part p = partner.approveCancel(mono, orderNo, requestNo);
		assertThat(updates(orderNo)).containsExactly("상품 준비중 처리", "취소 신청 " + requestNo + "번 승인·환불");
		assertThat(p.completed()).isTrue();
		assertThat(p.refundAmount()).isEqualTo(239_000 + 3_000); // 브랜드 상품을 다 취소해 배송비까지
		assertThat(itemStatus(orderNo, "1000501")).isEqualTo("CANCELLED");
		assertThat(jdbc.queryForObject("SELECT status FROM order_cancel_request WHERE order_no = ? AND cancel_request_no = ?", String.class,
				orderNo, requestNo)).isEqualTo("COMPLETED");
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM delivery_shipment WHERE order_no = ?", Integer.class, orderNo)).isZero();
		assertThat(jdbc.queryForObject("SELECT stock_qty FROM product_option_stock WHERE product_code = '1000501' AND option_no = 1",
				Integer.class)).isEqualTo(stock + 1);
		assertThat(jdbc.queryForList("SELECT CONCAT(action_type, ':', actor_type) FROM order_cancel_request_history "
				+ "WHERE order_no = ? AND cancel_request_no = ? ORDER BY history_no", String.class, orderNo, requestNo))
				.containsExactly("REQUEST:CUSTOMER", "COMPLETE:BRAND", "REFUND_COMPLETE:SYSTEM", "STOCK_RESTORE:SYSTEM");
		assertThatThrownBy(() -> partner.approveCancel(mono, orderNo, requestNo)).hasMessageContaining("이미 처리된");
	}

	@Test
	void 취소_신청을_거부하면_사유가_남고_송장을_넣을_수_있다() {
		String orderNo = paidOrder();
		PartnerUser mono = login("ms_admin");
		int shipmentNo = partner.prepare(mono, orderNo, "tread-lab");
		int boots = itemNo(orderNo, "1000501");
		int requestNo = cancelService.request(ME,
				new CancelOrderRequest(orderNo, List.of(new CancelOrderRequest.Pick(boots, 1)), "CHANGE_MIND", null, null)).parts().get(0)
				.cancelRequestNo();
		assertThatThrownBy(() -> partner.rejectCancel(mono, orderNo, requestNo, " ")).hasMessageContaining("거부 사유");
		assertThat(updates(orderNo)).containsExactly("상품 준비중 처리"); // 처리하지 못하면 기록도 없음
		partner.rejectCancel(mono, orderNo, requestNo, "이미 포장을 마쳐 오늘 출고됩니다. 받으신 뒤 반품해 주세요.");
		assertThat(jdbc.queryForObject("SELECT CONCAT(status, '|', reject_reason) FROM order_cancel_request WHERE order_no = ? AND cancel_request_no = ?",
				String.class, orderNo, requestNo)).startsWith("REJECTED|이미 포장");
		assertThat(updates(orderNo)).last().isEqualTo("취소 신청 " + requestNo + "번 거부");
		partner.invoice(mono, orderNo, shipmentNo, "HANJIN", "520011112222");
		assertThat(updates(orderNo)).last().isEqualTo("출고 " + shipmentNo + "번 송장 입력");
		assertThat(itemStatus(orderNo, "1000501")).isEqualTo("PREPARING");
	}

	@Test
	void 배송지가_바뀌면_새_주소를_열어_본_뒤에만_송장을_넣는다() {
		String orderNo = paidOrder();
		PartnerUser u = login("ms_admin");
		int ship = partner.prepare(u, orderNo, "tread-lab");
		partner.receiver(u, orderNo, IP, "JUnit");
		addressService.change(ME, orderNo, new AddressChange(null, "새 받는 분", "", "06236", "서울 강남구 테헤란로 1", null, null));
		assertThat(partner.orders(u, null, null, orderNo, 1).rows().get(0).addressChangedAt()).isNotNull();
		assertThatThrownBy(() -> partner.invoice(u, orderNo, ship, "CJ", "612345678901")).isInstanceOf(PartnerException.class)
				.hasMessageContaining("배송지를 변경했습니다");
		// 다른 입점사가 열어 본 것은 상관없음
		partner.receiver(login("an_admin"), orderNo, IP, "JUnit");
		jdbc.update("UPDATE order_delivery_history SET created_at = created_at - INTERVAL 1 MINUTE WHERE order_no = ?", orderNo);
		jdbc.update("UPDATE brand_user_access_log SET created_at = created_at - INTERVAL 2 MINUTE WHERE order_no = ? AND brand_user_id = 'ms_admin'", orderNo);
		assertThatThrownBy(() -> partner.invoice(u, orderNo, ship, "CJ", "612345678901")).isInstanceOf(PartnerException.class);
		assertThat(partner.receiver(u, orderNo, IP, "JUnit").recipientName()).isEqualTo("새 받는 분");
		partner.invoice(u, orderNo, ship, "CJ", "612345678901");
		// 한 브랜드라도 송장을 넣으면 더는 바꿀 수 없음
		assertThatThrownBy(() -> addressService.change(ME, orderNo, new AddressChange(null, "또 바꿈", "", "06236", "서울 강남구 테헤란로 2", null, null)))
				.isInstanceOf(com.fashionmall.order.service.OrderException.class).hasMessageContaining("송장");
	}
}
