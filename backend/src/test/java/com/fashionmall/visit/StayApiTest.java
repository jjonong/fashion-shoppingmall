package com.fashionmall.visit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** 머문 시간: 기록(화면 유형·상품마다 하루 합계)과 오래 본 상품·관심 대비 판매가 적은 상품 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class StayApiTest {

	private static final String COAT = "1000123";

	@Autowired
	MockMvc mvc;
	@Autowired
	JdbcTemplate jdbc;
	@Autowired
	StayService service;
	@Autowired
	StayMapper mapper;

	@BeforeEach
	void 비우기() {
		jdbc.update("DELETE FROM visit_page_daily");
		jdbc.update("DELETE FROM visit_product_daily");
	}

	private void send(String type, String code, int seconds, boolean first) throws Exception {
		mvc.perform(post("/api/visits/stay").contentType(MediaType.APPLICATION_JSON).content("{\"pageType\":\"" + type + "\",\"productCode\":"
				+ (code == null ? "null" : "\"" + code + "\"") + ",\"seconds\":" + seconds + ",\"first\":" + first + "}")).andExpect(status().isNoContent());
	}

	private String row(String table) {
		return String.join(",", jdbc.queryForList("SELECT CONCAT(view_count, ':', stay_seconds, ':', created_by) FROM " + table, String.class));
	}

	@Test
	void 하루_합계에_더하고_이어_본_시간은_조회를_늘리지_않음() throws Exception {
		send("PRODUCT", COAT, 40, true);
		send("PRODUCT", COAT, 25, false); // 탭을 옮겼다 돌아와 이어 봄
		send("PRODUCT", COAT, 99999, true); // 최대 30분
		assertThat(row("visit_page_daily")).isEqualTo("2:1865:SYSTEM");
		assertThat(row("visit_product_daily")).isEqualTo("2:1865:SYSTEM");
	}

	@Test
	void 모르는_화면과_없는_상품과_로봇은_세지_않음() throws Exception {
		send("NOPE", null, 10, true);
		send("MAIN", null, 0, true);
		send("MAIN", null, -5, true);
		mvc.perform(post("/api/visits/stay").header("User-Agent", "Googlebot/2.1").contentType(MediaType.APPLICATION_JSON)
				.content("{\"pageType\":\"MAIN\",\"seconds\":10,\"first\":true}")).andExpect(status().isNoContent());
		assertThat(row("visit_page_daily")).isEmpty();
		send("PRODUCT", "9999999", 10, true);
		send("PRODUCT", "x' OR 1=1", 10, true);
		send("MAIN", COAT, 10, true); // 상품 상세가 아니면 상품에 더하지 않음
		assertThat(row("visit_product_daily")).isEmpty();
		jdbc.update("UPDATE product SET status = 'PAUSED' WHERE product_code = ?", COAT);
		send("PRODUCT", COAT, 10, true);
		assertThat(row("visit_product_daily")).isEmpty();
	}

	@Test
	void 화면_유형마다_모두_저장할_수_있고_이름이_있음() {
		StayService.PAGE_TYPES.forEach((t) -> service.add(t, null, 10, true));
		java.time.LocalDate today = java.time.LocalDate.now();
		assertThat(mapper.pages(today, today)).hasSize(StayService.PAGE_TYPES.size()).noneMatch(p -> p.name().equals(p.pageType()));
	}

	@Test
	void 오래_봤는데_주문이_적은_상품을_찾음() {
		// 같은 브랜드의 판매 중 상품 셋: 잘 팔림(짧게 봄) / 오래 보고 안 팔림 / 오래 봤지만 조회가 적음
		var codes = jdbc.queryForList("SELECT product_code FROM product WHERE status = 'ACTIVE' AND inspect_status = 'APPROVED' AND product_code NOT IN"
				+ " (SELECT product_code FROM order_item) ORDER BY product_code LIMIT 3", String.class);
		String sold = codes.get(0), wanted = codes.get(1), few = codes.get(2);
		jdbc.update("UPDATE orders SET paid_at = NULL WHERE status <> 'PAID'");
		jdbc.update("UPDATE orders SET paid_at = NOW() WHERE order_no = '20261128000001'");
		jdbc.update("UPDATE order_item SET product_code = ?, option_no = 1, brand_id = brand_id WHERE order_no = '20261128000001' AND item_no = 1", sold);
		stay(sold, 20, 400);
		stay(wanted, 20, 2400);
		stay(few, 9, 900);

		StayView.Products miss = service.products(null, "MISS", 30, null);
		assertThat(miss.items()).extracting(i -> i.row().productCode()).containsExactly(wanted);
		assertThat(miss.items().get(0).avgSeconds()).isEqualTo(120);
		assertThat(miss.items().get(0).checks()).contains("리뷰 없음");
		assertThat(service.products(null, "STAY", 30, null).items()).extracting(i -> i.row().productCode()).containsExactly(wanted, sold);
		// 다른 브랜드에는 보이지 않음
		String brand = jdbc.queryForObject("SELECT brand_id FROM product WHERE product_code = ?", String.class, wanted);
		String other = jdbc.queryForObject("SELECT MIN(brand_id) FROM brand WHERE brand_id NOT IN (SELECT brand_id FROM product WHERE product_code IN (?, ?, ?))", String.class,
				sold, wanted, few);
		assertThat(service.products(Set.of(brand), "STAY", 30, null).items()).extracting(i -> i.row().productCode()).contains(wanted);
		assertThat(service.products(Set.of(other), "STAY", 30, null).items()).isEmpty();
		jdbc.update("UPDATE product SET status = 'PAUSED' WHERE product_code = ?", wanted);
		assertThat(service.products(null, "MISS", 30, null).items()).isEmpty();
	}

	private void stay(String code, int views, int seconds) {
		jdbc.update("INSERT INTO visit_product_daily (visit_date, product_code, view_count, stay_seconds, created_by, updated_by)"
				+ " VALUES (CURRENT_DATE, ?, ?, ?, 'SYSTEM', 'SYSTEM')", code, views, seconds);
	}

	@Test
	void 로그인하지_않으면_통계를_볼_수_없음() throws Exception {
		mvc.perform(get("/api/admin/stats/stay")).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/partner/stay")).andExpect(status().isUnauthorized());
	}

}
