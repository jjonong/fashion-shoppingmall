package com.fashionmall.order;

import static com.fashionmall.order.OrderTestData.BOOTS;
import static com.fashionmall.order.OrderTestData.CARD;
import static com.fashionmall.order.OrderTestData.SHIRT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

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

import com.fashionmall.member.service.MemberJoinService;
import com.fashionmall.order.dto.CartAddLine;
import com.fashionmall.order.dto.OrderCalcRequest;
import com.fashionmall.order.dto.OrderCalcView;
import com.fashionmall.order.dto.OrderResultView;
import com.fashionmall.order.dto.OrderSheet;
import com.fashionmall.order.dto.OrderSheetView;
import com.fashionmall.order.dto.PaymentStart;
import com.fashionmall.order.dto.PlaceOrderRequest;
import com.fashionmall.order.service.OrderCancelService;
import com.fashionmall.order.service.OrderException;
import com.fashionmall.order.service.OrderPlaceService;
import com.fashionmall.order.service.OrderPricing;
import com.fashionmall.order.service.OrderQueryService;
import com.fashionmall.order.service.OrderSheetService;
import com.fashionmall.payment.pg.TossPaymentsClient;
import com.fashionmall.payment.service.PaymentService;

import tools.jackson.databind.json.JsonMapper;

/**
 * 주문서 → 결제하기(주문 생성) → 결제 승인 / 실패 / 결제 전 취소. 결제사(토스페이먼츠)는 가짜로 바꿔 끼움.
 * 회원은 테스트마다 새로 가입(가입 쿠폰 3장 + 축하 포인트 3,000P).
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class OrderServiceTest {

	static final String ME = "ordbuyer1";

	@Autowired
	MemberJoinService joinService;
	@Autowired
	OrderSheetService sheetService;
	@Autowired
	OrderPlaceService placeService;
	@Autowired
	PaymentService paymentService;
	@Autowired
	OrderCancelService cancelService;
	@Autowired
	OrderQueryService queryService;
	@Autowired
	JdbcTemplate jdbc;

	@MockitoBean
	TossPaymentsClient toss;

	@BeforeEach
	void join() {
		given(toss.clientKey()).willReturn("test_gck_fake");
		joinService.join(OrderTestData.join(ME));
	}

	private OrderSheet sheet() {
		return sheetService.open(ME, List.of(new CartAddLine("1000501", 1, 1), new CartAddLine("1000126", 1, 1)), null);
	}

	private int stock(String productCode, int optionNo) {
		return jdbc.queryForObject("SELECT stock_qty FROM product_option_stock WHERE product_code = ? AND option_no = ?", Integer.class,
				productCode, optionNo);
	}

	private int balance() {
		return jdbc.queryForObject("SELECT point_balance FROM member_point WHERE member_id = ?", Integer.class, ME);
	}

	private String couponStatus(int no) {
		return jdbc.queryForObject("SELECT status FROM member_coupon WHERE member_id = ? AND member_coupon_no = ?", String.class, ME, no);
	}

	private static TossPaymentsClient.Result done(String orderId, long amount) {
		String json = """
				{"paymentKey":"tgen_test_key_1","orderId":"%s","status":"DONE","method":"카드","totalAmount":%d,
				 "approvedAt":"2026-12-21T15:30:00+09:00",
				 "card":{"issuerCode":"41","number":"54091234****123*","installmentPlanMonths":3,"approveNo":"00012345"},
				 "easyPay":null,"virtualAccount":null,"transfer":null}""".formatted(orderId, amount);
		return new TossPaymentsClient.Result(true, JsonMapper.builder().build().readTree(json), null, null);
	}

	@Test
	void 가입하면_가입_쿠폰_3장과_축하_포인트() {
		assertThat(jdbc.queryForList("SELECT coupon_code FROM member_coupon WHERE member_id = ? ORDER BY member_coupon_no", String.class, ME))
				.containsExactly("CP2026120001", "CP2026120002", "CP2026120003");
		assertThat(balance()).isEqualTo(3000);
		assertThat(jdbc.queryForObject("SELECT remaining_point FROM member_point_history WHERE member_id = ? AND change_type = 'EARN_EVENT'",
				Integer.class, ME)).isEqualTo(3000);
		assertThat(jdbc.queryForObject("SELECT issued_count FROM coupon WHERE coupon_code = 'CP2026120001'", Integer.class)).isEqualTo(1);
	}

	@Test
	void 주문서는_브랜드별_상품과_줄마다_쓸_수_있는_쿠폰() {
		OrderSheetView v = sheetService.view(sheet());
		assertThat(v.groups()).extracting(OrderSheetView.Group::brandId).containsExactly("tread-lab", "atelier-noon");
		assertThat(v.orderer().name()).isEqualTo("주문해");
		assertThat(v.orderer().phone()).isEqualTo("010-****-3333");
		assertThat(v.addresses()).isEmpty();
		assertThat(v.pointBalance()).isEqualTo(3000);
		assertThat(v.groups().get(0).lines().get(0).productCoupons()).singleElement()
				.satisfies(c -> assertThat(c.expectDiscount()).isEqualTo(5000));
		assertThat(v.cartCoupons()).singleElement().satisfies(c -> assertThat(c.expectDiscount()).isEqualTo(10000));
		assertThat(v.shippingCoupons()).singleElement().satisfies(c -> assertThat(c.expectDiscount()).isEqualTo(3000));
		assertThat(v.terms()).extracting(OrderSheetView.TermsItem::termsType).contains("ORDER_PURCHASE", "ORDER_SELLER_PRIVACY");
		assertThat(v.toss().clientKey()).startsWith("test_");
		assertThat(v.calc().payAmount()).isEqualTo(318000 + 3000);
	}

	@Test
	void 제주_우편번호면_추가_배송비() {
		OrderCalcView c = sheetService.calc(sheet(), new OrderCalcRequest("63002", OrderPricing.Choice.none(), 0));
		assertThat(c.extraAreaName()).isEqualTo("제주 제주시");
		assertThat(c.shippingFee()).isEqualTo(3000 + 4000 + 3000);
	}

	@Test
	void 결제하기는_주문_쿠폰_포인트_재고_결제_대기를_한_번에() {
		int bootsStock = stock("1000501", 1);
		OrderSheet sheet = sheet();
		PaymentStart start = placeService.place(sheet, OrderTestData.place(sheet.key(), OrderTestData.allCoupons(), 3000), "PC_WEB",
				"198.51.100.9");

		String orderNo = start.orderNo();
		assertThat(orderNo).hasSize(14);
		assertThat(start.amount()).isEqualTo(300000);
		assertThat(start.orderId()).startsWith(orderNo + "-1-");
		assertThat(start.orderName()).isEqualTo("첼시 앵클부츠 외 1건");

		Map<String, Object> o = jdbc.queryForMap("SELECT * FROM orders WHERE order_no = ?", orderNo);
		assertThat(o.get("status")).isEqualTo("PAYMENT_WAITING");
		assertThat(o.get("product_amount")).isEqualTo(318000L);
		assertThat(o.get("discount_amount")).isEqualTo(18000L);
		assertThat(o.get("point_amount")).isEqualTo(3000L);
		assertThat(o.get("shipping_fee")).isEqualTo(3000L);
		assertThat(o.get("pay_amount")).isEqualTo(300000L);

		// 주문 상세: 할인·포인트 배분, 적립 예정(GREEN 0.5%), 수수료율
		var items = jdbc.queryForList("SELECT * FROM order_item WHERE order_no = ? ORDER BY item_no", orderNo);
		assertThat(items).hasSize(2);
		assertThat(items.get(0).get("product_code")).isEqualTo("1000501");
		assertThat(items.get(0).get("discount_amount")).isEqualTo(15477L);
		assertThat(items.get(1).get("discount_amount")).isEqualTo(2523L);
		assertThat(items.get(0).get("point_amount")).isEqualTo(2236L);
		assertThat(items.get(0).get("earn_point")).isEqualTo(1106);
		assertThat(items.get(1).get("earn_point")).isEqualTo(378);
		assertThat(jdbc.queryForObject("SELECT SUM(discount_amount) FROM order_item_coupon WHERE order_no = ?", Long.class, orderNo))
				.isEqualTo(18000L);
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM order_coupon WHERE order_no = ?", Integer.class, orderNo)).isEqualTo(3);
		assertThat(jdbc.queryForObject("SELECT shipping_fee FROM order_brand WHERE order_no = ? AND brand_id = 'tread-lab'", Long.class,
				orderNo)).isEqualTo(3000L);

		// 쿠폰 사용 · 포인트 사용 · 재고 차감 · 결제 대기 · 배송지 저장(첫 배송지라 기본)
		assertThat(couponStatus(1)).isEqualTo("USED");
		assertThat(couponStatus(3)).isEqualTo("USED");
		assertThat(balance()).isZero();
		assertThat(jdbc.queryForObject("SELECT remaining_point FROM member_point_history WHERE member_id = ? AND change_type = 'EARN_EVENT'",
				Integer.class, ME)).isZero();
		assertThat(stock("1000501", 1)).isEqualTo(bootsStock - 1);
		assertThat(jdbc.queryForObject("SELECT after_stock_qty FROM product_stock_history WHERE order_no = ? AND item_no = 1", Integer.class,
				orderNo)).isEqualTo(bootsStock - 1);
		var pay = jdbc.queryForMap("SELECT * FROM payment WHERE order_no = ?", orderNo);
		assertThat(pay.get("status")).isEqualTo("WAITING");
		assertThat(pay.get("amount")).isEqualTo(300000L);
		assertThat(jdbc.queryForObject("SELECT is_default FROM member_address WHERE member_id = ?", String.class, ME)).isEqualTo("Y");
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM order_terms_agreement WHERE order_no = ?", Integer.class, orderNo)).isEqualTo(2);
	}

	@Test
	void 같은_주문서로_다시_결제하기를_누르면_새_주문_없이_결제창만_다시() {
		OrderSheet sheet = sheet();
		PaymentStart first = placeService.place(sheet, OrderTestData.place(sheet.key(), null, 0), "PC_WEB", "198.51.100.9");
		PaymentStart again = placeService.place(sheet, OrderTestData.place(sheet.key(), null, 0), "PC_WEB", "198.51.100.9");
		assertThat(again.orderNo()).isEqualTo(first.orderNo());
		assertThat(again.orderId()).isNotEqualTo(first.orderId()).startsWith(first.orderNo() + "-2-");
		assertThat(jdbc.queryForList("SELECT status FROM payment WHERE order_no = ? ORDER BY payment_no", String.class, first.orderNo()))
				.containsExactly("FAILED", "WAITING");
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM orders WHERE member_id = ?", Integer.class, ME)).isEqualTo(1);
	}

	@Test
	void 승인되면_결제_완료와_주문_접수_이력_다시_요청해도_그대로() {
		OrderSheet sheet = sheet();
		PaymentStart s = placeService.place(sheet, OrderTestData.place(sheet.key(), null, 0), "PC_WEB", "198.51.100.9");
		given(toss.confirm("tgen_test_key_1", s.orderId(), s.amount())).willReturn(done(s.orderId(), s.amount()));

		var r = paymentService.confirm(ME, s.orderId(), "tgen_test_key_1", s.amount());
		assertThat(r.status()).isEqualTo("PAID");
		assertThat(jdbc.queryForObject("SELECT status FROM orders WHERE order_no = ?", String.class, s.orderNo())).isEqualTo("PAID");
		var pay = jdbc.queryForMap("SELECT * FROM payment WHERE order_no = ?", s.orderNo());
		assertThat(pay.get("status")).isEqualTo("COMPLETED");
		assertThat(pay.get("pg_tx_id")).isEqualTo("tgen_test_key_1");
		assertThat(jdbc.queryForObject("SELECT approval_no FROM payment_card WHERE order_no = ?", String.class, s.orderNo()))
				.isEqualTo("00012345");
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM order_item_history WHERE order_no = ? AND status = 'ORDERED'", Integer.class,
				s.orderNo())).isEqualTo(2);

		// 새로 고침으로 같은 승인 요청이 다시 와도 그대로 (결제사를 다시 부르지 않음)
		assertThat(paymentService.confirm(ME, s.orderId(), "tgen_test_key_1", s.amount()).status()).isEqualTo("PAID");
		verify(toss).confirm("tgen_test_key_1", s.orderId(), s.amount());

		OrderResultView v = queryService.result(ME, s.orderNo());
		assertThat(v.payment().method()).isEqualTo("신용·체크카드");
		assertThat(v.payment().detail()).contains("신한카드", "3개월 할부", "승인번호 00012345");
		assertThat(v.items()).hasSize(2);
		assertThat(v.toss()).isNull();
	}

	@Test
	void 결제사가_거절하면_결제_실패로_남기고_다시_결제할_수_있다() {
		OrderSheet sheet = sheet();
		PaymentStart s = placeService.place(sheet, OrderTestData.place(sheet.key(), null, 0), "PC_WEB", "198.51.100.9");
		given(toss.confirm(anyString(), anyString(), anyLong()))
				.willReturn(new TossPaymentsClient.Result(false, null, "REJECT_CARD_COMPANY", "카드사에서 거절했습니다."));

		assertThatThrownBy(() -> paymentService.confirm(ME, s.orderId(), "tgen_x", s.amount()))
				.isInstanceOf(PaymentService.PaymentFailedException.class).hasMessage("카드사에서 거절했습니다.");
		assertThat(jdbc.queryForObject("SELECT fail_reason FROM payment WHERE order_no = ?", String.class, s.orderNo()))
				.isEqualTo("카드사에서 거절했습니다.(REJECT_CARD_COMPANY)");
		assertThat(jdbc.queryForObject("SELECT status FROM orders WHERE order_no = ?", String.class, s.orderNo())).isEqualTo("PAYMENT_WAITING");

		PaymentStart retry = paymentService.retry(ME, s.orderNo(), CARD);
		assertThat(retry.orderId()).startsWith(s.orderNo() + "-2-");
		assertThat(retry.amount()).isEqualTo(s.amount());
	}

	@Test
	void 금액이_다르거나_다른_사람_주문이면_승인하지_않는다() {
		OrderSheet sheet = sheet();
		PaymentStart s = placeService.place(sheet, OrderTestData.place(sheet.key(), null, 0), "PC_WEB", "198.51.100.9");
		assertThatThrownBy(() -> paymentService.confirm(ME, s.orderId(), "tgen_x", 100)).hasMessageContaining("주문 금액과 다릅니다");
		assertThatThrownBy(() -> paymentService.confirm("hyunwoo88", s.orderId(), "tgen_x", s.amount()))
				.isInstanceOf(PaymentService.OrderNotFoundException.class);
		// 꾸민 주문 아이디 (확인값이 맞지 않음)
		assertThatThrownBy(() -> paymentService.confirm(ME, s.orderNo() + "-1-00000000", "tgen_x", s.amount()))
				.hasMessageContaining("올바르지 않습니다");
		verify(toss, never()).confirm(anyString(), anyString(), anyLong());
	}

	@Test
	void 주문과_요청이_같아도_결제_원장이_다르면_결제사를_호출하지_않는다() {
		OrderSheet sheet = sheet();
		PaymentStart s = placeService.place(sheet, OrderTestData.place(sheet.key(), null, 0), "PC_WEB", "198.51.100.9");
		jdbc.update("UPDATE payment SET amount = amount + 1 WHERE order_no = ?", s.orderNo());
		assertThatThrownBy(() -> paymentService.confirm(ME, s.orderId(), "tgen_x", s.amount()))
				.isInstanceOf(PaymentService.PaymentFailedException.class);
		verify(toss, never()).confirm(anyString(), anyString(), anyLong());
		assertThat(jdbc.queryForObject("SELECT status FROM payment WHERE order_no = ?", String.class, s.orderNo())).isEqualTo("FAILED");
	}

	@Test
	void 성공_응답도_승인_금액이_다르면_결제_완료로_처리하지_않는다() {
		OrderSheet sheet = sheet();
		PaymentStart s = placeService.place(sheet, OrderTestData.place(sheet.key(), null, 0), "PC_WEB", "198.51.100.9");
		given(toss.confirm("tgen_test_key_1", s.orderId(), s.amount())).willReturn(done(s.orderId(), s.amount() + 1));
		assertThatThrownBy(() -> paymentService.confirm(ME, s.orderId(), "tgen_test_key_1", s.amount()))
				.isInstanceOf(OrderException.class).hasMessageContaining("결제사 응답 금액");
		assertThat(jdbc.queryForObject("SELECT status FROM orders WHERE order_no = ?", String.class, s.orderNo())).isEqualTo("PAYMENT_WAITING");
		assertThat(jdbc.queryForObject("SELECT status FROM payment WHERE order_no = ?", String.class, s.orderNo())).isEqualTo("WAITING");
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM payment_card WHERE order_no = ?", Integer.class, s.orderNo())).isZero();
	}

	@Test
	void 입금_알림은_재조회한_정수_금액이_일치할_때만_한_번_완료한다() {
		OrderSheet sheet = sheet();
		PaymentStart s = placeService.place(sheet, OrderTestData.place(sheet.key(), null, 0), "PC_WEB", "198.51.100.9");
		JsonMapper json = JsonMapper.builder().build();
		String response = """
				{"paymentKey":"tgen_va","status":"%s","method":"가상계좌","totalAmount":%s,
				 "virtualAccount":{"bankCode":"88","accountNumber":"000123456789","dueDate":"2026-12-31T23:59:59+09:00"}}""";
		given(toss.confirm("tgen_va", s.orderId(), s.amount())).willReturn(new TossPaymentsClient.Result(true,
				json.readTree(response.formatted("WAITING_FOR_DEPOSIT", s.amount())), null, null));
		assertThat(paymentService.confirm(ME, s.orderId(), "tgen_va", s.amount()).status()).isEqualTo("WAITING_FOR_DEPOSIT");
		for (String invalid : List.of("null", s.amount() + ".5", String.valueOf(s.amount() - 1))) {
			given(toss.get("tgen_va")).willReturn(new TossPaymentsClient.Result(true, json.readTree(response.formatted("DONE", invalid)), null, null));
			paymentService.depositCallback(s.orderId());
			assertThat(jdbc.queryForObject("SELECT status FROM orders WHERE order_no = ?", String.class, s.orderNo())).isEqualTo("PAYMENT_WAITING");
		}
		given(toss.get("tgen_va")).willReturn(new TossPaymentsClient.Result(true, json.readTree(response.formatted("DONE", s.amount())), null, null));
		paymentService.depositCallback(s.orderId());
		paymentService.depositCallback(s.orderId());
		verify(toss, times(4)).get("tgen_va");
		assertThat(jdbc.queryForObject("SELECT status FROM orders WHERE order_no = ?", String.class, s.orderNo())).isEqualTo("PAID");
	}

	@Test
	void 결제_전에_취소하면_재고_쿠폰_포인트를_돌려준다() {
		int bootsStock = stock("1000501", 1);
		OrderSheet sheet = sheet();
		PaymentStart s = placeService.place(sheet, OrderTestData.place(sheet.key(), OrderTestData.allCoupons(), 3000), "PC_WEB",
				"198.51.100.9");
		cancelService.cancelByCustomer(ME, s.orderNo());

		assertThat(jdbc.queryForObject("SELECT status FROM orders WHERE order_no = ?", String.class, s.orderNo())).isEqualTo("CANCELLED");
		assertThat(jdbc.queryForObject("SELECT status FROM payment WHERE order_no = ?", String.class, s.orderNo())).isEqualTo("FAILED");
		assertThat(stock("1000501", 1)).isEqualTo(bootsStock);
		assertThat(couponStatus(1)).isEqualTo("ACTIVE");
		assertThat(couponStatus(2)).isEqualTo("ACTIVE");
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM order_coupon WHERE order_no = ? AND restored_at IS NOT NULL", Integer.class,
				s.orderNo())).isEqualTo(3);
		assertThat(balance()).isEqualTo(3000);
		assertThat(jdbc.queryForObject("SELECT remaining_point FROM member_point_history WHERE member_id = ? AND change_type = 'EARN_EVENT'",
				Integer.class, ME)).isEqualTo(3000);
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM product_stock_history WHERE order_no = ? AND change_type = 'ORDER_RESTORE'",
				Integer.class, s.orderNo())).isEqualTo(2);
		assertThatThrownBy(() -> cancelService.cancelByCustomer(ME, s.orderNo())).hasMessageContaining("이미 취소");
		assertThatThrownBy(() -> paymentService.retry(ME, s.orderNo(), CARD)).hasMessageContaining("취소된 주문");
	}

	@Test
	void 결제하지_않고_30분이_지나면_배치가_취소() {
		OrderSheet sheet = sheet();
		PaymentStart s = placeService.place(sheet, OrderTestData.place(sheet.key(), null, 0), "PC_WEB", "198.51.100.9");
		assertThat(cancelService.findExpired()).doesNotContain(s.orderNo());
		jdbc.update("UPDATE orders SET created_at = created_at - INTERVAL 31 MINUTE WHERE order_no = ?", s.orderNo());
		assertThat(cancelService.findExpired()).contains(s.orderNo());
		assertThat(cancelService.cancelExpired(s.orderNo())).isTrue();
		assertThat(jdbc.queryForObject("SELECT fail_reason FROM payment WHERE order_no = ?", String.class, s.orderNo()))
				.isEqualTo("결제 시간 초과(30분)");
	}

	@Test
	void 주문서를_연_뒤_품절되거나_필수_약관에_동의하지_않으면_주문하지_않는다() {
		OrderSheet sheet = sheet();
		PlaceOrderRequest noTerms = new PlaceOrderRequest(sheet.key(), null, OrderTestData.newAddress("04779"), null, null, 0, CARD,
				List.of("ORDER_PURCHASE"), null);
		assertThatThrownBy(() -> placeService.place(sheet, noTerms, "PC_WEB", "198.51.100.9")).hasMessageContaining("판매자 개인정보 제공");

		jdbc.update("UPDATE product_option_stock SET stock_qty = 0 WHERE product_code = '1000126' AND option_no = 1");
		assertThatThrownBy(() -> placeService.place(sheet, OrderTestData.place(sheet.key(), null, 0), "PC_WEB", "198.51.100.9"))
				.isInstanceOf(OrderException.class).hasMessageContaining("품절");
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM orders WHERE member_id = ?", Integer.class, ME)).isZero();
	}

	@Test
	void 장바구니에서_고른_줄로_주문서를_열고_없는_상품은_막는다() {
		jdbc.update("INSERT INTO cart_item (member_id, product_code, option_no, quantity, created_by, updated_by) VALUES (?, '1000126', 1, 2, ?, ?)",
				ME, ME, ME);
		OrderSheet s = sheetService.open(ME, null, List.of(SHIRT, BOOTS));
		assertThat(s.fromCart()).isTrue();
		assertThat(s.items()).singleElement().satisfies(i -> assertThat(i.quantity()).isEqualTo(2));
		assertThatThrownBy(() -> sheetService.open(ME, null, List.of(BOOTS))).hasMessageContaining("골라 주세요");
		assertThatThrownBy(() -> sheetService.open(ME, List.of(new CartAddLine("1000202", 3, 1)), null)).hasMessageContaining("품절");
	}

	@Test
	void 결제하지_않은_주문이_3건이면_더_주문할_수_없고_취소하면_다시_된다() {
		PaymentStart first = null;
		for (int i = 0; i < 3; i++) {
			OrderSheet sheet = sheet();
			PaymentStart s = placeService.place(sheet, OrderTestData.place(sheet.key(), null, 0), "PC_WEB", "198.51.100.9");
			first = first == null ? s : first;
			// 이미 만든 주문의 결제창은 다시 열 수 있음
			assertThat(placeService.place(sheet, OrderTestData.place(sheet.key(), null, 0), "PC_WEB", "198.51.100.9").orderNo()).isEqualTo(s.orderNo());
		}
		int before = stock("1000501", 1);
		OrderSheet fourth = sheet();
		assertThatThrownBy(() -> placeService.place(fourth, OrderTestData.place(fourth.key(), null, 0), "PC_WEB", "198.51.100.9"))
				.hasMessageContaining("결제하지 않은 주문이 3건");
		assertThat(stock("1000501", 1)).isEqualTo(before);
		cancelService.cancelByCustomer(ME, first.orderNo());
		assertThat(placeService.place(fourth, OrderTestData.place(fourth.key(), null, 0), "PC_WEB", "198.51.100.9").orderNo()).isNotBlank();
	}
}
