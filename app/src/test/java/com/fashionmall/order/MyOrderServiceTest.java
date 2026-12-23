package com.fashionmall.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.order.dto.MyOrderView;
import com.fashionmall.order.service.MyOrderService;
import com.fashionmall.order.service.OrderException;
import com.fashionmall.payment.service.PaymentService;

/**
 * 마이페이지 주문. 기초 데이터: doha90은 주문 3건(10-06 두 상품 구매 확정, 10-23 구매 확정, 11-17 코트 배송 완료),
 * jiwoo01의 20261120000001은 니트 부분 취소(97,069원 카드 환불), minseo22의 20261125000001은 가방 반품 완료.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class MyOrderServiceTest {

	@Autowired
	MyOrderService my;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	Clock clock;

	@Test
	void 주문_내역은_최근_주문부터_기간과_상태로_거른다() {
		MyOrderView.Page p = my.orders("doha90", 3, "ALL", 1);
		assertThat(p.total()).isEqualTo(3);
		assertThat(p.orders()).extracting(MyOrderView.Order::orderNo).containsExactly("20261117000001", "20261023000001", "20261006000001");
		MyOrderView.Item coat = p.orders().get(0).items().get(0);
		assertThat(coat.statusText()).isEqualTo("배송 완료");
		assertThat(coat.canConfirm()).isTrue();
		assertThat(coat.canClaim()).isTrue();
		assertThat(coat.imageUrl()).startsWith("https://");
		assertThat(p.orders().get(2).items()).hasSize(2);
		assertThat(p.summary().nickname()).isNotBlank();
		assertThat(p.summary().gradeName()).isNotBlank();

		assertThat(my.orders("doha90", 3, "CONFIRMED", 1).total()).isEqualTo(2);
		assertThat(my.orders("doha90", 3, "DELIVERED", 1).orders()).singleElement()
				.satisfies(o -> assertThat(o.orderNo()).isEqualTo("20261117000001"));
		assertThat(my.orders("doha90", 1, "ALL", 1).total()).isZero(); // 11-21 이후 주문 없음
		// 틀린 값은 기본값
		MyOrderView.Page wrong = my.orders("doha90", 7, "BOGUS", 99);
		assertThat(wrong.period()).isEqualTo(3);
		assertThat(wrong.status()).isEqualTo("ALL");
		assertThat(wrong.page()).isEqualTo(1);
	}

	@Test
	void 구매_확정한_상품은_확정일과_리뷰_버튼() {
		MyOrderView.Item bag = my.orders("doha90", 3, "ALL", 1).orders().get(1).items().get(0);
		assertThat(bag.statusText()).isEqualTo("구매 확정");
		assertThat(bag.note()).endsWith("확정");
		assertThat(bag.canConfirm()).isFalse();
		assertThat(bag.canReview() || bag.hasReview()).isTrue();
	}

	@Test
	void 주문_상세는_브랜드별_출고와_결제_원장과_취소_상세() {
		MyOrderView.Detail d = my.detail("jiwoo01", "20261120000001");
		assertThat(d.groups()).hasSize(2);
		MyOrderView.BrandGroup noon = d.groups().get(0);
		assertThat(noon.items()).hasSize(2);
		MyOrderView.Item knit = noon.items().stream().filter(i -> i.status().equals("CANCELLED")).findFirst().orElseThrow();
		assertThat(knit.statusText()).isEqualTo("취소 완료");
		assertThat(knit.note()).isEqualTo("97,069원 환불");
		assertThat(noon.shipments()).singleElement().satisfies(s -> {
			assertThat(s.carrierName()).isEqualTo("CJ대한통운");
			assertThat(s.invoiceNo()).isEqualTo("612345678901");
			assertThat(s.statusText()).isEqualTo("배송 완료");
			assertThat(s.tracking()).isNotEmpty();
			assertThat(s.tracking().get(0).eventText()).isEqualTo("배송 완료"); // 최근 이벤트부터
		});

		assertThat(d.ledger()).hasSize(2);
		assertThat(d.ledger().get(0).label()).startsWith("결제 (");
		assertThat(d.ledger().get(1).label()).startsWith("부분 취소 · ");
		assertThat(d.ledger().get(1).amount()).isEqualTo(-97069);
		assertThat(d.remainAmount()).isEqualTo(653000 - 97069);
		assertThat(d.cancels()).singleElement().satisfies(c -> {
			assertThat(c.reasonText()).startsWith("단순 변심");
			assertThat(c.refundText()).isEqualTo("카드 승인 취소");
			assertThat(c.lines()).singleElement().satisfies(l -> assertThat(l.cancelAmount()).isEqualTo(97069));
		});
		assertThat(d.delivery().zipcode()).isEqualTo("04779");
	}

	@Test
	void 반품_완료_상품과_다른_회원의_주문() {
		MyOrderView.Detail d = my.detail("minseo22", "20261125000001");
		MyOrderView.Item bag = d.groups().get(0).items().get(0);
		assertThat(bag.statusText()).isEqualTo("반품 완료");
		assertThat(bag.canConfirm()).isFalse();
		assertThat(d.ledger()).anySatisfy(l -> assertThat(l.label()).startsWith("반품 환불"));
		assertThatThrownBy(() -> my.detail("hyunwoo88", "20261120000001")).isInstanceOf(PaymentService.OrderNotFoundException.class);
		assertThatThrownBy(() -> my.detail("jiwoo01", "29990101000001")).isInstanceOf(PaymentService.OrderNotFoundException.class);
	}

	@Test
	void 구매_확정하면_상태_이력_구매_적립() {
		int before = jdbc.queryForObject("SELECT point_balance FROM member_point WHERE member_id = 'doha90'", Integer.class);
		int expect = jdbc.queryForObject("SELECT earn_point FROM order_item WHERE order_no = '20261117000001' AND item_no = 1", Integer.class);

		assertThat(my.confirm("doha90", "20261117000001", 1)).isEqualTo(expect);
		assertThat(jdbc.queryForObject("SELECT status FROM order_item WHERE order_no = '20261117000001' AND item_no = 1", String.class))
				.isEqualTo("CONFIRMED");
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM order_item_history WHERE order_no = '20261117000001' AND item_no = 1 "
				+ "AND prev_status = 'DELIVERED' AND status = 'CONFIRMED' AND actor_type = 'CUSTOMER'", Integer.class)).isEqualTo(1);
		assertThat(jdbc.queryForObject("SELECT point_balance FROM member_point WHERE member_id = 'doha90'", Integer.class))
				.isEqualTo(before + expect);
		assertThat(jdbc.queryForObject("SELECT remaining_point FROM member_point_history WHERE member_id = 'doha90' "
				+ "AND change_type = 'EARN_ORDER' AND order_no = '20261117000001' AND item_no = 1", Integer.class)).isEqualTo(expect);

		assertThatThrownBy(() -> my.confirm("doha90", "20261117000001", 1)).isInstanceOf(OrderException.class).hasMessageContaining("이미");
		assertThatThrownBy(() -> my.confirm("hyunwoo88", "20261113000001", 1)).isInstanceOf(PaymentService.OrderNotFoundException.class);
		// 배송 전 상품
		assertThatThrownBy(() -> my.confirm("sumin03", "20261126000001", 1)).hasMessageContaining("배송이 끝난");
	}

	// ---------------------------------------------------------------- 자동 구매 확정

	static final String COAT = "20261117000001";

	/** 코트 주문의 배송 완료를 며칠(+ 몇 분) 전으로 */
	private void delivered(int days, int minutes) {
		LocalDateTime at = LocalDateTime.now(clock).withNano(0).minusDays(days).minusMinutes(minutes);
		jdbc.update("UPDATE delivery_shipment SET delivered_at = ? WHERE order_no = ?", at, COAT);
	}

	private boolean listed() {
		return my.findAutoConfirmable().stream().anyMatch(i -> i.getOrderNo().equals(COAT));
	}

	@Test
	void 배송_완료_7일이_지나면_자동으로_구매_확정하고_적립한다() {
		int before = jdbc.queryForObject("SELECT point_balance FROM member_point WHERE member_id = 'doha90'", Integer.class);
		delivered(7, -5); // 7일이 되기 5분 전: 아직 반품을 신청할 수 있음
		assertThat(listed()).isFalse();
		assertThat(my.autoConfirm(COAT, 1)).isFalse();

		delivered(7, 5);
		assertThat(listed()).isTrue();
		assertThat(my.autoConfirm(COAT, 1)).isTrue();
		assertThat(jdbc.queryForMap("SELECT status, updated_by FROM order_item WHERE order_no = ? AND item_no = 1", COAT))
				.containsEntry("status", "CONFIRMED").containsEntry("updated_by", "SYSTEM");
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM order_item_history WHERE order_no = ? AND item_no = 1 AND status = 'CONFIRMED' "
				+ "AND actor_type = 'SYSTEM' AND created_by = 'SYSTEM' AND reason LIKE '%자동 구매 확정'", Integer.class, COAT)).isEqualTo(1);
		assertThat(jdbc.queryForObject("SELECT point_balance FROM member_point WHERE member_id = 'doha90'", Integer.class))
				.isEqualTo(before + 7960);
		// 두 번 적립하지 않음
		assertThat(listed()).isFalse();
		assertThat(my.autoConfirm(COAT, 1)).isFalse();
		// 배송 전 상품
		assertThat(my.autoConfirm("20261126000001", 1)).isFalse();
	}

	@Test
	void 진행_중인_반품_교환이_있으면_건너뛰고_교환은_재배송_도착부터_7일() {
		delivered(20, 0);
		jdbc.update("INSERT INTO delivery_claim (order_no, claim_no, brand_id, claim_type, claim_reason_type, fault_type, fee_pay_method, status, created_by, updated_by) "
				+ "VALUES (?, 1, 'atelier-noon', 'EXCHANGE', 'DEFECT', 'SELLER', 'NONE', 'REQUESTED', 'doha90', 'doha90')", COAT);
		jdbc.update("INSERT INTO delivery_claim_item (order_no, claim_no, item_no, brand_id, quantity, product_code, exchange_option_no, created_by, updated_by) "
				+ "SELECT order_no, 1, item_no, brand_id, 1, product_code, option_no, 'doha90', 'doha90' FROM order_item WHERE order_no = ? AND item_no = 1", COAT);
		assertThat(listed()).isFalse();
		assertThat(my.autoConfirm(COAT, 1)).isFalse();

		// 교환 완료, 재배송이 3일 전에 도착
		jdbc.update("UPDATE delivery_claim SET status = 'COMPLETED', approved_at = NOW(), collected_at = NOW(), closed_at = NOW() WHERE order_no = ?", COAT);
		jdbc.update("INSERT INTO delivery_shipment (order_no, shipment_no, brand_id, claim_no, carrier_code, invoice_no, status, invoiced_at, shipped_at, delivered_at, created_by, updated_by) "
				+ "SELECT order_no, 9, brand_id, 1, carrier_code, '999999999999', 'DELIVERED', invoiced_at, shipped_at, ?, 'SYSTEM', 'SYSTEM' "
				+ "FROM delivery_shipment WHERE order_no = ? AND shipment_no = 1", LocalDateTime.now(clock).withNano(0).minusDays(3), COAT);
		jdbc.update("INSERT INTO delivery_shipment_item (order_no, item_no, shipment_no, brand_id, quantity, created_by, updated_by) "
				+ "VALUES (?, 1, 9, 'atelier-noon', 1, 'SYSTEM', 'SYSTEM')", COAT);
		assertThat(listed()).isFalse();
		assertThat(my.autoConfirm(COAT, 1)).isFalse();
		jdbc.update("UPDATE delivery_shipment SET delivered_at = delivered_at - INTERVAL 5 DAY WHERE order_no = ? AND shipment_no = 9", COAT);
		assertThat(listed()).isTrue();
		assertThat(my.autoConfirm(COAT, 1)).isTrue();
	}

	@Test
	void 비회원_주문은_적립_없이_자동_구매_확정() {
		delivered(8, 0);
		jdbc.update("UPDATE orders SET member_id = NULL, guest_password_hash = 'x', point_amount = 0 WHERE order_no = ?", COAT);
		int rows = jdbc.queryForObject("SELECT COUNT(*) FROM member_point_history", Integer.class);
		assertThat(my.autoConfirm(COAT, 1)).isTrue();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM member_point_history", Integer.class)).isEqualTo(rows);
	}
}
