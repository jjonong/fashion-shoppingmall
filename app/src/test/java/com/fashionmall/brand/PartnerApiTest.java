package com.fashionmall.brand;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import jakarta.servlet.http.Cookie;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 브랜드 관리자 센터 API: 비밀번호 → 인증번호 로그인, 세션 확인, 주문 목록·송장 입력 (기초 데이터 비밀번호 partner1234!) */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PartnerApiTest {

	@Autowired
	MockMvc mvc;
	@Autowired
	JdbcTemplate jdbc;

	private static final String GUEST_ORDER = "20261128000001"; // 모노웍스 레더 스니커즈, 상품 준비중 + 출고 준비 출고 1

	private static String json(String... kv) {
		StringBuilder sb = new StringBuilder("{");
		for (int i = 0; i < kv.length; i += 2) {
			sb.append(i == 0 ? "" : ",").append('"').append(kv[i]).append("\":\"").append(kv[i + 1]).append('"');
		}
		return sb.append('}').toString();
	}

	private MockHttpSession login(String id) throws Exception {
		MockHttpSession s = new MockHttpSession();
		String body = mvc.perform(post("/api/partner/login").session(s).contentType(MediaType.APPLICATION_JSON)
				.content(json("brandUserId", id, "password", "partner1234!"))).andExpect(status().isOk())
				.andExpect(jsonPath("$.codeRequired").value(true)).andReturn().getResponse().getContentAsString();
		String code = JsonMapper.builder().build().readTree(body).get("demoCode").asString();
		mvc.perform(post("/api/partner/login/verify").session(s).contentType(MediaType.APPLICATION_JSON).content(json("code", code)))
				.andExpect(status().isOk()).andExpect(jsonPath("$.user.brandUserId").value(id));
		return s;
	}

	@Test
	void 로그인하지_않으면_401_고객_로그인과_따로() throws Exception {
		mvc.perform(get("/api/partner/dashboard")).andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.message").value("브랜드 관리자로 로그인해 주십시오."));
		mvc.perform(get("/api/partner/me")).andExpect(status().isOk()).andExpect(jsonPath("$.user").doesNotExist())
				.andExpect(header().string("Cache-Control", "no-store"));
		mvc.perform(post("/api/partner/login").contentType(MediaType.APPLICATION_JSON).content(json("brandUserId", "ms_admin", "password", "nope")))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("아이디 또는 비밀번호가 일치하지 않습니다."));
	}

	@Test
	void 인증번호를_다섯_번_틀리면_처음부터() throws Exception {
		MockHttpSession s = new MockHttpSession();
		mvc.perform(post("/api/partner/login").session(s).contentType(MediaType.APPLICATION_JSON)
				.content(json("brandUserId", "hb_admin", "password", "partner1234!"))).andExpect(status().isOk());
		for (int i = 1; i <= 4; i++) {
			mvc.perform(post("/api/partner/login/verify").session(s).contentType(MediaType.APPLICATION_JSON).content(json("code", "x")))
					.andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("인증번호가 일치하지 않습니다. (" + i + "/5)"));
		}
		mvc.perform(post("/api/partner/login/verify").session(s).contentType(MediaType.APPLICATION_JSON).content(json("code", "x")))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("인증번호 입력 오류가 5회 누적되었습니다. 처음부터 다시 로그인해 주십시오."));
		mvc.perform(post("/api/partner/login/verify").session(s).contentType(MediaType.APPLICATION_JSON).content(json("code", "x")))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("아이디와 비밀번호부터 다시 입력해 주십시오."));
		mvc.perform(get("/api/partner/dashboard").session(s)).andExpect(status().isUnauthorized());
	}

	@Test
	void 대시보드_그래프는_맡은_브랜드의_결제한_날_기준() throws Exception {
		MockHttpSession s = login("ms_admin");
		// 비회원 주문을 오늘 결제한 것으로 옮김: 이 입점사 브랜드의 금액·수량만 들어가야 함
		jdbc.update("UPDATE orders SET paid_at = NOW() WHERE order_no = ?", GUEST_ORDER);
		var mine = jdbc.queryForMap("SELECT SUM(b.product_amount) amt, (SELECT SUM(i.quantity) FROM order_item i JOIN brand x ON x.brand_id = i.brand_id"
				+ " JOIN brand_user u ON u.seller_id = x.seller_id AND u.brand_user_id = 'ms_admin' WHERE i.order_no = ?) qty"
				+ " FROM order_brand b JOIN brand x ON x.brand_id = b.brand_id JOIN brand_user u ON u.seller_id = x.seller_id AND u.brand_user_id = 'ms_admin'"
				+ " WHERE b.order_no = ?", GUEST_ORDER, GUEST_ORDER);
		mvc.perform(get("/api/partner/dashboard").session(s)).andExpect(status().isOk())
				.andExpect(jsonPath("$.stats.days.length()").value(30))
				.andExpect(jsonPath("$.stats.days[29].paidOrders").value(1))
				.andExpect(jsonPath("$.stats.days[29].salesAmount").value(((Number) mine.get("amt")).intValue()))
				.andExpect(jsonPath("$.stats.days[29].quantity").value(((Number) mine.get("qty")).intValue()));
		// 다른 입점사에는 보이지 않음
		mvc.perform(get("/api/partner/dashboard").session(login("hb_admin"))).andExpect(jsonPath("$.stats.days[29].paidOrders").value(0));
	}

	@Test
	void 주문_목록과_송장_입력() throws Exception {
		MockHttpSession s = login("ms_admin");
		mvc.perform(get("/api/partner/me").session(s)).andExpect(jsonPath("$.user.brands.length()").value(2));
		mvc.perform(get("/api/partner/dashboard").session(s)).andExpect(status().isOk()).andExpect(jsonPath("$.counts.ready").isNumber());
		String body = mvc.perform(get("/api/partner/orders?status=READY&q=" + GUEST_ORDER).session(s)).andExpect(status().isOk())
				.andExpect(jsonPath("$.rows[0].orderNo").value(GUEST_ORDER)).andExpect(jsonPath("$.rows[0].member").value(false))
				.andExpect(jsonPath("$.carriers.length()").value(5)).andReturn().getResponse().getContentAsString();
		JsonNode ship = JsonMapper.builder().build().readTree(body).get("rows").get(0).get("shipments").get(0);
		int shipmentNo = ship.get("shipmentNo").asInt();
		assertThat(ship.get("status").asString()).isEqualTo("READY");

		mvc.perform(post("/api/partner/shipments/" + GUEST_ORDER + "/" + shipmentNo + "/invoice").session(s)
				.contentType(MediaType.APPLICATION_JSON).content(json("carrierCode", "LOTTE", "invoiceNo", "abc")))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("송장 번호는 숫자 8~20자리로 입력해 주십시오."));
		mvc.perform(post("/api/partner/shipments/" + GUEST_ORDER + "/" + shipmentNo + "/invoice").session(s)
				.contentType(MediaType.APPLICATION_JSON).content(json("carrierCode", "LOTTE", "invoiceNo", "409900001111")))
				.andExpect(status().isNoContent());
		assertThat(jdbc.queryForObject("SELECT status FROM delivery_shipment WHERE order_no = ? AND shipment_no = ?", String.class, GUEST_ORDER,
				shipmentNo)).isEqualTo("INVOICED");

		// 다른 입점사 관리자는 이 출고가 없는 것과 같음
		MockHttpSession other = login("an_admin");
		mvc.perform(post("/api/partner/shipments/" + GUEST_ORDER + "/" + shipmentNo + "/demo-pickup").session(other))
				.andExpect(status().isNotFound());
		mvc.perform(post("/api/partner/orders/" + GUEST_ORDER + "/receiver").session(other)).andExpect(status().isNotFound());

		mvc.perform(post("/api/partner/logout").session(s)).andExpect(status().isNoContent());
		mvc.perform(get("/api/partner/orders").session(s)).andExpect(status().isUnauthorized());
	}

	@Test
	void 반품_교환_목록과_권한() throws Exception {
		mvc.perform(get("/api/partner/claims")).andExpect(status().isUnauthorized());
		MockHttpSession s = login("hb_admin");
		mvc.perform(get("/api/partner/claims").session(s).param("type", "RETURN").param("status", "CLOSED")).andExpect(status().isOk())
				.andExpect(header().string("Cache-Control", "no-store"))
				.andExpect(jsonPath("$.claims[0].orderNo").value("20261125000001")).andExpect(jsonPath("$.claims[0].refundAmount").value(214000))
				.andExpect(jsonPath("$.claims[0].steps.length()").value(4));
		String base = "/api/partner/claims/20261125000001/1";
		mvc.perform(post(base + "/approve").session(s)).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("이미 처리된 신청입니다."));
		mvc.perform(post(base + "/inspect").session(s).contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isBadRequest());
		mvc.perform(post(base + "/pickup").session(s)).andExpect(status().isOk()).andExpect(jsonPath("$.zipcode").value("13529"));
		mvc.perform(post(base + "/approve").session(login("an_admin"))).andExpect(status().isNotFound());
	}

	@Test
	void 리뷰_답글과_정산() throws Exception {
		mvc.perform(get("/api/partner/reviews")).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/partner/settlements")).andExpect(status().isUnauthorized());
		MockHttpSession s = login("an_admin");
		String body = mvc.perform(get("/api/partner/reviews").session(s).param("reply", "N").param("rating", "x")).andExpect(status().isOk())
				.andExpect(jsonPath("$.reviews[0].memberId").doesNotExist()).andReturn().getResponse().getContentAsString();
		JsonNode r = JsonMapper.builder().build().readTree(body).get("reviews").get(0);
		String url = "/api/partner/reviews/" + r.get("orderNo").asString() + "/" + r.get("itemNo").asInt() + "/reply";
		mvc.perform(post(url).session(s).contentType(MediaType.APPLICATION_JSON).content(json("content", "감사합니다."))).andExpect(status().isOk());
		mvc.perform(post(url).session(login("hb_admin")).contentType(MediaType.APPLICATION_JSON).content(json("content", "x")))
				.andExpect(status().isNotFound());
		mvc.perform(post(url + "/delete").session(s)).andExpect(status().isOk());

		mvc.perform(get("/api/partner/settlements").session(s).param("ym", "202610")).andExpect(status().isOk())
				.andExpect(jsonPath("$.sheet.settleAmount").value(504600)).andExpect(jsonPath("$.sheet.lines.length()").value(4));
		mvc.perform(post("/api/partner/settlements/202610/confirm").session(s)).andExpect(status().isBadRequest());
		mvc.perform(get("/api/partner/settlements").session(login("ss_admin"))).andExpect(status().isForbidden());
	}

	@Test
	void 로그인한_뒤_정지하거나_비밀번호가_바뀌면_바로_끝난다() throws Exception {
		MockHttpSession s = login("ms_admin");
		mvc.perform(get("/api/partner/dashboard").session(s)).andExpect(status().isOk());
		jdbc.update("UPDATE brand_user SET status = 'SUSPENDED' WHERE brand_user_id = 'ms_admin'");
		mvc.perform(get("/api/partner/dashboard").session(s)).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/partner/me").session(s)).andExpect(jsonPath("$.user").doesNotExist());
		jdbc.update("UPDATE brand_user SET status = 'ACTIVE' WHERE brand_user_id = 'ms_admin'");
		mvc.perform(get("/api/partner/dashboard").session(s)).andExpect(status().isUnauthorized()); // 되살아나지 않음

		MockHttpSession s2 = login("ms_admin");
		jdbc.update("UPDATE brand_user SET password_hash = 'changed' WHERE brand_user_id = 'ms_admin'");
		mvc.perform(get("/api/partner/dashboard").session(s2)).andExpect(status().isUnauthorized());
	}

	@Test
	void 담당_브랜드에서_빼면_다시_로그인하지_않아도_볼_수_없다() throws Exception {
		MockHttpSession s = login("tl_admin");
		mvc.perform(get("/api/partner/me").session(s)).andExpect(jsonPath("$.user.brands.length()").value(1)).andExpect(jsonPath("$.demo").value(true));
		jdbc.update("DELETE FROM brand_user_brand WHERE brand_user_id = 'tl_admin'");
		mvc.perform(get("/api/partner/me").session(s)).andExpect(jsonPath("$.user.brands.length()").value(0));
		for (String p : java.util.List.of("orders", "dashboard", "products", "claims", "reviews", "cancels")) {
			mvc.perform(get("/api/partner/" + p).session(s)).andExpect(status().isForbidden())
					.andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.startsWith("담당 브랜드가 없습니다")));
		}
	}

	@Test
	void 대표_관리자는_담당자의_기기를_끊을_수_있다() throws Exception {
		jdbc.update("DELETE FROM brand_user_session");
		jdbc.update("INSERT INTO brand_user_session (brand_user_id, session_no, refresh_token_hash, device_name, ip_address, last_used_at, expires_at,"
				+ " created_by, updated_by) SELECT brand_user_id, 1, SHA2(brand_user_id, 256), 'Chrome on Windows', '10.0.0.7', NOW(), NOW() + INTERVAL 10 DAY,"
				+ " 'B:x', 'B:x' FROM brand_user WHERE brand_user_id IN ('tl_admin', 'hb_admin')");
		MockHttpSession s = login("ms_admin");
		mvc.perform(get("/api/partner/devices").session(s)).andExpect(jsonPath("$.mine.length()").value(0))
				.andExpect(jsonPath("$.staff[?(@.brandUserId == 'tl_admin')].devices[0].ipAddress").value("10.0.0.***"))
				.andExpect(jsonPath("$.staff[?(@.brandUserId == 'hb_admin')]").isEmpty());
		mvc.perform(post("/api/partner/staff/hb_admin/devices/1/revoke").session(s)).andExpect(status().isNotFound()); // 다른 입점사
		mvc.perform(post("/api/partner/staff/tl_admin/devices/1/revoke").session(s)).andExpect(status().isNoContent());
		assertThat(jdbc.queryForObject("SELECT updated_by FROM brand_user_session WHERE brand_user_id = 'tl_admin' AND revoked_at IS NOT NULL",
				String.class)).isEqualTo("B:ms_admin");
		mvc.perform(get("/api/partner/devices").session(login("tl_admin"))).andExpect(jsonPath("$.staff.length()").value(0));
	}

	@Test
	void 자동_로그인과_아이디_저장() throws Exception {
		MockHttpSession s = new MockHttpSession();
		String body = mvc.perform(post("/api/partner/login").session(s).contentType(MediaType.APPLICATION_JSON)
				.content("{\"brandUserId\":\"ms_admin\",\"password\":\"partner1234!\",\"saveId\":true,\"autoLogin\":true}"))
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		var r = mvc.perform(post("/api/partner/login/verify").session(s).contentType(MediaType.APPLICATION_JSON)
				.content(json("code", JsonMapper.builder().build().readTree(body).get("demoCode").asString()))).andExpect(status().isOk()).andReturn().getResponse();
		Cookie auto = r.getCookie("PARTNER_AUTO");
		assertThat(auto.getPath()).isEqualTo("/api/partner");
		mvc.perform(get("/api/partner/me").cookie(r.getCookie("PARTNER_ID"))).andExpect(jsonPath("$.savedId").value("ms_admin"))
				.andExpect(jsonPath("$.user").doesNotExist());
		auto = mvc.perform(get("/api/partner/dashboard").cookie(auto)).andExpect(status().isOk()).andExpect(jsonPath("$.charts.hours").isArray())
				.andExpect(jsonPath("$.charts.tops").isArray()).andExpect(jsonPath("$.charts.stocks").isArray()).andReturn().getResponse()
				.getCookie("PARTNER_AUTO");
		assertThat(jdbc.queryForObject("SELECT access_detail FROM brand_user_access_log WHERE brand_user_id = 'ms_admin' ORDER BY log_no DESC LIMIT 1",
				String.class)).isEqualTo("자동 로그인");
		assertThat(mvc.perform(post("/api/partner/logout").cookie(auto)).andReturn().getResponse().getCookie("PARTNER_AUTO").getMaxAge()).isZero();
		jdbc.update("UPDATE brand_user SET status = 'SUSPENDED' WHERE brand_user_id = 'ms_admin'");
		mvc.perform(get("/api/partner/dashboard").cookie(auto)).andExpect(status().isUnauthorized());
	}

	/** 브랜드 매출 목표: 대표 관리자만 정하고, 여러 브랜드면 목표를 정한 브랜드끼리만 더함 */
	@Test
	void 브랜드_매출_목표() throws Exception {
		var now = java.time.YearMonth.now(java.time.ZoneId.of("Asia/Seoul"));
		jdbc.update("DELETE FROM brand_sales_goal");
		jdbc.update("UPDATE orders SET paid_at = ? WHERE order_no IN (SELECT order_no FROM order_brand WHERE brand_id IN ('atelier-noon', 'sora-studio')) AND paid_at IS NOT NULL",
				now.atDay(1).atStartOfDay()); // 이번 달 판매로
		MockHttpSession master = login("an_admin");
		String url = "/api/partner/sales-goals";
		mvc.perform(get("/api/partner/dashboard").session(master)).andExpect(jsonPath("$.goal.goalAmount").doesNotExist())
				.andExpect(jsonPath("$.goal.noGoalBrands.length()").value(2)).andExpect(jsonPath("$.goal.editable").value(true));
		goals(master, now.toString(), "{\"brandId\":\"atelier-noon\",\"amount\":5000000}").andExpect(status().isOk());
		long noon = sales("atelier-noon");
		assertThat(noon).isPositive();
		assertThat(sales("sora-studio")).isPositive();
		mvc.perform(get("/api/partner/dashboard").session(master)).andExpect(jsonPath("$.goal.goalAmount").value(5000000))
				.andExpect(jsonPath("$.goal.salesAmount").value(noon)).andExpect(jsonPath("$.goal.brandCount").value(1))
				.andExpect(jsonPath("$.goal.noGoalBrands[0]").value("SORA STUDIO"));
		goals(master, now.toString(), "{\"brandId\":\"atelier-noon\",\"amount\":6000000},{\"brandId\":\"sora-studio\",\"amount\":3000000}")
				.andExpect(jsonPath("$.goalAmount").value(9000000)).andExpect(jsonPath("$.salesAmount").value(noon + sales("sora-studio")));
		mvc.perform(get("/api/partner/dashboard?brand=sora-studio").session(master)).andExpect(jsonPath("$.goal.goalAmount").value(3000000));
		mvc.perform(get(url).session(master)).andExpect(jsonPath("$.targets.length()").value(2)).andExpect(jsonPath("$.goals.length()").value(2));

		// 다른 입점사 브랜드가 하나라도 있으면 찾을 수 없음
		goals(master, now.toString(), "{\"brandId\":\"mono-shoes\",\"amount\":3000000}").andExpect(status().isNotFound());
		goals(master, now.minusMonths(1).toString(), "{\"brandId\":\"atelier-noon\",\"amount\":3000000}").andExpect(status().isBadRequest());
		goals(master, now.toString(), "{\"brandId\":\"atelier-noon\",\"amount\":0}").andExpect(status().isBadRequest());
		goals(master, now.toString(), "").andExpect(status().isBadRequest());
		goals(master, now.toString(), "{\"brandId\":\"sora-studio\",\"amount\":null}").andExpect(jsonPath("$.goalAmount").value(6000000));

		MockHttpSession staff = login("ss_admin"); // 담당자는 맡은 브랜드만 보고 정하지 못함
		mvc.perform(get("/api/partner/dashboard").session(staff)).andExpect(jsonPath("$.goal.editable").value(false));
		mvc.perform(get(url).session(staff)).andExpect(status().isForbidden());
		goals(staff, now.toString(), "{\"brandId\":\"sora-studio\",\"amount\":3000000}").andExpect(status().isForbidden());
	}

	private long sales(String brandId) {
		return jdbc.queryForObject("SELECT COALESCE(SUM(b.product_amount), 0) FROM order_brand b JOIN orders o ON o.order_no = b.order_no WHERE b.brand_id = ? AND o.paid_at IS NOT NULL",
				Long.class, brandId);
	}

	private org.springframework.test.web.servlet.ResultActions goals(MockHttpSession s, String month, String goals) throws Exception {
		return mvc.perform(post("/api/partner/sales-goals").session(s).contentType(MediaType.APPLICATION_JSON)
				.content("{\"month\":\"" + month + "\",\"goals\":[" + goals + "]}"));
	}

	@Test
	void 스스로_다시_부르는_요청은_사용_시간을_늘리지_않음() throws Exception {
		MockHttpSession s = login("ms_admin");
		s.setMaxInactiveInterval(1800);
		long before = System.currentTimeMillis() - 20 * 60_000L;
		s.setAttribute("loginPartnerSeen", before);
		mvc.perform(get("/api/partner/dashboard").session(s).header("X-Auto-Refresh", "1")).andExpect(status().isOk());
		assertThat(s.getAttribute("loginPartnerSeen")).isEqualTo(before);
		mvc.perform(get("/api/partner/dashboard").session(s)).andExpect(status().isOk());
		assertThat((Long) s.getAttribute("loginPartnerSeen")).isGreaterThan(before);
		s.setAttribute("loginPartnerSeen", System.currentTimeMillis() - 31 * 60_000L);
		mvc.perform(get("/api/partner/dashboard").session(s).header("X-Auto-Refresh", "1")).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/partner/dashboard").session(s)).andExpect(status().isUnauthorized());
	}
}
