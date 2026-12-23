package com.fashionmall.brand;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.brand.dto.SettlementView;
import com.fashionmall.brand.service.PartnerException;
import com.fashionmall.brand.service.PartnerLoginService;
import com.fashionmall.brand.service.SettlementService;
import com.fashionmall.brand.web.PartnerUser;

/** 정산: 집계(기초 데이터 정산을 지우고 다시 집계한 값과 대조)·확정·지급·권한 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SettlementServiceTest {

	static final YearMonth OCT = YearMonth.of(2026, 10);
	static final YearMonth NOV = YearMonth.of(2026, 11);
	static final String AMOUNTS = "product_amount, brand_burden_amount, commission_amount, commission_vat_amount, shipping_fee, adjust_amount, settle_amount";
	static final String COUPON_ORDER = "20261120000001";

	@Autowired
	SettlementService service;
	@Autowired
	PartnerLoginService loginService;
	@Autowired
	JdbcTemplate jdbc;
	@Autowired
	Clock clock;

	private PartnerUser login(String id) {
		loginService.checkPassword(id, "partner1234!", "198.51.100.40", "JUnit");
		return loginService.complete(id, "198.51.100.40", "JUnit").user();
	}

	private List<Map<String, Object>> sheets() {
		return jdbc.queryForList("SELECT seller_id, settle_ym, pay_due_date, " + AMOUNTS + " FROM settlement ORDER BY settle_ym, seller_id");
	}

	private List<Map<String, Object>> lines() {
		return jdbc.queryForList("SELECT seller_id, settle_ym, settle_item_type, brand_id, order_no, item_no, claim_no, quantity, commission_rate, "
				+ AMOUNTS + " FROM settlement_item ORDER BY settle_ym, seller_id, settle_item_type, order_no, item_no, brand_id");
	}

	private void clear() {
		jdbc.update("DELETE FROM settlement_item");
		jdbc.update("DELETE FROM settlement");
	}

	private void calculateAll() {
		for (YearMonth m : List.of(OCT, NOV)) {
			for (String s : List.of("noon-company", "mono-works", "haru-trading", "fashionmall")) {
				service.calculate(s, m);
			}
		}
	}

	private Map<String, Object> line(String type, String orderNo, Integer itemNo) {
		return jdbc.queryForMap("SELECT * FROM settlement_item WHERE settle_item_type = ? AND order_no = ? AND item_no <=> ?", type, orderNo, itemNo);
	}

	@Test
	void 기초_데이터_정산을_지우고_다시_집계하면_같은_정산서와_정산_상세가_나온다() {
		List<Map<String, Object>> sheets = sheets();
		List<Map<String, Object>> lines = lines();
		assertThat(sheets).hasSize(5);
		clear();
		calculateAll();
		assertThat(sheets()).isEqualTo(sheets);
		assertThat(lines()).isEqualTo(lines);
		// 예금주 확인 전인 하루트레이딩은 보류, 자체 브랜드의 플랫폼 운영사는 정산서 없음
		assertThat(jdbc.queryForMap("SELECT status, hold_reason FROM settlement WHERE seller_id = 'haru-trading'"))
				.containsEntry("status", "HELD").containsEntry("hold_reason", "정산 계좌 예금주 확인 전");
		// 이미 있으면 다시 만들지 않고, 끝나지 않은 달은 정산하지 않음
		assertThat(service.calculate("noon-company", NOV)).isFalse();
		assertThatThrownBy(() -> service.calculate("noon-company", YearMonth.now(clock))).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void 앞달에_빠진_판매는_다음_집계에_한_번만_들어간다() {
		clear();
		service.calculate("noon-company", NOV);
		assertThat(jdbc.queryForObject("SELECT product_amount FROM settlement WHERE seller_id = 'noon-company'", Long.class))
				.isEqualTo(696_000 + 4_047_000);
		assertThat(service.calculate("noon-company", OCT)).isFalse(); // 10월에 정산할 것이 더 없음
	}

	@Test
	void 브랜드가_부담한_쿠폰만_빼고_일부_취소한_수량과_회수한_쿠폰은_남은_몫만_센다() {
		clear();
		// 코트 3벌 중 1벌 취소, 브랜드 부담 10,001원 쿠폰
		jdbc.update("UPDATE order_item SET quantity = 3 WHERE order_no = ? AND item_no = 1", COUPON_ORDER);
		jdbc.update("UPDATE order_item_coupon SET brand_burden_amount = 10001, discount_amount = 10001 WHERE order_no = ? AND item_no = 1", COUPON_ORDER);
		jdbc.update("INSERT INTO payment_cancel_item (order_no, payment_no, item_no, quantity, cancel_amount, created_by, updated_by) VALUES (?, 2, 1, 1, 0, 'SYSTEM', 'SYSTEM')",
				COUPON_ORDER);
		service.calculate("noon-company", NOV);
		assertThat(line("SALE", COUPON_ORDER, 1)).containsEntry("quantity", 2).containsEntry("product_amount", 796_000L)
				.containsEntry("brand_burden_amount", 6_668L) // 10,001 − 3,333
				.containsEntry("commission_amount", 183_080L).containsEntry("commission_vat_amount", 18_308L)
				.containsEntry("settle_amount", 796_000L - 6_668 - 183_080 - 18_308);

		clear();
		jdbc.update("UPDATE order_coupon SET cancel_payment_no = 2 WHERE order_no = ?", COUPON_ORDER);
		service.calculate("noon-company", NOV);
		assertThat(line("SALE", COUPON_ORDER, 1)).containsEntry("brand_burden_amount", 0L);
	}

	@Test
	void 배송비는_상품이_모두_끝난_주문만_돌려준_금액을_빼고_반품_배송비는_따로_센다() {
		clear();
		String order = "20261023000001"; // 하루트레이딩, 11-02 구매 확정
		jdbc.update("UPDATE order_brand SET shipping_fee = 4000 WHERE order_no = ?", order);
		// 반품 환불에서 뺀 8,000원 = 반품 배송비 5,000 + 무료 배송이 깨진 처음 배송비 3,000
		jdbc.update("UPDATE payment_cancel_item SET shipping_deduct_amount = 8000 WHERE order_no = '20261125000001'");
		service.calculate("haru-trading", NOV);
		assertThat(line("SHIPPING", order, null)).containsEntry("shipping_fee", 4000L).containsEntry("settle_amount", 4000L);
		assertThat(line("SHIPPING", "20261125000001", null)).containsEntry("shipping_fee", 3000L);
		assertThat(line("CLAIM_FEE", "20261125000001", null)).containsEntry("shipping_fee", 5000L);

		clear();
		jdbc.update("UPDATE payment_cancel_item SET shipping_deduct_amount = 5000 WHERE order_no = '20261125000001'");
		jdbc.update("UPDATE order_item SET status = 'DELIVERED', confirmed_at = NULL WHERE order_no = ?", order);
		service.calculate("haru-trading", NOV);
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM settlement_item WHERE order_no = ?", Integer.class, order)).isZero();
	}

	@Test
	void 대표_관리자가_확정하면_지급하고_계좌를_남긴다() {
		PartnerUser mono = login("ms_admin");
		assertThatThrownBy(() -> service.pay("mono-works", "202611", 118_807L, "A:admin01")).hasMessageContaining("확정한 정산만");
		assertThat(service.confirm(mono, "202611").message()).contains("2026-12-10");
		assertThatThrownBy(() -> service.confirm(mono, "202611")).hasMessageContaining("이미 확정");
		assertThat(jdbc.queryForList("SELECT access_detail FROM brand_user_access_log WHERE brand_user_id = 'ms_admin' AND access_type = 'UPDATE'", String.class))
				.contains("정산 확정 202611");
		assertThatThrownBy(() -> service.pay("mono-works", "202611", 118_806L, "A:admin01")).hasMessageContaining("화면과 다릅니다");
		assertThat(service.pay("mono-works", "202611", 118_807L, "A:admin01")).isEqualTo(118_807);
		assertThat(jdbc.queryForMap("SELECT status, bank_code, settle_account_holder FROM settlement WHERE seller_id = 'mono-works' AND settle_ym = '202611'"))
				.containsEntry("status", "PAID").containsEntry("bank_code", "004").containsEntry("settle_account_holder", "모노웍스 주식회사");
		assertThatThrownBy(() -> service.confirm(mono, "202609")).isInstanceOf(PartnerException.NotFound.class);
		assertThatThrownBy(() -> service.confirm(login("hb_admin"), "202611")).hasMessageContaining("보류된 정산");
	}

	@Test
	void 화면은_정산서와_이번_달_예상을_보여_주고_담당자는_볼_수_없다() {
		PartnerUser noon = login("an_admin");
		SettlementView.Page p = service.page(noon, null);
		assertThat(p.sheet().ym()).isEqualTo("202611");
		assertThat(p.sheet().lines()).hasSize(13);
		assertThat(p.commissions()).hasSize(2);
		assertThat(p.account().bankName()).isEqualTo("신한은행");
		String open = YearMonth.now(clock).format(DateTimeFormatter.ofPattern("yyyyMM"));
		assertThat(p.months().get(0).ym()).isEqualTo(open);

		SettlementView.Sheet now = service.page(noon, open).sheet(); // 12월에 확정된 코트 2벌
		assertThat(now.status()).isEqualTo("OPEN");
		assertThat(now.productAmount()).isEqualTo(796_000);
		assertThat(now.settleAmount()).isEqualTo(2 * 297_306);
		assertThat(sheets()).hasSize(5); // 예상은 저장하지 않음

		assertThatThrownBy(() -> service.page(login("ss_admin"), null)).isInstanceOf(PartnerException.Forbidden.class);
		assertThat(service.page(login("mp_admin"), null).settled()).isFalse();
	}

	@Test
	void 지급_예정일이_주말이면_다음_월요일() {
		clear();
		jdbc.update("UPDATE order_item SET confirmed_at = '2026-09-20 10:00:00' WHERE order_no = '20261006000001'");
		service.calculate("noon-company", YearMonth.of(2026, 9)); // 2026-10-10은 토요일
		assertThat(jdbc.queryForObject("SELECT pay_due_date FROM settlement WHERE settle_ym = '202609'", LocalDate.class))
				.isEqualTo(LocalDate.of(2026, 10, 12));
	}

	@Test
	void 정산_금액이_0원보다_적으면_다음_정산에_조정으로_넘긴다() {
		jdbc.update("DELETE FROM settlement_item WHERE seller_id = 'mono-works' AND settle_ym = '202611'");
		jdbc.update("DELETE FROM settlement WHERE seller_id = 'mono-works' AND settle_ym = '202611'");
		jdbc.update("UPDATE settlement SET adjust_amount = -318944, settle_amount = -1000 WHERE seller_id = 'mono-works' AND settle_ym = '202610'");
		service.calculate("mono-works", NOV);
		assertThat(jdbc.queryForMap("SELECT adjust_amount, settle_amount FROM settlement WHERE seller_id = 'mono-works' AND settle_ym = '202611'"))
				.containsEntry("adjust_amount", -1000L).containsEntry("settle_amount", 117_807L);
		assertThat(jdbc.queryForObject("SELECT reason FROM settlement_item WHERE seller_id = 'mono-works' AND settle_item_type = 'ADJUST'", String.class))
				.isEqualTo("2026년 10월 정산 부족분 이월");
		// 다음 달에는 다시 넘기지 않음
		String open = YearMonth.now(clock).format(DateTimeFormatter.ofPattern("yyyyMM"));
		assertThat(service.page(login("ms_admin"), open).sheet().adjustAmount()).isZero();
	}
}
