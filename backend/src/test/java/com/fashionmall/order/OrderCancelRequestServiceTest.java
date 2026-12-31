package com.fashionmall.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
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

import com.fashionmall.delivery.service.ClaimService;
import com.fashionmall.member.service.MemberJoinService;
import com.fashionmall.order.dto.CancelOrderRequest;
import com.fashionmall.order.dto.CancelView;
import com.fashionmall.order.dto.CartAddLine;
import com.fashionmall.order.dto.MyOrderView;
import com.fashionmall.order.dto.OrderSheet;
import com.fashionmall.order.dto.PaymentStart;
import com.fashionmall.order.mapper.OrderMapper;
import com.fashionmall.order.service.MyOrderService;
import com.fashionmall.order.service.OrderCancelRequestService;
import com.fashionmall.order.service.OrderException;
import com.fashionmall.order.service.OrderPlaceService;
import com.fashionmall.order.service.OrderPricing;
import com.fashionmall.order.service.OrderSheetService;
import com.fashionmall.payment.pg.TossPaymentsClient;
import com.fashionmall.payment.service.PaymentService;

import tools.jackson.databind.json.JsonMapper;

/**
 * 결제 후 주문 취소: 주문 접수 상품은 바로 취소(토스 부분 취소·재고·쿠폰·포인트), 상품 준비중이면 취소 신청(철회 가능).
 * 새로 가입한 회원이 부츠(트레드 랩, 배송비 3,000) + 셔츠(아뜰리에 눈, 5만 원 이상 무료)를 카드로 결제. 결제사는 가짜.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class OrderCancelRequestServiceTest {

	static final String ME = "cancelbuyer";

	@Autowired
	MemberJoinService joinService;
	@Autowired
	OrderSheetService sheetService;
	@Autowired
	OrderPlaceService placeService;
	@Autowired
	PaymentService paymentService;
	@Autowired
	OrderMapper orderMapper;
	@Autowired
	OrderCancelRequestService cancelService;
	@Autowired
	MyOrderService myOrderService;
	@Autowired
	ClaimService claimService;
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
				{"paymentKey":"tgen_cancel_key","orderId":"%s","status":"DONE","method":"카드","totalAmount":%d,
				 "approvedAt":"2026-12-21T15:30:00+09:00",
				 "card":{"issuerCode":"41","number":"54091234****123*","installmentPlanMonths":0,"approveNo":"00077777"},
				 "easyPay":null,"virtualAccount":null,"transfer":null}""".formatted(orderId, amount);
		return new TossPaymentsClient.Result(true, JsonMapper.builder().build().readTree(json), null, null);
	}

	private static int seq = 0;

	private static TossPaymentsClient.Result cancelled(long amount) {
		String json = """
				{"paymentKey":"tgen_cancel_key","status":"PARTIAL_CANCELED",
				 "cancels":[{"transactionKey":"tcancel_%d","cancelAmount":%d,"canceledAt":"2026-12-21T16:00:00+09:00"}]}"""
				.formatted(++seq, amount);
		return new TossPaymentsClient.Result(true, JsonMapper.builder().build().readTree(json), null, null);
	}

	/** 주문하고 카드 결제까지 → 주문 번호 */
	private String paidOrder(List<CartAddLine> lines, OrderPricing.Choice coupons, int point) {
		OrderSheet sheet = sheetService.open(ME, lines, null);
		PaymentStart s = placeService.place(sheet, OrderTestData.place(sheet.key(), coupons, point), "PC_WEB", "198.51.100.9");
		given(toss.confirm("tgen_cancel_key", s.orderId(), s.amount())).willReturn(done(s.orderId(), s.amount()));
		paymentService.confirm(ME, s.orderId(), "tgen_cancel_key", s.amount());
		return s.orderNo();
	}

	private int itemNo(String orderNo, String productCode) {
		return jdbc.queryForObject("SELECT item_no FROM order_item WHERE order_no = ? AND product_code = ?", Integer.class, orderNo, productCode);
	}

	private CancelOrderRequest req(String orderNo, int itemNo, int qty, String reasonType) {
		return new CancelOrderRequest(orderNo, List.of(new CancelOrderRequest.Pick(itemNo, qty)), reasonType, null,
				null);
	}

	private int stock(String productCode) {
		return jdbc.queryForObject("SELECT stock_qty FROM product_option_stock WHERE product_code = ? AND option_no = 1", Integer.class,
				productCode);
	}

	private String couponStatus(int no) {
		return jdbc.queryForObject("SELECT status FROM member_coupon WHERE member_id = ? AND member_coupon_no = ?", String.class, ME, no);
	}

	private int balance() {
		return jdbc.queryForObject("SELECT point_balance FROM member_point WHERE member_id = ?", Integer.class, ME);
	}

	@Test
	void 브랜드마다_나눠_모두_취소하면_결제_금액을_다_돌려주고_쿠폰_포인트_재고도() {
		int bootsStock = stock("1000501");
		int shirtStock = stock("1000126");
		String orderNo = paidOrder(List.of(new CartAddLine("1000501", 1, 1), new CartAddLine("1000126", 1, 1)), OrderTestData.allCoupons(),
				3000);
		int boots = itemNo(orderNo, "1000501");
		int shirt = itemNo(orderNo, "1000126");

		// 주문 내역: 주문 접수라 취소 버튼
		MyOrderView.Detail d = myOrderService.detail(ME, orderNo);
		assertThat(d.groups()).flatExtracting(MyOrderView.BrandGroup::items).allMatch(MyOrderView.Item::canCancel);

		// 셔츠 (아뜰리에 눈): 상품 몫 79,000 − 장바구니 쿠폰 몫 2,523 − 포인트 몫 764, 배송비는 처음부터 무료
		CancelView.Form f = cancelService.form(ME, orderNo, shirt);
		assertThat(f.picked()).containsExactly(shirt);
		assertThat(f.brands()).hasSize(2);
		assertThat(f.lines()).hasSize(2).allSatisfy(l -> assertThat(l.cancellable()).isEqualTo(1));
		assertThat(f.needsAccount()).isFalse();
		assertThat(f.refundTo()).isEqualTo("카드 승인 취소");
		CancelView.Estimate e = cancelService.estimate(ME, req(orderNo, shirt, 1, "CHANGE_MIND"));
		assertThat(e.refundAmount()).isEqualTo(79000 - 2523 - 764);
		assertThat(e.pointRefund()).isEqualTo(764);
		assertThat(e.needsApproval()).isFalse();

		CancelView.Done r1 = cancelService.request(ME, req(orderNo, shirt, 1, "CHANGE_MIND"));
		assertThat(r1.completed()).isTrue();
		assertThat(r1.refundAmount()).isEqualTo(75713);
		verify(toss).cancel("tgen_cancel_key", "고객 주문 취소", 75713L, "order-cancel-" + orderNo + "-1");
		var cancel = jdbc.queryForMap("SELECT * FROM payment WHERE order_no = ? AND tx_type = 'CANCEL'", orderNo);
		assertThat(cancel.get("amount")).isEqualTo(-75713L);
		assertThat(cancel.get("cancel_request_no")).isEqualTo(1);
		assertThat(cancel.get("refund_method")).isEqualTo("PG_CANCEL");
		assertThat(cancel.get("pg_tx_id")).isEqualTo("tcancel_" + seq);
		assertThat(jdbc.queryForObject("SELECT cancelled_amount FROM payment WHERE order_no = ? AND payment_no = 1", Long.class, orderNo))
				.isEqualTo(75713L);
		assertThat(jdbc.queryForObject("SELECT status FROM order_item WHERE order_no = ? AND item_no = ?", String.class, orderNo, shirt))
				.isEqualTo("CANCELLED");
		assertThat(stock("1000126")).isEqualTo(shirtStock);
		assertThat(balance()).isEqualTo(764);
		assertThat(couponStatus(1)).isEqualTo("USED"); // 부츠에 아직 쓰는 중 (최소 3만 원 이상 남음)
		assertThat(jdbc.queryForList("SELECT action_type FROM order_cancel_request_history WHERE order_no = ? ORDER BY history_no",
				String.class, orderNo)).containsExactly("REQUEST", "COMPLETE", "REFUND_COMPLETE", "STOCK_RESTORE");
		assertThat(jdbc.queryForObject("SELECT status FROM orders WHERE order_no = ?", String.class, orderNo)).isEqualTo("PAID");
		assertThatThrownBy(() -> cancelService.form(ME, orderNo, shirt)).hasMessageContaining("이미 취소한");

		// 부츠 (트레드 랩): 브랜드 상품을 다 취소해 배송비 3,000 환불, 쿠폰 3장 모두 돌려줌, 주문 취소
		CancelView.Done r2 = cancelService.request(ME, req(orderNo, boots, 1, "CHANGE_MIND"));
		assertThat(r2.refundAmount()).isEqualTo(239000 - 15477 - 2236 + 3000);
		assertThat(r1.refundAmount() + r2.refundAmount()).isEqualTo(300000); // 결제 금액 전부
		assertThat(jdbc.queryForObject("SELECT shipping_refund_amount FROM payment_cancel_item WHERE order_no = ? AND item_no = ?", Long.class,
				orderNo, boots)).isEqualTo(3000L);
		assertThat(couponStatus(1)).isEqualTo("ACTIVE");
		assertThat(couponStatus(2)).isEqualTo("ACTIVE");
		assertThat(couponStatus(3)).isEqualTo("ACTIVE");
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM order_coupon WHERE order_no = ? AND restored_at IS NOT NULL", Integer.class,
				orderNo)).isEqualTo(3);
		assertThat(balance()).isEqualTo(3000);
		assertThat(stock("1000501")).isEqualTo(bootsStock);
		assertThat(jdbc.queryForObject("SELECT status FROM orders WHERE order_no = ?", String.class, orderNo)).isEqualTo("CANCELLED");

		// 주문 상세 결제 내역 · 취소 상세 · 내역
		MyOrderView.Detail after = myOrderService.detail(ME, orderNo);
		assertThat(after.remainAmount()).isZero();
		assertThat(after.cancels()).hasSize(2);
		assertThat(claimService.list(ME).cancels()).hasSize(2).allSatisfy(c -> assertThat(c.statusText()).isEqualTo("취소 완료"));
	}

	@Test
	void 여러_브랜드를_한_번에_고르면_큰_브랜드부터_브랜드마다_취소하고_예상과_같게_돌려준다() {
		String orderNo = paidOrder(List.of(new CartAddLine("1000501", 1, 1), new CartAddLine("1000126", 1, 1)), OrderTestData.allCoupons(),
				3000);
		jdbc.update("UPDATE coupon SET min_order_amount = 100000 WHERE coupon_code = 'CP2026120001'"); // 부츠 먼저 취소하면 장바구니 쿠폰이 깨짐
		int boots = itemNo(orderNo, "1000501");
		int shirt = itemNo(orderNo, "1000126");

		// 고른 상품 없이 열면 취소할 수 있는 상품 전체
		CancelView.Form f = cancelService.form(ME, orderNo, List.of());
		assertThat(f.picked()).containsExactlyInAnyOrder(boots, shirt);
		CancelOrderRequest all = new CancelOrderRequest(orderNo,
				List.of(new CancelOrderRequest.Pick(shirt, 1), new CancelOrderRequest.Pick(boots, 1)), "CHANGE_MIND", null, null);
		CancelView.Estimate e = cancelService.estimate(ME, all);
		assertThat(e.refundAmount()).isEqualTo(300000);
		assertThat(e.couponDeduct()).isZero(); // 모두 취소라 회수가 아니라 쿠폰 할인
		assertThat(e.notes()).noneMatch(n -> n.contains("최소 주문 금액"));
		assertThat(e.brands()).extracting(CancelView.BrandEstimate::brandId).containsExactly("tread-lab", "atelier-noon");

		CancelView.Done r = cancelService.request(ME, all);
		assertThat(r.completed()).isTrue();
		assertThat(r.failed()).isNull();
		assertThat(r.refundAmount()).isEqualTo(300000);
		assertThat(r.parts()).extracting(CancelView.Part::refundAmount)
				.containsExactlyElementsOf(e.brands().stream().map(CancelView.BrandEstimate::refundAmount).toList());
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM order_cancel_request WHERE order_no = ? AND status = 'COMPLETED'", Integer.class,
				orderNo)).isEqualTo(2);
		assertThat(couponStatus(1)).isEqualTo("ACTIVE");
		assertThat(balance()).isEqualTo(3000);
		assertThat(jdbc.queryForObject("SELECT status FROM orders WHERE order_no = ?", String.class, orderNo)).isEqualTo("CANCELLED");
	}

	@Test
	void 뒤_브랜드의_결제_취소가_실패하면_앞_브랜드는_취소된_채로_알려_준다() {
		String orderNo = paidOrder(List.of(new CartAddLine("1000501", 1, 1), new CartAddLine("1000126", 1, 1)), null, 0);
		int boots = itemNo(orderNo, "1000501");
		int shirt = itemNo(orderNo, "1000126");
		given(toss.cancel(anyString(), anyString(), anyLong(), anyString())).willAnswer(inv -> cancelled(inv.getArgument(2)))
				.willReturn(new TossPaymentsClient.Result(false, null, "PROVIDER_ERROR", "잠시 후 다시 시도해 주세요"));

		CancelView.Done r = cancelService.request(ME, new CancelOrderRequest(orderNo,
				List.of(new CancelOrderRequest.Pick(boots, 1), new CancelOrderRequest.Pick(shirt, 1)), "CHANGE_MIND", null, null));
		assertThat(r.parts()).singleElement().satisfies(p -> assertThat(p.brandId()).isEqualTo("tread-lab"));
		assertThat(r.completed()).isFalse();
		assertThat(r.failed()).contains("ATELIER NOON").contains("잠시 후");
		assertThat(jdbc.queryForObject("SELECT status FROM order_item WHERE order_no = ? AND item_no = ?", String.class, orderNo, boots))
				.isEqualTo("CANCELLED");
		assertThat(cancelService.form(ME, orderNo, List.of()).picked()).containsExactly(shirt); // 셔츠는 다시 취소할 수 있음
	}

	@Test
	void 최소_주문_금액이_깨지면_남은_상품의_쿠폰_할인을_빼고_쿠폰은_돌려준다() {
		String orderNo = paidOrder(List.of(new CartAddLine("1000501", 1, 1), new CartAddLine("1000126", 1, 1)),
				new OrderPricing.Choice(Map.of(), 1, null), 0);
		jdbc.update("UPDATE coupon SET min_order_amount = 100000 WHERE coupon_code = 'CP2026120001'"); // 남은 셔츠 79,000 < 10만
		int boots = itemNo(orderNo, "1000501");
		int shirt = itemNo(orderNo, "1000126");
		long bootsDisc = jdbc.queryForObject("SELECT discount_amount FROM order_item WHERE order_no = ? AND item_no = ?", Long.class, orderNo,
				boots);
		long shirtDisc = jdbc.queryForObject("SELECT discount_amount FROM order_item WHERE order_no = ? AND item_no = ?", Long.class, orderNo,
				shirt);

		CancelView.Estimate e = cancelService.estimate(ME, req(orderNo, boots, 1, "CHANGE_MIND"));
		assertThat(e.couponDeduct()).isEqualTo(shirtDisc);
		assertThat(e.shippingRefund()).isEqualTo(3000);
		assertThat(e.notes()).anyMatch(n -> n.contains("최소 주문 금액"));
		CancelView.Done r = cancelService.request(ME, req(orderNo, boots, 1, "CHANGE_MIND"));
		assertThat(r.refundAmount()).isEqualTo(239000 - bootsDisc + 3000 - shirtDisc);
		assertThat(couponStatus(1)).isEqualTo("ACTIVE");
		var oc = jdbc.queryForMap("SELECT * FROM order_coupon WHERE order_no = ?", orderNo);
		assertThat(oc.get("cancel_payment_no")).isEqualTo(2);
		assertThat(oc.get("restored_at")).isNotNull();

		// 셔츠까지 취소하면 회수한 할인은 이미 빠졌으니 셔츠 판매가만 (쿠폰은 다시 건드리지 않음)
		CancelView.Done r2 = cancelService.request(ME, req(orderNo, shirt, 1, "CHANGE_MIND"));
		assertThat(r2.refundAmount()).isEqualTo(79000);
		assertThat(r.refundAmount() + r2.refundAmount()).isEqualTo(
				jdbc.queryForObject("SELECT pay_amount FROM orders WHERE order_no = ?", Long.class, orderNo));
	}

	@Test
	void 세_번의_부분취소에서_원단위_끝수와_쿠폰_배송비가_결제액과_일치한다() {
		jdbc.update("UPDATE brand_shipping_policy SET free_shipping_min_amount = 100000 WHERE brand_id = 'atelier-noon'");
		jdbc.update("UPDATE coupon SET min_order_amount = 100000 WHERE coupon_code = 'CP2026120001'");
		String orderNo = paidOrder(List.of(new CartAddLine("1000126", 1, 3)), new OrderPricing.Choice(Map.of(), 1, null), 1001);
		int shirt = itemNo(orderNo, "1000126");
		long paid = 3 * 79_000 - 10_000 - 1_001;
		assertThat(orderMapper.findOrder(orderNo).getPayAmount()).isEqualTo(paid);

		// 두 번째에만 최소 금액이 깨지고, 마지막에는 앞서 뺀 처음 배송비를 돌려준다.
		long[] refunds = { 75_334, 68_999, 81_666 };
		long[] points = { 333, 334, 334 };
		long total = 0;
		for (int i = 0; i < 3; i++) {
			CancelOrderRequest pick = req(orderNo, shirt, 1, "CHANGE_MIND");
			CancelView.Estimate estimate = cancelService.estimate(ME, pick);
			assertThat(estimate.couponDeduct()).isEqualTo(i == 1 ? 3_334 : 0);
			assertThat(estimate.shippingDeduct()).isEqualTo(i == 1 ? 3_000 : 0);
			assertThat(estimate.shippingRefund()).isEqualTo(i == 2 ? 3_000 : 0);
			CancelView.Done result = cancelService.request(ME, pick);
			assertThat(result.refundAmount()).isEqualTo(estimate.refundAmount()).isEqualTo(refunds[i]);
			assertThat(result.pointRefund()).isEqualTo(points[i]);
			total += result.refundAmount();
			assertThat(jdbc.queryForObject("SELECT cancelled_amount FROM payment WHERE order_no = ? AND tx_type = 'PAY'", Long.class, orderNo))
					.isEqualTo(total).isLessThanOrEqualTo(paid);
			assertThat(jdbc.queryForObject("SELECT SUM(cancel_amount) FROM payment_cancel_item WHERE order_no = ?", Long.class, orderNo))
					.isEqualTo(total);
		}
		assertThat(total).isEqualTo(paid);
		assertThat(balance()).isEqualTo(3000);
		assertThat(couponStatus(1)).isEqualTo("ACTIVE");
	}

	@Test
	void 부분취소_뒤_잔액을_넘거나_음수인_환불은_결제사_호출_전에_거절한다() {
		String orderNo = paidOrder(List.of(new CartAddLine("1000126", 1, 2)), null, 0);
		cancelService.request(ME, req(orderNo, itemNo(orderNo, "1000126"), 1, "CHANGE_MIND"));
		var order = orderMapper.findOrder(orderNo);
		assertThatThrownBy(() -> paymentService.refundOrder(order, 2, 79_001, "CHANGE_MIND", null, null, ME))
				.isInstanceOf(OrderException.class).hasMessageContaining("환불");
		assertThatThrownBy(() -> paymentService.refundReturn(order, 1, -1, null, null, ME))
				.isInstanceOf(OrderException.class).hasMessageContaining("환불");
		verify(toss, never()).cancel(anyString(), anyString(), eq(79_001L), anyString());
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM payment WHERE order_no = ? AND tx_type = 'CANCEL'", Integer.class, orderNo))
				.isEqualTo(1);
		assertThat(jdbc.queryForObject("SELECT cancelled_amount FROM payment WHERE order_no = ? AND tx_type = 'PAY'", Long.class, orderNo))
				.isEqualTo(79_000);
	}

	@Test
	void 수량을_나눠_취소하면_무료_배송이_깨질_때_배송비를_빼고_마지막에_돌려준다() {
		String orderNo = paidOrder(List.of(new CartAddLine("1000126", 1, 2)), null, 0); // 셔츠 2장 158,000, 무료 배송
		jdbc.update("UPDATE brand_shipping_policy SET free_shipping_min_amount = 100000 WHERE brand_id = 'atelier-noon'");
		int shirt = itemNo(orderNo, "1000126");

		CancelView.Done r1 = cancelService.request(ME, req(orderNo, shirt, 1, "CHANGE_MIND"));
		assertThat(r1.refundAmount()).isEqualTo(79000 - 3000); // 남은 79,000 < 10만: 처음 배송비 차감
		assertThat(jdbc.queryForObject("SELECT status FROM order_item WHERE order_no = ? AND item_no = ?", String.class, orderNo, shirt))
				.isEqualTo("ORDERED"); // 1장 남음
		assertThat(myOrderService.detail(ME, orderNo).groups().get(0).items().get(0).note()).contains("1개 취소");

		// 배송 지연 사유면 차감하지 않음 + 마지막 1장은 앞서 뺀 배송비까지 돌려줌
		CancelView.Done r2 = cancelService.request(ME, req(orderNo, shirt, 1, "DELAY"));
		assertThat(r2.refundAmount()).isEqualTo(79000 + 3000);
		assertThat(r1.refundAmount() + r2.refundAmount()).isEqualTo(158000);
		assertThat(jdbc.queryForObject("SELECT status FROM orders WHERE order_no = ?", String.class, orderNo)).isEqualTo("CANCELLED");
	}

	@Test
	void 상품_준비중이면_브랜드_확인을_기다리는_신청이고_철회할_수_있다() {
		// 기초 데이터: haeun21의 원피스 주문 (상품 준비중, 출고 준비)
		String member = "haeun21";
		String orderNo = "20261129000001";
		CancelOrderRequest req = new CancelOrderRequest(orderNo, List.of(new CancelOrderRequest.Pick(1, 1)), "ETC", null, null);
		assertThatThrownBy(() -> cancelService.request(member, req)).isInstanceOf(OrderException.class).hasMessageContaining("기타 사유");

		CancelOrderRequest ok = new CancelOrderRequest(orderNo, List.of(new CancelOrderRequest.Pick(1, 1)), "CHANGE_MIND",
				"마음이 바뀌었어요", null);
		assertThat(cancelService.estimate(member, ok).needsApproval()).isTrue();
		CancelView.Done r = cancelService.request(member, ok);
		assertThat(r.completed()).isFalse();
		verify(toss, never()).cancel(anyString(), anyString(), anyLong(), anyString());
		assertThat(jdbc.queryForObject("SELECT status FROM order_cancel_request WHERE order_no = ? AND cancel_request_no = ?", String.class,
				orderNo, r.cancelRequestNo())).isEqualTo("REQUESTED");
		assertThat(jdbc.queryForObject("SELECT status FROM order_item WHERE order_no = ? AND item_no = 1", String.class, orderNo))
				.isEqualTo("PREPARING");

		// 신청 중에는 다시 취소할 수 없고 주문 내역에 표시
		assertThatThrownBy(() -> cancelService.form(member, orderNo, 1)).hasMessageContaining("진행 중");
		MyOrderView.Item item = myOrderService.detail(member, orderNo).groups().get(0).items().get(0);
		assertThat(item.canCancel()).isFalse();
		assertThat(item.note()).contains("취소 신청 중");
		assertThat(claimService.list(member).cancels()).anySatisfy(c -> {
			assertThat(c.canWithdraw()).isTrue();
			assertThat(c.statusText()).contains("브랜드 확인");
		});

		cancelService.withdraw(member, orderNo, r.cancelRequestNo());
		assertThat(jdbc.queryForList("SELECT action_type FROM order_cancel_request_history WHERE order_no = ? AND cancel_request_no = ?"
				+ " ORDER BY history_no", String.class, orderNo, r.cancelRequestNo())).containsExactly("REQUEST", "WITHDRAW");
		assertThat(cancelService.form(member, orderNo, 1).lines().get(0).cancellable()).isEqualTo(1);
		assertThatThrownBy(() -> cancelService.withdraw(member, orderNo, r.cancelRequestNo())).hasMessageContaining("이미 철회");
	}

	@Test
	void 계좌_환불_결제면_환불_계좌를_받고_출고_준비_행을_지운다() {
		// 기초 데이터 haeun21 주문을 주문 접수 + 가상계좌 결제로 바꿔서 (출고 준비 출고가 있음)
		String orderNo = "20261129000001";
		jdbc.update("UPDATE order_item SET status = 'ORDERED' WHERE order_no = ?", orderNo);
		jdbc.update("UPDATE payment SET pay_method = 'VIRTUAL_ACCOUNT' WHERE order_no = ? AND payment_no = 1", orderNo);
		jdbc.update("DELETE FROM member_refund_account WHERE member_id = 'haeun21'");
		CancelOrderRequest noAccount = new CancelOrderRequest(orderNo, List.of(new CancelOrderRequest.Pick(1, 1)),
				"CHANGE_MIND", null, null);
		assertThat(cancelService.form("haeun21", orderNo, 1).needsAccount()).isTrue();
		assertThatThrownBy(() -> cancelService.request("haeun21", noAccount)).hasMessageContaining("환불 계좌");

		CancelView.Done r = cancelService.request("haeun21", new CancelOrderRequest(orderNo,
				List.of(new CancelOrderRequest.Pick(1, 1)), "CHANGE_MIND", null,
				new com.fashionmall.delivery.dto.ClaimRequest.Account("088", "110-123-456789", "정하은")));
		assertThat(r.completed()).isTrue();
		verify(toss, never()).cancel(anyString(), anyString(), anyLong(), anyString());
		var c = jdbc.queryForMap("SELECT * FROM payment WHERE order_no = ? AND tx_type = 'CANCEL'", orderNo);
		assertThat(c.get("refund_method")).isEqualTo("ACCOUNT_TRANSFER");
		assertThat(c.get("bank_code")).isEqualTo("088");
		assertThat((String) c.get("account_no_enc")).doesNotContain("110123456789");
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM delivery_shipment WHERE order_no = ?", Integer.class, orderNo)).isZero();
		assertThat(jdbc.queryForObject("SELECT status FROM orders WHERE order_no = ?", String.class, orderNo)).isEqualTo("CANCELLED");
	}

	@Test
	void 출고했거나_다른_사람_주문이거나_수량이_넘치면_막는다() {
		String orderNo = paidOrder(List.of(new CartAddLine("1000126", 1, 1)), null, 0);
		int shirt = itemNo(orderNo, "1000126");
		assertThatThrownBy(() -> cancelService.request(ME, req(orderNo, shirt, 2, "CHANGE_MIND"))).hasMessageContaining("1~1개");
		assertThatThrownBy(() -> cancelService.form("hyunwoo88", orderNo, shirt)).hasMessageContaining("주문을 찾을 수 없습니다");
		assertThatThrownBy(() -> cancelService.request(ME, new CancelOrderRequest(orderNo, List.of(), "CHANGE_MIND", null,
				null))).hasMessageContaining("취소할 상품");
		// 배송 완료 상품 (기초 데이터 doha90 코트)
		assertThatThrownBy(() -> cancelService.form("doha90", "20261117000001", 1)).hasMessageContaining("반품");
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM order_cancel_request WHERE order_no = ?", Integer.class, orderNo)).isZero();
	}
}
