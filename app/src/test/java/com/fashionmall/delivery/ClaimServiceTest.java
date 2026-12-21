package com.fashionmall.delivery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.delivery.dto.ClaimRequest;
import com.fashionmall.delivery.dto.ClaimView;
import com.fashionmall.delivery.service.ClaimService;
import com.fashionmall.order.dto.MyOrderView;
import com.fashionmall.order.dto.PayMethodPick;
import com.fashionmall.order.service.MyOrderService;
import com.fashionmall.order.service.OrderException;
import com.fashionmall.payment.pg.TossPaymentsClient;
import com.fashionmall.payment.service.PaymentService;

import tools.jackson.databind.json.JsonMapper;

/**
 * 반품·교환 신청 (고객 쪽). 기초 데이터: doha90의 20261117000001 = 아뜰리에 눈 코트 1벌 배송 완료(11-20, 카드 결제, 무료 배송 기준 5만 원),
 * minseo22의 20261113000001 = 트레드 랩 부츠 배송 완료(11-16, 11월 휴대폰 결제 → 계좌 환불, 환불 계좌 있음),
 * minseo22의 20261125000001 = 가방 반품 완료(기초 데이터 신청 1건). 고객 사유 기한(7일)을 보려고 배송 완료 시각을 테스트 안에서 바꿈.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ClaimServiceTest {

	static final String COAT_ORDER = "20261117000001";
	static final String BOOTS_ORDER = "20261113000001";
	static final PayMethodPick CARD = new PayMethodPick("CARD", null);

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

	@BeforeEach
	void setUp() {
		given(toss.clientKey()).willReturn("test_gck_fake");
	}

	/** 배송 완료를 며칠 전으로 */
	private void deliveredDaysAgo(String orderNo, int days) {
		jdbc.update("UPDATE delivery_shipment SET delivered_at = NOW() - INTERVAL ? DAY WHERE order_no = ? AND claim_no IS NULL", days,
				orderNo);
	}

	private static ClaimRequest req(String orderNo, String type, String reasonType, Integer exchangeOptionNo, PayMethodPick pick) {
		return new ClaimRequest(orderNo, 1, type, 1, reasonType, null, exchangeOptionNo, "PICKUP", null, null, null, null, pick);
	}

	private static TossPaymentsClient.Result json(String json) {
		return new TossPaymentsClient.Result(true, JsonMapper.builder().build().readTree(json), null, null);
	}

	@Test
	void 신청_화면은_남은_수량과_교환_옵션과_예상_환불() {
		deliveredDaysAgo(COAT_ORDER, 2);
		ClaimView.Form f = claims.form("doha90", COAT_ORDER, 1);
		assertThat(f.item().claimable()).isEqualTo(1);
		assertThat(f.customerReasonOpen()).isTrue();
		assertThat(f.returnFee()).isEqualTo(3000);
		assertThat(f.exchangeFee()).isEqualTo(6000);
		assertThat(f.exchangeOptions()).hasSize(5).extracting(ClaimView.ExchangeOption::optionNo).doesNotContain(5);
		// 코트만 산 무료 배송 주문이라 반품하면 무료 배송 기준 아래 → 처음 배송비 3,000원을 뺌
		assertThat(f.estimates()).singleElement().satisfies(e -> {
			assertThat(e.productAmount()).isEqualTo(398000);
			assertThat(e.shippingDeduct()).isEqualTo(3000);
		});
		assertThat(f.needsAccount()).isFalse();
		assertThat(f.pickup().name()).isNotBlank();
		assertThat(f.banks()).isNotEmpty();

		// 휴대폰 결제(지난달)는 계좌 환불, 등록된 계좌를 가려서
		ClaimView.Form boots = claims.form("minseo22", BOOTS_ORDER, 1);
		assertThat(boots.needsAccount()).isTrue();
		assertThat(boots.refundAccount()).isNotNull();

		assertThatThrownBy(() -> claims.form("hyunwoo88", COAT_ORDER, 1)).isInstanceOf(PaymentService.OrderNotFoundException.class);
		assertThatThrownBy(() -> claims.form("minseo22", "20261125000001", 1)).isInstanceOf(OrderException.class)
				.hasMessageContaining("이미 반품");
	}

	@Test
	void 반품_신청은_고객_사유면_반품_배송비를_환불에서_차감하고_철회할_수_있다() {
		deliveredDaysAgo(COAT_ORDER, 2);
		ClaimView.Started s = claims.request("doha90", req(COAT_ORDER, "RETURN", "SIZE", null, null));
		assertThat(s.claimNo()).isEqualTo(1);
		assertThat(s.payment()).isNull();
		assertThat(jdbc.queryForMap("SELECT fault_type, claim_shipping_fee, fee_pay_method, status FROM delivery_claim WHERE order_no = ?",
				COAT_ORDER)).containsEntry("fault_type", "CUSTOMER").containsEntry("claim_shipping_fee", 3000L)
				.containsEntry("fee_pay_method", "REFUND_DEDUCT").containsEntry("status", "REQUESTED");
		assertThat(jdbc.queryForObject("SELECT pickup_zipcode FROM delivery_claim_pickup WHERE order_no = ?", String.class, COAT_ORDER))
				.hasSize(5);

		// 진행 중이면 구매 확정·다시 신청 불가, 목록에 신청으로
		assertThatThrownBy(() -> my.confirm("doha90", COAT_ORDER, 1)).isInstanceOf(OrderException.class);
		assertThatThrownBy(() -> claims.form("doha90", COAT_ORDER, 1)).hasMessageContaining("모든 수량");
		ClaimView.Claim c = claims.list("doha90").claims().get(0);
		assertThat(c.statusText()).isEqualTo("신청");
		assertThat(c.feeText()).contains("3,000원");
		assertThat(c.canWithdraw()).isTrue();
		assertThat(c.lines()).singleElement().satisfies(l -> assertThat(l.exchangeOption()).isNull()); // 반품은 교환 옵션 없음
		MyOrderView.Item coat = my.orders("doha90", 3, "ALL", 1).orders().get(0).items().get(0);
		assertThat(coat.note()).isEqualTo("반품 신청");

		// 철회하면 다시 신청할 수 있음
		assertThat(claims.withdraw("doha90", COAT_ORDER, 1)).isZero();
		assertThat(jdbc.queryForObject("SELECT status FROM delivery_claim WHERE order_no = ?", String.class, COAT_ORDER))
				.isEqualTo("WITHDRAWN");
		assertThat(jdbc.queryForList("SELECT status FROM delivery_claim_history WHERE order_no = ? ORDER BY history_no", String.class,
				COAT_ORDER)).containsExactly("REQUESTED", "WITHDRAWN");
		assertThatThrownBy(() -> claims.withdraw("doha90", COAT_ORDER, 1)).hasMessageContaining("이미 철회");
		assertThat(claims.form("doha90", COAT_ORDER, 1).item().claimable()).isEqualTo(1);
	}

	@Test
	void 고객_사유는_7일_판매자_사유는_90일() {
		deliveredDaysAgo(COAT_ORDER, 10);
		assertThat(claims.form("doha90", COAT_ORDER, 1).customerReasonOpen()).isFalse();
		assertThatThrownBy(() -> claims.request("doha90", req(COAT_ORDER, "RETURN", "CHANGE_MIND", null, null)))
				.hasMessageContaining("7일");
		// 불량은 판매자 사유: 배송비 없음
		claims.request("doha90", req(COAT_ORDER, "RETURN", "DEFECT", null, null));
		assertThat(jdbc.queryForMap("SELECT fault_type, claim_shipping_fee, fee_pay_method FROM delivery_claim WHERE order_no = ?",
				COAT_ORDER)).containsEntry("fault_type", "SELLER").containsEntry("claim_shipping_fee", 0L)
				.containsEntry("fee_pay_method", "NONE");
	}

	@Test
	void 잘못된_신청은_막는다() {
		deliveredDaysAgo(COAT_ORDER, 2);
		assertThatThrownBy(() -> claims.request("doha90", req(COAT_ORDER, "EXCHANGE", "SIZE", 5, CARD)))
				.hasMessageContaining("교환할 수 없는 옵션");
		assertThatThrownBy(() -> claims.request("doha90", req(COAT_ORDER, "EXCHANGE", "SIZE", null, CARD)))
				.hasMessageContaining("옵션을 골라");
		assertThatThrownBy(() -> claims.request("doha90", req(COAT_ORDER, "RETURN", "ETC", null, null))).hasMessageContaining("기타 사유");
		assertThatThrownBy(() -> claims.request("doha90", new ClaimRequest(COAT_ORDER, 1, "RETURN", 2, "SIZE", null, null, "PICKUP", null,
				null, null, null, null))).hasMessageContaining("1~1개");
		assertThatThrownBy(() -> claims.request("doha90", new ClaimRequest(COAT_ORDER, 1, "RETURN", 1, "SIZE", null, null, "SELF_SEND",
				null, "CJ", "12-34", null, null))).hasMessageContaining("송장 번호");
		jdbc.update("UPDATE product_option_stock SET stock_qty = 0 WHERE product_code = '1000123' AND option_no = 4");
		assertThatThrownBy(() -> claims.request("doha90", req(COAT_ORDER, "EXCHANGE", "SIZE", 4, CARD))).hasMessageContaining("재고");
		assertThatThrownBy(() -> claims.request("doha90", req(COAT_ORDER, "EXCHANGE", "SIZE", 6, new PayMethodPick("VIRTUAL_ACCOUNT", null))))
				.hasMessageContaining("가상계좌");
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM delivery_claim WHERE order_no = ?", Integer.class, COAT_ORDER)).isZero();
	}

	@Test
	void 교환은_배송비를_결제하고_철회하면_결제를_취소한다() {
		deliveredDaysAgo(COAT_ORDER, 2);
		ClaimView.Started s = claims.request("doha90", req(COAT_ORDER, "EXCHANGE", "SIZE", 6, CARD));
		assertThat(s.payment()).isNotNull();
		assertThat(s.payment().amount()).isEqualTo(6000);
		assertThat(claims.list("doha90").claims().get(0).statusText()).isEqualTo("배송비 결제 대기");

		given(toss.confirm("tgen_fee_1", s.payment().orderId(), 6000)).willReturn(json("""
				{"paymentKey":"tgen_fee_1","status":"DONE","method":"카드","totalAmount":6000,"approvedAt":"2026-12-21T15:30:00+09:00",
				 "card":{"issuerCode":"41","number":"54091234****123*","installmentPlanMonths":0,"approveNo":"00077777"}}"""));
		PaymentService.Confirmed c = paymentService.confirm("doha90", s.payment().orderId(), "tgen_fee_1", 6000);
		assertThat(c.status()).isEqualTo("CLAIM_FEE_PAID");
		assertThat(c.claimNo()).isEqualTo(s.claimNo());
		ClaimView.Claim listed = claims.list("doha90").claims().get(0);
		assertThat(listed.statusText()).isEqualTo("신청");
		assertThat(listed.feeText()).contains("결제 완료");
		assertThat(listed.lines().get(0).exchangeOption()).isNotBlank();
		// 주문의 결제는 그대로 (주문 상세 결제 내역에 배송비 결제 줄)
		assertThat(jdbc.queryForObject("SELECT status FROM orders WHERE order_no = ?", String.class, COAT_ORDER)).isEqualTo("PAID");
		assertThat(my.detail("doha90", COAT_ORDER).ledger()).anySatisfy(l -> assertThat(l.label()).startsWith("반품·교환 배송비 결제"));

		given(toss.cancel(eq("tgen_fee_1"), anyString(), eq(6000L), anyString())).willReturn(json("""
				{"paymentKey":"tgen_fee_1","status":"CANCELED","cancels":[{"transactionKey":"tcancel_1","cancelAmount":6000,
				 "canceledAt":"2026-12-21T16:00:00+09:00"}]}"""));
		assertThat(claims.withdraw("doha90", COAT_ORDER, s.claimNo())).isEqualTo(6000);
		assertThat(jdbc.queryForObject("SELECT SUM(amount) FROM payment WHERE order_no = ? AND payment_type = 'CLAIM_FEE' AND status = 'COMPLETED'",
				Long.class, COAT_ORDER)).isZero();
		assertThat(claims.list("doha90").claims().get(0).feeText()).contains("결제 취소");
	}

	@Test
	void 배송비를_결제하지_않은_교환은_30분_뒤_자동_철회() {
		deliveredDaysAgo(COAT_ORDER, 2);
		ClaimView.Started s = claims.request("doha90", req(COAT_ORDER, "EXCHANGE", "COLOR", 1, CARD));
		assertThat(claims.withdrawFeeExpired(COAT_ORDER, s.claimNo())).isFalse(); // 아직 30분 전
		jdbc.update("UPDATE delivery_claim SET created_at = NOW() - INTERVAL 31 MINUTE WHERE order_no = ?", COAT_ORDER);
		assertThat(claims.findFeeExpired()).anySatisfy(c -> assertThat(c.getOrderNo()).isEqualTo(COAT_ORDER));
		assertThat(claims.withdrawFeeExpired(COAT_ORDER, s.claimNo())).isTrue();
		assertThat(jdbc.queryForObject("SELECT status FROM delivery_claim WHERE order_no = ?", String.class, COAT_ORDER))
				.isEqualTo("WITHDRAWN");
		assertThat(jdbc.queryForObject("SELECT status FROM payment WHERE order_no = ? AND payment_type = 'CLAIM_FEE'", String.class,
				COAT_ORDER)).isEqualTo("FAILED");
		// 철회된 신청의 결제창이 뒤늦게 성공으로 돌아와도 승인하지 않음
		assertThatThrownBy(() -> paymentService.confirm("doha90", s.payment().orderId(), "tgen_late", 6000))
				.isInstanceOf(OrderException.class);
	}

	@Test
	void 계좌_환불이_필요하면_환불_계좌를_받아_암호화해_저장() {
		deliveredDaysAgo(BOOTS_ORDER, 3);
		jdbc.update("DELETE FROM member_refund_account WHERE member_id = 'minseo22'");
		assertThatThrownBy(() -> claims.request("minseo22", req(BOOTS_ORDER, "RETURN", "SIZE", null, null)))
				.hasMessageContaining("환불 계좌");
		claims.request("minseo22", new ClaimRequest(BOOTS_ORDER, 1, "RETURN", 1, "SIZE", null, null, "SELF_SEND",
				new ClaimRequest.Pickup("이민서", "010-1234-5678", "13529", "경기 성남시 분당구 판교역로 166", "B동 702호"), "CJ",
				"6123-4567-8901", new ClaimRequest.Account("088", "110-123-456789", "이민서"), null));
		String enc = jdbc.queryForObject("SELECT account_no_enc FROM member_refund_account WHERE member_id = 'minseo22'", String.class);
		assertThat(enc).doesNotContain("110123456789");
		assertThat(jdbc.queryForObject("SELECT invoice_no FROM delivery_claim_pickup WHERE order_no = ?", String.class, BOOTS_ORDER))
				.isEqualTo("612345678901");
		ClaimView.Claim c = claims.list("minseo22").claims().get(0);
		assertThat(c.pickupText()).isEqualTo("직접 보내기");
		assertThat(c.canInvoice()).isTrue();
	}
}
