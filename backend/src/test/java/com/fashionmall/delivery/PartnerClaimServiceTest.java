package com.fashionmall.delivery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.brand.dto.PartnerClaimView;
import com.fashionmall.brand.dto.SettlementRows;
import com.fashionmall.brand.mapper.SettlementMapper;
import com.fashionmall.brand.service.PartnerClaimService;
import com.fashionmall.brand.service.PartnerException;
import com.fashionmall.brand.service.PartnerLoginService;
import com.fashionmall.brand.service.PartnerOrderService;
import com.fashionmall.brand.web.PartnerUser;
import com.fashionmall.delivery.dto.ClaimRequest;
import com.fashionmall.delivery.dto.ClaimView;
import com.fashionmall.delivery.service.ClaimService;
import com.fashionmall.order.dto.PayMethodPick;
import com.fashionmall.order.service.MyOrderService;
import com.fashionmall.order.service.OrderException;
import com.fashionmall.payment.pg.TossPaymentsClient;
import com.fashionmall.payment.service.PaymentService;

import tools.jackson.databind.json.JsonMapper;

/**
 * 브랜드 관리자 센터 반품·교환: 승인 → 입고 → 검수 → 환불(반품)/재배송(교환), 거부, 품절 전환.
 * 기초 데이터 doha90의 코트 1벌(아뜰리에 눈, 옵션 5, 398,000원 카드, 무료 배송) + 수량·쿠폰은 테스트 안에서 바꿈. 결제사는 가짜.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class PartnerClaimServiceTest {

	static final String ORDER = "20261117000001";
	static final String COAT = "1000123";
	static final String IP = "198.51.100.30";

	@Autowired
	PartnerClaimService partner;
	@Autowired
	PartnerOrderService partnerOrders;
	@Autowired
	PartnerLoginService loginService;
	@Autowired
	com.fashionmall.brand.service.SettlementService settlements;
	@Autowired
	SettlementMapper settlementMapper;
	@Autowired
	ClaimService claims;
	@Autowired
	MyOrderService my;
	@Autowired
	PaymentService paymentService;
	@Autowired
	JdbcTemplate jdbc;

	@MockitoBean
	TossPaymentsClient toss;

	PartnerUser noon;

	@BeforeEach
	void setUp() {
		given(toss.clientKey()).willReturn("test_gck_fake");
		given(toss.cancel(anyString(), anyString(), anyLong(), anyString())).willAnswer(inv -> json("""
				{"status":"PARTIAL_CANCELED","cancels":[{"transactionKey":"tc_%s","cancelAmount":%d,"canceledAt":"2026-12-23T16:00:00+09:00"}]}"""
				.formatted(Integer.toHexString(inv.getArgument(3).hashCode()), (Long) inv.getArgument(2))));
		jdbc.update("UPDATE delivery_shipment SET delivered_at = NOW() - INTERVAL 2 DAY WHERE order_no = ?", ORDER);
		noon = login("an_admin");
	}

	private static TossPaymentsClient.Result json(String json) {
		return new TossPaymentsClient.Result(true, JsonMapper.builder().build().readTree(json), null, null);
	}

	private PartnerUser login(String id) {
		loginService.checkPassword(id, "partner1234!", IP, "JUnit");
		return loginService.complete(id, IP, "JUnit").user();
	}

	private int request(String type, String reasonType, int qty, Integer option) {
		return claims.request("doha90", new ClaimRequest(ORDER, 1, type, qty, reasonType, null, option, "PICKUP", null, null, null, null,
				"EXCHANGE".equals(type) ? new PayMethodPick("CARD", null) : null)).claimNo();
	}

	/** 교환 신청 + 교환 배송비 6,000원 결제 */
	private int paidExchange(int option) {
		ClaimView.Started s = claims.request("doha90", new ClaimRequest(ORDER, 1, "EXCHANGE", 1, "SIZE", null, option, "PICKUP", null, null,
				null, null, new PayMethodPick("CARD", null)));
		given(toss.confirm("tgen_fee", s.payment().orderId(), 6000)).willReturn(json("""
				{"paymentKey":"tgen_fee","status":"DONE","method":"카드","totalAmount":6000,"approvedAt":"2026-12-23T15:30:00+09:00",
				 "card":{"issuerCode":"41","number":"54091234****123*","installmentPlanMonths":0,"approveNo":"00077777"}}"""));
		paymentService.confirm("doha90", s.payment().orderId(), "tgen_fee", 6000);
		return s.claimNo();
	}

	private static PartnerClaimView.Inspect inspect(int accepted, int restock, String fault, String reason) {
		return new PartnerClaimView.Inspect(List.of(new PartnerClaimView.InspectLine(1, accepted, restock)), fault, reason);
	}

	private int stock(int option) {
		return jdbc.queryForObject("SELECT stock_qty FROM product_option_stock WHERE product_code = ? AND option_no = ?", Integer.class, COAT, option);
	}

	private String claimStatus(int claimNo) {
		return jdbc.queryForObject("SELECT status FROM delivery_claim WHERE order_no = ? AND claim_no = ?", String.class, ORDER, claimNo);
	}

	private String itemStatus() {
		return jdbc.queryForObject("SELECT status FROM order_item WHERE order_no = ? AND item_no = 1", String.class, ORDER);
	}

	private void collect(int claimNo) {
		partner.approve(noon, ORDER, claimNo);
		partner.collected(noon, ORDER, claimNo);
	}

	/** 코트 2벌 주문으로 (금액·재고 이력은 이 테스트에서 보지 않음) */
	private void twoCoats() {
		jdbc.update("UPDATE order_item SET quantity = 2 WHERE order_no = ? AND item_no = 1", ORDER);
		jdbc.update("UPDATE payment SET amount = 796000 WHERE order_no = ? AND tx_type = 'PAY' AND status = 'COMPLETED'", ORDER);
	}

	@Test
	void 반품은_승인_입고_검수_뒤_예상과_같은_금액을_환불한다() {
		long expected = claims.form("doha90", ORDER, 1).estimates().get(0).customerRefund();
		assertThat(expected).isEqualTo(398_000 - 3_000 - 3_000); // 반품 배송비 + 깨진 무료 배송
		int no = request("RETURN", "SIZE", 1, null);
		int before = stock(5);

		PartnerClaimView.Page todo = partner.claims(noon, null, "RETURN", "TODO", 1);
		assertThat(todo.claims()).anySatisfy(c -> {
			assertThat(c.orderNo()).isEqualTo(ORDER);
			assertThat(c.feeText()).contains("3,000원");
			assertThat(c.lines()).hasSize(1);
		});
		assertThatThrownBy(() -> partner.inspect(noon, ORDER, no, inspect(1, 1, null, null))).hasMessageContaining("입고를 확인한");

		partner.approve(noon, ORDER, no);
		assertThatThrownBy(() -> partner.approve(noon, ORDER, no)).hasMessageContaining("이미 처리된");
		assertThatThrownBy(() -> claims.withdraw("doha90", ORDER, no)).hasMessageContaining("철회할 수 없습니다");
		assertThatThrownBy(() -> partner.pickupInvoice(noon, ORDER, no, "CJ", "12")).hasMessageContaining("8~20자리");
		partner.pickupInvoice(noon, ORDER, no, "CJ", "6123-4567-8901");
		partner.collected(noon, ORDER, no);

		assertThat(partner.estimate(noon, ORDER, no, inspect(1, 1, "CUSTOMER", null)).refundAmount()).isEqualTo(expected);
		assertThat(partner.inspect(noon, ORDER, no, inspect(1, 1, "CUSTOMER", null)).message()).contains("392,000원");
		assertThat(claimStatus(no)).isEqualTo("COMPLETED");
		assertThat(itemStatus()).isEqualTo("RETURNED");
		assertThat(stock(5)).isEqualTo(before + 1);
		assertThat(jdbc.queryForMap("SELECT amount, cancel_reason_type, claim_no FROM payment WHERE order_no = ? AND tx_type = 'CANCEL'", ORDER))
				.containsEntry("amount", -expected).containsEntry("cancel_reason_type", "RETURN");
		assertThat(jdbc.queryForMap("SELECT cancel_amount, shipping_deduct_amount FROM payment_cancel_item WHERE order_no = ?", ORDER))
				.containsEntry("cancel_amount", expected).containsEntry("shipping_deduct_amount", 6000L);
		assertThat(jdbc.queryForList("SELECT CONCAT(status, ':', actor_type) FROM delivery_claim_history WHERE order_no = ? ORDER BY history_no",
				String.class, ORDER)).containsExactly("REQUESTED:CUSTOMER", "COLLECTING:BRAND", "COLLECTED:BRAND", "COMPLETED:BRAND");
		assertThat(claims.list("doha90").claims().get(0).refundAmount()).isEqualTo(expected);
		assertThatThrownBy(() -> partner.inspect(noon, ORDER, no, inspect(1, 1, null, null))).isInstanceOf(PartnerException.class);
	}

	@Test
	void 검수에서_판매자_귀책으로_바꾸면_배송비를_빼지_않고_사유가_필요하다() {
		int no = request("RETURN", "SIZE", 1, null);
		collect(no);
		int before = stock(5);
		assertThatThrownBy(() -> partner.inspect(noon, ORDER, no, inspect(1, 0, "SELLER", " "))).hasMessageContaining("사유");
		partner.inspect(noon, ORDER, no, inspect(1, 0, "SELLER", "봉제 불량 확인"));
		assertThat(jdbc.queryForObject("SELECT SUM(amount) FROM payment WHERE order_no = ? AND status = 'COMPLETED'", Long.class, ORDER)).isZero();
		assertThat(stock(5)).isEqualTo(before); // 불량이라 재입고하지 않음
		assertThat(jdbc.queryForMap("SELECT fault_type, claim_shipping_fee, fee_pay_method FROM delivery_claim WHERE order_no = ?", ORDER))
				.containsEntry("fault_type", "SELLER").containsEntry("claim_shipping_fee", 0L).containsEntry("fee_pay_method", "NONE");
		assertThat(jdbc.queryForList("SELECT reason FROM delivery_claim_history WHERE order_no = ? AND actor_type = 'BRAND'", String.class, ORDER))
				.anyMatch(r -> r.contains("봉제 불량 확인"));
	}

	@Test
	void 일부만_승인하면_승인_수량만_환불하고_남은_상품은_배송_완료_그대로() {
		twoCoats();
		int no = request("RETURN", "CHANGE_MIND", 2, null);
		collect(no);
		assertThatThrownBy(() -> partner.inspect(noon, ORDER, no, inspect(1, 1, null, null))).hasMessageContaining("일부만");
		assertThatThrownBy(() -> partner.inspect(noon, ORDER, no, inspect(1, 2, null, "x"))).hasMessageContaining("재입고 수량");
		assertThatThrownBy(() -> partner.inspect(noon, ORDER, no, inspect(0, 0, null, "x"))).hasMessageContaining("거부");
		assertThatThrownBy(() -> partner.inspect(noon, ORDER, no, inspect(3, 0, null, "x"))).hasMessageContaining("승인 수량");
		partner.inspect(noon, ORDER, no, inspect(1, 1, null, "1벌은 착용 흔적"));
		// 남은 1벌이 무료 배송 기준(5만 원) 이상이라 반품 배송비만 뺌
		assertThat(jdbc.queryForObject("SELECT -amount FROM payment WHERE order_no = ? AND tx_type = 'CANCEL'", Long.class, ORDER))
				.isEqualTo(395_000);
		assertThat(itemStatus()).isEqualTo("DELIVERED");

		// 남은 1벌을 다시 반품: 이번에는 무료 배송이 깨져 처음 배송비도 (앞 반품 배송비를 처음 배송비로 착각하지 않음)
		assertThat(claims.form("doha90", ORDER, 1).item().claimable()).isEqualTo(1);
		assertThat(claims.form("doha90", ORDER, 1).estimates().get(0).customerRefund()).isEqualTo(392_000);
		int second = request("RETURN", "CHANGE_MIND", 1, null);
		collect(second);
		partner.inspect(noon, ORDER, second, inspect(1, 1, null, null));
		assertThat(itemStatus()).isEqualTo("RETURNED");
		assertThat(jdbc.queryForObject("SELECT -SUM(amount) FROM payment WHERE order_no = ? AND tx_type = 'CANCEL'", Long.class, ORDER))
				.isEqualTo(395_000 + 392_000);
	}

	private void twoCoatsWithCoupon() {
		twoCoats();
		// 장바구니 쿠폰 40,000원(최소 500,000원)과 포인트 10,001P를 쓴 주문으로
		jdbc.update("""
				INSERT INTO coupon (coupon_code, coupon_name, coupon_type, discount_type, discount_value, min_order_amount, burden_type, issue_type,
				  issue_start_at, valid_days, status, created_by, updated_by)
				VALUES ('T-RETURN', '테스트 쿠폰', 'CART', 'AMOUNT', 40000, 500000, 'PLATFORM', 'ADMIN', '2026-11-01', 90, 'ACTIVE', 'A:t', 'A:t')""");
		jdbc.update("""
				INSERT INTO member_coupon (member_id, member_coupon_no, coupon_code, expires_at, status, used_at, created_by, updated_by)
				VALUES ('doha90', 900, 'T-RETURN', NOW() + INTERVAL 30 DAY, 'USED', NOW(), 'A:t', 'A:t')""");
		jdbc.update("""
				INSERT INTO order_coupon (order_no, use_no, member_id, member_coupon_no, discount_amount, created_by, updated_by)
				VALUES (?, 90, 'doha90', 900, 40000, 'doha90', 'doha90')""", ORDER);
		jdbc.update("INSERT INTO order_item_coupon (order_no, item_no, use_no, discount_amount, created_by, updated_by) VALUES (?, 1, 90, 40000, 'doha90', 'doha90')",
				ORDER);
		jdbc.update("UPDATE order_item SET discount_amount = 40000, point_amount = 10001, earn_point = 1001 WHERE order_no = ?", ORDER);
		jdbc.update("UPDATE orders SET product_amount = 796000, discount_amount = 40000, point_amount = 10001, pay_amount = 745999 WHERE order_no = ?", ORDER);
		jdbc.update("UPDATE payment SET amount = 745999 WHERE order_no = ? AND tx_type = 'PAY' AND status = 'COMPLETED'", ORDER);
	}

	@Test
	void 반품으로_쿠폰_최소_주문_금액이_깨지면_할인을_회수하고_쿠폰을_돌려준다() {
		twoCoatsWithCoupon();
		int point = jdbc.queryForObject("SELECT point_balance FROM member_point WHERE member_id = 'doha90'", Integer.class);

		ClaimView.Estimate e = claims.form("doha90", ORDER, 1).estimates().get(0);
		assertThat(e.discountAmount()).isEqualTo(20_000);
		assertThat(e.couponDeduct()).isEqualTo(20_000); // 남은 1벌의 할인 회수
		int no = request("RETURN", "CHANGE_MIND", 1, null);
		collect(no);
		partner.inspect(noon, ORDER, no, inspect(1, 1, null, null));
		long refund = 398_000 - 20_000 - 5_000 - 3_000 - 20_000;
		assertThat(e.customerRefund()).isEqualTo(refund);
		assertThat(jdbc.queryForMap("SELECT cancel_amount, point_refund_amount, coupon_deduct_amount FROM payment_cancel_item WHERE order_no = ?", ORDER))
				.containsEntry("cancel_amount", refund).containsEntry("point_refund_amount", 5000L).containsEntry("coupon_deduct_amount", 20_000L);
		assertThat(jdbc.queryForObject("SELECT status FROM member_coupon WHERE member_id = 'doha90' AND member_coupon_no = 900", String.class))
				.isEqualTo("ACTIVE");
		assertThat(jdbc.queryForObject("SELECT point_balance FROM member_point WHERE member_id = 'doha90'", Integer.class)).isEqualTo(point + 5000);
		assertThat(jdbc.queryForObject("SELECT earn_point FROM order_item WHERE order_no = ?", Integer.class, ORDER)).isEqualTo(500);

		// 판매자 사유로 남은 1벌: 회수한 쿠폰 할인은 다시 빼지 않고, 남은 포인트 끝수까지
		ClaimView.Estimate rest = claims.form("doha90", ORDER, 1).estimates().get(0);
		assertThat(rest.discountAmount()).isZero();
		assertThat(rest.pointAmount()).isEqualTo(5001);
		assertThat(rest.sellerRefund()).isEqualTo(398_000 - 5_001);
		int last = request("RETURN", "DEFECT", 1, null);
		collect(last);
		partner.inspect(noon, ORDER, last, inspect(1, 0, null, null));
		assertThat(balance()).isEqualTo(point + 10_001);
		assertThat(jdbc.queryForObject("SELECT cancelled_amount FROM payment WHERE order_no = ? AND tx_type = 'PAY' AND status = 'COMPLETED'",
				Long.class, ORDER)).isEqualTo(745_999 - 3_000);
		assertThat(jdbc.queryForObject("SELECT SUM(coupon_deduct_amount) FROM payment_cancel_item WHERE order_no = ?", Long.class, ORDER))
				.isEqualTo(20_000);
		assertThat(jdbc.queryForObject("SELECT SUM(cancel_amount) FROM payment_cancel_item WHERE order_no = ?", Long.class, ORDER))
				.isEqualTo(refund + rest.sellerRefund());
	}

	@ParameterizedTest
	@CsvSource({ "43000, 12000, 35999", "31000, 0, 11999" })
	void 쿠폰을_일부만_회수한_뒤에는_남은_할인만_반영해_승인액을_넘지_않는다(long price, long recovered, long paid) {
		twoCoatsWithCoupon();
		jdbc.update("UPDATE coupon SET min_order_amount = 60000 WHERE coupon_code = 'T-RETURN'");
		jdbc.update("UPDATE order_item SET sale_price = ? WHERE order_no = ?", price, ORDER);
		jdbc.update("UPDATE orders SET product_amount = ?, pay_amount = ? WHERE order_no = ?", price * 2, paid, ORDER);
		jdbc.update("UPDATE payment SET amount = ? WHERE order_no = ? AND tx_type = 'PAY' AND status = 'COMPLETED'", paid, ORDER);

		// 할인 20,000원, 포인트 5,000P, 반품비와 처음 배송비 각 3,000원을 빼고 남는 금액만 회수할 수 있다.
		ClaimView.Estimate first = claims.form("doha90", ORDER, 1).estimates().get(0);
		assertThat(first.couponDeduct()).isEqualTo(recovered);
		assertThat(first.customerRefund()).isZero();
		int no = request("RETURN", "CHANGE_MIND", 1, null);
		collect(no);
		partner.inspect(noon, ORDER, no, inspect(1, 1, null, null));
		assertThat(jdbc.queryForObject("SELECT status FROM member_coupon WHERE member_id = 'doha90' AND member_coupon_no = 900", String.class))
				.isEqualTo("ACTIVE");

		// 이미 회수한 할인은 다시 빼지 않는다. 남은 할인은 결제한 적이 없어 환불 대상에서 빠진다.
		ClaimView.Estimate rest = claims.form("doha90", ORDER, 1).estimates().get(0);
		assertThat(rest.sellerRefund()).isEqualTo(paid - 3_000);
		assertThat(rest.discountAmount()).isEqualTo(20_000 - recovered);
		int last = request("RETURN", "DEFECT", 1, null);
		collect(last);
		partner.inspect(noon, ORDER, last, inspect(1, 0, null, null));
		assertThat(jdbc.queryForObject("SELECT SUM(amount) FROM payment WHERE order_no = ? AND status = 'COMPLETED'", Long.class, ORDER))
				.isEqualTo(3_000);
	}

	private void returnFiveOfSix() {
		jdbc.update("UPDATE brand_shipping_policy SET free_shipping_min_amount = 10000 WHERE brand_id = 'atelier-noon'");
		jdbc.update("UPDATE order_item SET quantity = 6, sale_price = 2000 WHERE order_no = ?", ORDER);
		jdbc.update("UPDATE orders SET product_amount = 12000, pay_amount = 12000 WHERE order_no = ?", ORDER);
		jdbc.update("UPDATE payment SET amount = 12000 WHERE order_no = ? AND tx_type = 'PAY' AND status = 'COMPLETED'", ORDER);

		// 첫 회는 반품비와 처음 배송비 각 3,000원, 다음 회는 상품값 한도인 2,000원만 차감.
		for (int qty : new int[] { 4, 1 }) {
			int no = request("RETURN", "CHANGE_MIND", qty, null);
			collect(no);
			partner.inspect(noon, ORDER, no, inspect(qty, qty, null, null));
		}
		assertThat(jdbc.queryForList("SELECT cancel_amount FROM payment_cancel_item WHERE order_no = ? ORDER BY payment_no", Long.class, ORDER))
				.containsExactly(2_000L, 0L);
		verify(toss, never()).cancel(anyString(), anyString(), eq(0L), anyString());
	}

	@Test
	void 반품비가_상품값보다_커도_앞선_반품에서_받은_처음_배송비는_그대로다() {
		returnFiveOfSix();
		// 마지막 한 벌이 불량이면 상품값 2,000원과 처음 배송비 3,000원을 환불한다.
		assertThat(claims.form("doha90", ORDER, 1).estimates().get(0).sellerRefund()).isEqualTo(5_000);
		int last = request("RETURN", "DEFECT", 1, null);
		collect(last);
		partner.inspect(noon, ORDER, last, inspect(1, 0, null, null));
		assertThat(jdbc.queryForObject("SELECT SUM(amount) FROM payment WHERE order_no = ? AND status = 'COMPLETED'", Long.class, ORDER))
				.isEqualTo(3_000 + 2_000);
	}

	@Test
	void 여러_번_차감한_반품비와_처음_배송비의_정산_합계가_원장과_같다() {
		returnFiveOfSix();
		int last = request("RETURN", "CHANGE_MIND", 1, null);
		collect(last);
		partner.inspect(noon, ORDER, last, inspect(1, 1, null, null));
		LocalDateTime to = LocalDateTime.now().plusDays(1);
		long shipping = settlementMapper.findShippingFees("noon-company", to).stream().filter(f -> ORDER.equals(f.orderNo()))
				.mapToLong(SettlementRows.Fee::amount).sum();
		long returns = settlementMapper.findClaimFees("noon-company", to).stream().filter(f -> ORDER.equals(f.orderNo()))
				.mapToLong(SettlementRows.Fee::amount).sum();
		assertThat(shipping).isEqualTo(3_000);
		assertThat(returns).isEqualTo(3_000 + 2_000 + 2_000);
		assertThat(jdbc.queryForObject("SELECT SUM(amount) FROM payment WHERE order_no = ? AND status = 'COMPLETED'", Long.class, ORDER))
				.isEqualTo(shipping + returns);
	}

	@Test
	void 교환_배송비_승인_응답에_금액이_없으면_완료하지_않는다() {
		ClaimView.Started s = claims.request("doha90", new ClaimRequest(ORDER, 1, "EXCHANGE", 1, "SIZE", null, 6, "PICKUP", null, null,
				null, null, new PayMethodPick("CARD", null)));
		given(toss.confirm("tgen_fee", s.payment().orderId(), 6000))
				.willReturn(json("""
						{"paymentKey":"tgen_fee","status":"DONE","method":"카드"}"""));
		assertThatThrownBy(() -> paymentService.confirm("doha90", s.payment().orderId(), "tgen_fee", 6000))
				.isInstanceOf(OrderException.class).hasMessageContaining("결제사 응답 금액");
		assertThat(jdbc.queryForObject("SELECT status FROM payment WHERE order_no = ? AND payment_type = 'CLAIM_FEE'", String.class, ORDER))
				.isEqualTo("WAITING");
	}

	@Test
	void 교환은_승인_때_재고를_확보하고_재배송이_끝나면_완료된다() {
		int no = paidExchange(6);
		int target = stock(6);
		int origin = stock(5);
		partner.approve(noon, ORDER, no);
		assertThat(stock(6)).isEqualTo(target - 1);
		partner.collected(noon, ORDER, no);
		assertThatThrownBy(() -> partner.estimate(noon, ORDER, no, inspect(1, 1, null, null))).hasMessageContaining("반품만");
		partner.inspect(noon, ORDER, no, inspect(1, 1, null, null));
		assertThat(stock(5)).isEqualTo(origin + 1);
		assertThat(claimStatus(no)).isEqualTo("RESHIPPING");

		PartnerClaimView.Claim c = partner.claims(noon, null, "EXCHANGE", "TODO", 1).claims().stream().filter(x -> x.orderNo().equals(ORDER))
				.findFirst().orElseThrow();
		int ship = c.reship().shipmentNo();
		partnerOrders.invoice(noon, ORDER, ship, "CJ", "700012345678");
		partnerOrders.demoPickup(noon, ORDER, ship);
		assertThat(claimStatus(no)).isEqualTo("RESHIPPING");
		assertThatThrownBy(() -> my.confirm("doha90", ORDER, 1)).hasMessageContaining("진행 중");
		partnerOrders.demoDeliver(noon, ORDER, ship);
		assertThat(claimStatus(no)).isEqualTo("COMPLETED");
		assertThat(itemStatus()).isEqualTo("DELIVERED");
		assertThat(jdbc.queryForList("SELECT CONCAT(change_type, change_qty) FROM product_stock_history WHERE order_no = ? AND claim_no = ? ORDER BY option_no",
				String.class, ORDER, no)).containsExactly("CLAIM_RESTOCK1", "EXCHANGE-1");
		my.confirm("doha90", ORDER, 1);
	}

	@Test
	void 교환_배송비_결제_전이면_승인할_수_없고_할_일에도_없다() {
		int no = request("EXCHANGE", "SIZE", 1, 6);
		assertThatThrownBy(() -> partner.approve(noon, ORDER, no)).hasMessageContaining("아직 결제하지 않았습니다");
		assertThat(partner.claims(noon, null, null, "TODO", 1).claims()).noneMatch(c -> c.orderNo().equals(ORDER));
		assertThat(partner.claims(noon, null, null, null, 1).claims()).anyMatch(c -> c.orderNo().equals(ORDER) && c.feeWaiting());
	}

	@Test
	void 교환_옵션이_품절이면_배송비를_돌려주고_반품으로_바꾼다() {
		int no = paidExchange(6);
		assertThatThrownBy(() -> partner.convertToReturn(noon, ORDER, no)).hasMessageContaining("재고가 있어");
		jdbc.update("UPDATE product_option_stock SET stock_qty = 0 WHERE product_code = ? AND option_no = 6", COAT);
		assertThatThrownBy(() -> partner.approve(noon, ORDER, no)).hasMessageContaining("재고가 부족");
		assertThat(partner.convertToReturn(noon, ORDER, no).message()).contains("6,000원");
		assertThat(jdbc.queryForMap("SELECT claim_type, claim_shipping_fee, fee_pay_method, status FROM delivery_claim WHERE order_no = ?", ORDER))
				.containsEntry("claim_type", "RETURN").containsEntry("claim_shipping_fee", 3000L).containsEntry("fee_pay_method", "REFUND_DEDUCT")
				.containsEntry("status", "REQUESTED");
		collect(no);
		partner.inspect(noon, ORDER, no, inspect(1, 1, null, null));
		assertThat(claims.list("doha90").claims().get(0).refundAmount()).isEqualTo(392_000);
	}

	@Test
	void 거부하면_사유가_고객에게_보이고_다시_신청할_수_있다() {
		int no = paidExchange(6);
		assertThatThrownBy(() -> partner.reject(noon, ORDER, no, " ")).hasMessageContaining("거부 사유");
		partner.reject(noon, ORDER, no, "택이 없는 상품은 교환할 수 없습니다.");
		verify(toss).cancel(eq("tgen_fee"), anyString(), eq(6000L), anyString()); // 신청 단계 거부는 배송비를 돌려줌
		ClaimView.Claim c = claims.list("doha90").claims().get(0);
		assertThat(c.statusText()).isEqualTo("거부");
		assertThat(c.rejectReason()).contains("택이 없는");
		assertThat(claims.form("doha90", ORDER, 1).item().claimable()).isEqualTo(1);
	}

	@Test
	void 검수에서_교환을_거부하면_확보한_재고만_되돌린다() {
		int no = paidExchange(6);
		int target = stock(6);
		int origin = stock(5);
		partner.approve(noon, ORDER, no);
		assertThatThrownBy(() -> partner.reject(noon, ORDER, no, "회수 중")).hasMessageContaining("신청 또는 검수");
		partner.collected(noon, ORDER, no);
		partner.reject(noon, ORDER, no, "착용 흔적이 있습니다.");
		assertThat(stock(6)).isEqualTo(target);
		assertThat(stock(5)).isEqualTo(origin);
		assertThat(claimStatus(no)).isEqualTo("REJECTED");
		verify(toss, never()).cancel(anyString(), anyString(), anyLong(), anyString()); // 왕복 배송비는 이미 씀
	}

	@Test
	void 맡지_않은_브랜드의_신청은_없는_것과_같고_회수지를_열면_기록이_남는다() {
		int no = request("RETURN", "SIZE", 1, null);
		PartnerUser other = login("hb_admin");
		assertThat(partner.claims(other, "atelier-noon", null, null, 1).claims()).noneMatch(c -> c.orderNo().equals(ORDER));
		assertThatThrownBy(() -> partner.approve(other, ORDER, no)).isInstanceOf(PartnerException.NotFound.class);
		assertThatThrownBy(() -> partner.reject(other, ORDER, no, "x")).isInstanceOf(PartnerException.NotFound.class);
		assertThatThrownBy(() -> partner.pickup(other, ORDER, no, IP, "JUnit")).isInstanceOf(PartnerException.NotFound.class);
		int logs = views();
		assertThat(partner.pickup(noon, ORDER, no, IP, "JUnit").address1()).isNotBlank();
		assertThat(views()).isEqualTo(logs + 1);
	}

	private int views() {
		return jdbc.queryForObject("SELECT COUNT(*) FROM brand_user_access_log WHERE brand_user_id = 'an_admin' AND access_type = 'VIEW'",
				Integer.class);
	}

	@Test
	void 환불_계좌가_없으면_계좌_환불_반품을_끝낼_수_없다() {
		String boots = "20261113000001";
		jdbc.update("UPDATE delivery_shipment SET delivered_at = NOW() - INTERVAL 2 DAY WHERE order_no = ?", boots);
		int no = claims.request("minseo22", new ClaimRequest(boots, 1, "RETURN", 1, "SIZE", null, null, "PICKUP", null, null, null, null, null))
				.claimNo();
		PartnerUser mono = login("ms_admin");
		partner.approve(mono, boots, no);
		partner.collected(mono, boots, no);
		List<Map<String, Object>> account = jdbc.queryForList("SELECT * FROM member_refund_account WHERE member_id = 'minseo22'");
		assertThat(account).hasSize(1);
		assertThat(partner.estimate(mono, boots, no, inspect(1, 1, null, null)).accountProblem()).isNull();
		jdbc.update("DELETE FROM member_refund_account WHERE member_id = 'minseo22'");
		assertThat(partner.estimate(mono, boots, no, inspect(1, 1, null, null)).accountProblem()).contains("환불 계좌");
		assertThatThrownBy(() -> partner.inspect(mono, boots, no, inspect(1, 1, null, null))).hasMessageContaining("환불 계좌");
	}

	// ---------------------------------------------------------------- 구매 확정한 상품

	private int balance() {
		return jdbc.queryForObject("SELECT point_balance FROM member_point WHERE member_id = 'doha90'", Integer.class);
	}

	private void deliveredDaysAgo(int days) {
		jdbc.update("UPDATE delivery_shipment SET delivered_at = NOW() - INTERVAL ? DAY WHERE order_no = ?", days, ORDER);
	}

	@Test
	void 구매_확정한_상품은_판매자_사유만_90일까지_신청하고_환불하면_적립을_회수한다() {
		int before = balance();
		my.confirm("doha90", ORDER, 1);
		assertThat(balance()).isEqualTo(before + 7960);
		assertThatThrownBy(() -> request("RETURN", "SIZE", 1, null)).hasMessageContaining("구매 확정한 상품은"); // 7일 안이어도
		deliveredDaysAgo(91);
		assertThatThrownBy(() -> request("RETURN", "DEFECT", 1, null)).hasMessageContaining("90일");
		assertThat(my.detail("doha90", ORDER).groups().get(0).items().get(0).canClaim()).isFalse();
		deliveredDaysAgo(60);
		assertThat(my.detail("doha90", ORDER).groups().get(0).items().get(0).canClaim()).isTrue();

		ClaimView.Form f = claims.form("doha90", ORDER, 1);
		assertThat(f.confirmed()).isTrue();
		assertThat(f.customerReasonOpen()).isFalse();
		assertThat(f.estimates().get(0).earnCancel()).isEqualTo(7960);

		int no = request("RETURN", "DEFECT", 1, null);
		collect(no);
		assertThatThrownBy(() -> partner.inspect(noon, ORDER, no, inspect(1, 0, "CUSTOMER", "착용 흔적"))).hasMessageContaining("고객 귀책으로 변경할 수 없습니다");
		partner.inspect(noon, ORDER, no, inspect(1, 0, null, null));
		assertThat(itemStatus()).isEqualTo("RETURNED");
		assertThat(balance()).isEqualTo(before);
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM order_item_history WHERE order_no = ? AND prev_status = 'CONFIRMED' AND status = 'RETURNED'",
				Integer.class, ORDER)).isEqualTo(1);
		assertThat(jdbc.queryForMap("SELECT change_point, item_no FROM member_point_history WHERE member_id = 'doha90' AND change_type = 'EARN_CANCEL' AND order_no = ?", ORDER))
				.containsEntry("change_point", -7960);
		assertThat(jdbc.queryForObject("SELECT remaining_point FROM member_point_history WHERE member_id = 'doha90' AND change_type = 'EARN_ORDER' AND order_no = ?",
				Integer.class, ORDER)).isZero();
	}

	@Test
	void 적립_포인트를_이미_썼으면_남은_만큼만_회수하고_일부_반품은_비율대로() {
		twoCoats();
		my.confirm("doha90", ORDER, 1);
		int first = request("RETURN", "DEFECT", 1, null);
		collect(first);
		int before = balance();
		partner.inspect(noon, ORDER, first, inspect(1, 0, null, null));
		assertThat(balance()).isEqualTo(before - 3980); // 2벌 중 1벌
		assertThat(itemStatus()).isEqualTo("CONFIRMED");

		jdbc.update("UPDATE member_point SET point_balance = 1000 WHERE member_id = 'doha90'");
		int second = request("RETURN", "DEFECT", 1, null);
		collect(second);
		partner.inspect(noon, ORDER, second, inspect(1, 0, null, null));
		assertThat(balance()).isZero();
		assertThat(itemStatus()).isEqualTo("RETURNED");
	}

	@Test
	void 구매_확정한_상품의_교환은_재배송이_끝나도_구매_확정_그대로() {
		my.confirm("doha90", ORDER, 1);
		int balance = balance();
		int option = claims.form("doha90", ORDER, 1).exchangeOptions().stream().filter(o -> !o.soldOut()).findFirst().orElseThrow().optionNo();
		int no = request("EXCHANGE", "DEFECT", 1, option);
		collect(no);
		partner.inspect(noon, ORDER, no, inspect(1, 0, null, null));
		int ship = jdbc.queryForObject("SELECT shipment_no FROM delivery_shipment WHERE order_no = ? AND claim_no = ?", Integer.class, ORDER, no);
		partnerOrders.invoice(noon, ORDER, ship, "CJ", "612300009999");
		partnerOrders.demoPickup(noon, ORDER, ship);
		partnerOrders.demoDeliver(noon, ORDER, ship);
		assertThat(claimStatus(no)).isEqualTo("COMPLETED");
		assertThat(itemStatus()).isEqualTo("CONFIRMED");
		assertThat(balance()).isEqualTo(balance);
		assertThat(my.detail("doha90", ORDER).groups().get(0).items().get(0).canClaim()).isFalse();
	}

	private List<java.util.Map<String, Object>> settled(String type) {
		return jdbc.queryForList("SELECT * FROM settlement_item WHERE settle_item_type = ? AND order_no = ? ORDER BY settle_ym, settle_item_no", type, ORDER);
	}

	/** 한 벌 불량 반품을 끝내고 환불 시각을 at으로 */
	private void returnOne(String at) {
		int no = request("RETURN", "DEFECT", 1, null);
		collect(no);
		partner.inspect(noon, ORDER, no, inspect(1, 0, null, null));
		jdbc.update("UPDATE payment SET completed_at = ? WHERE order_no = ? AND claim_no = ? AND tx_type = 'CANCEL'", at, ORDER, no);
	}

	@Test
	void 정산한_뒤_환불하면_환불한_달에_한_번만_빼고_정산_전_환불은_수량에서_뺀다() {
		jdbc.update("DELETE FROM settlement_item");
		jdbc.update("DELETE FROM settlement");
		jdbc.update("UPDATE order_item SET quantity = 3 WHERE order_no = ? AND item_no = 1", ORDER);
		jdbc.update("UPDATE payment SET amount = 1197000 WHERE order_no = ? AND tx_type = 'PAY' AND status = 'COMPLETED'", ORDER);
		jdbc.update("UPDATE order_brand SET shipping_fee = 3000 WHERE order_no = ?", ORDER);
		my.confirm("doha90", ORDER, 1);
		jdbc.update("UPDATE order_item SET confirmed_at = '2026-09-20 10:00:00' WHERE order_no = ?", ORDER);

		returnOne("2026-09-25 10:00:00"); // 정산 전
		settlements.calculate("noon-company", java.time.YearMonth.of(2026, 9));
		assertThat(settled("SALE")).singleElement().satisfies(l -> assertThat(l).containsEntry("quantity", 2).containsEntry("settle_amount", 594_612L));
		assertThat(settled("SHIPPING")).singleElement().satisfies(l -> assertThat(l).containsEntry("shipping_fee", 3000L));

		returnOne("2026-10-15 10:00:00"); // 정산 후
		settlements.calculate("noon-company", java.time.YearMonth.of(2026, 10));
		assertThat(settled("REFUND")).singleElement().satisfies(l -> assertThat(l).containsEntry("settle_ym", "202610").containsEntry("quantity", 1)
				.containsEntry("product_amount", -398_000L).containsEntry("commission_amount", -91_540L).containsEntry("commission_vat_amount", -9_154L)
				.containsEntry("shipping_fee", 0L).containsEntry("settle_amount", -297_306L));

		returnOne("2026-11-15 10:00:00"); // 마지막 한 벌: 배송비도 돌려줌
		settlements.calculate("noon-company", java.time.YearMonth.of(2026, 11));
		assertThat(settled("REFUND")).hasSize(2);
		assertThat(settled("REFUND").get(1)).containsEntry("shipping_fee", -3000L).containsEntry("settle_amount", -297_306L - 3000);
		assertThat(jdbc.queryForObject("SELECT SUM(settle_amount) FROM settlement_item WHERE order_no = ?", Long.class, ORDER)).isZero();
	}

	@Test
	void 처리할_때마다_접속_기록이_남고_주문_번호로_찾을_수_있다() {
		int no = request("RETURN", "SIZE", 1, null);
		partner.approve(noon, ORDER, no);
		assertThatThrownBy(() -> partner.approve(noon, ORDER, no)).hasMessageContaining("이미 처리된");
		partner.collected(noon, ORDER, no);
		partner.reject(noon, ORDER, no, "입은 흔적이 있습니다.");
		assertThat(jdbc.queryForList("SELECT access_detail FROM brand_user_access_log WHERE order_no = ? AND access_type = 'UPDATE' ORDER BY log_no", String.class, ORDER))
				.containsExactly("반품 신청 " + no + "번 승인", "반품 신청 " + no + "번 입고 확인", "반품 신청 " + no + "번 거부");
	}
}
