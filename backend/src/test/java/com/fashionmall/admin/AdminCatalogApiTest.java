package com.fashionmall.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.admin.service.AdminLoginService;
import com.fashionmall.admin.web.AdminSession;
import com.fashionmall.common.crypto.PersonalDataCrypto;

/** 운영자 페이지: 상품 목록·재고·카테고리, 배송 관리, 통계, 탈퇴 회원·등급, 포인트 내역, 대시보드 현황 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminCatalogApiTest {

	@Autowired
	MockMvc mvc;
	@Autowired
	JdbcTemplate jdbc;
	@Autowired
	AdminSession adminSession;

	@Autowired
	AdminLoginService adminLoginService;
	@Autowired
	PersonalDataCrypto crypto;

	private MockHttpSession login(String id) {
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.setSession(new MockHttpSession());
		jdbc.update("UPDATE admin_user SET otp_secret_enc = ? WHERE admin_id = ?", crypto.encrypt("GEZDGNBVGY3TQOJQ"), id);
		adminSession.start(request, adminLoginService.current(id));
		return (MockHttpSession) request.getSession();
	}

	private ResultActions read(MockHttpSession s, String path) throws Exception {
		return mvc.perform(get("/api/admin" + path).session(s));
	}

	private ResultActions send(MockHttpSession s, String path, String json) throws Exception {
		return mvc.perform(post("/api/admin" + path).session(s).contentType(MediaType.APPLICATION_JSON).content(json));
	}

	private int count(String sql, Object... args) {
		return jdbc.queryForObject(sql, Integer.class, args);
	}

	@Test
	void 상품_목록은_판매_상태와_재고로_나뉨() throws Exception {
		MockHttpSession md = login("md_admin");
		int all = count("SELECT COUNT(*) FROM product");
		read(md, "/goods").andExpect(status().isOk()).andExpect(jsonPath("$.counts.ALL").value(all)).andExpect(jsonPath("$.total").value(all))
				.andExpect(jsonPath("$.rows.length()").value(20)).andExpect(jsonPath("$.categories.length()").value(count("SELECT COUNT(*) FROM product_category WHERE is_active = 'Y'")));
		int soldOut = count("SELECT COUNT(*) FROM product WHERE product_code <> '1000123' AND status = 'ACTIVE' AND inspect_status = 'APPROVED'"
				+ " AND (SELECT SUM(s.stock_qty) FROM product_option_stock s JOIN product_option o USING (product_code, option_no)"
				+ " WHERE s.product_code = product.product_code AND o.status = 'ACTIVE') = 0");
		jdbc.update("UPDATE product_option_stock SET stock_qty = 0 WHERE product_code = '1000123'");
		read(md, "/goods?state=SOLD_OUT").andExpect(jsonPath("$.total").value(soldOut + 1))
				.andExpect(jsonPath("$.rows[*].row.state", everyItem(is("SOLD_OUT"))));
		read(md, "/goods?q=1000123").andExpect(jsonPath("$.total").value(1)).andExpect(jsonPath("$.rows[0].row.stock").value(0))
				.andExpect(jsonPath("$.rows[0].row.visible").value(true));
		jdbc.update("UPDATE product SET status = 'PAUSED' WHERE product_code = '1000123'");
		read(md, "/goods?q=1000123").andExpect(jsonPath("$.counts.PAUSED").value(1)).andExpect(jsonPath("$.rows[0].row.visible").value(false));
		read(md, "/goods?category=SHOES").andExpect(jsonPath("$.total").value(count("SELECT COUNT(*) FROM product p JOIN product_category c"
				+ " ON c.category_code = p.category_code WHERE c.item_type = 'SHOES'")));
		read(login("mk_admin"), "/goods").andExpect(status().isForbidden());
	}

	@Test
	void 재고와_재고_이력_재입고_신청() throws Exception {
		MockHttpSession md = login("md_admin");
		jdbc.update("UPDATE product_option_stock SET stock_qty = 3 WHERE product_code = '1000123' AND option_no = 1");
		read(md, "/stocks?q=1000123&state=LOW").andExpect(jsonPath("$.low").value(5))
				.andExpect(jsonPath("$.rows[?(@.row.optionNo == 1)].row.stockQty").value(3));
		read(md, "/stocks/1000123/1").andExpect(status().isOk()).andExpect(jsonPath("$[0].changeName").isNotEmpty())
				.andExpect(jsonPath("$[*].orderNo", everyItem(is((Object) null)))); // 주문 권한이 없으면 주문 번호를 보내지 않음
		int waiting = count("SELECT COUNT(DISTINCT product_code, option_no) FROM product_restock_alert WHERE notified_at IS NULL");
		read(md, "/restocks?state=WAITING").andExpect(jsonPath("$.total").value(waiting)).andExpect(jsonPath("$.counts.WAITING").value(waiting))
				.andExpect(content().string(not(containsString("memberId"))));
	}

	@Test
	void 카테고리_추가_수정_숨김() throws Exception {
		MockHttpSession md = login("md_admin");
		String parent = jdbc.queryForObject("SELECT category_code FROM product_category WHERE depth = 2 ORDER BY category_code LIMIT 1", String.class);
		String b = "{\"parentCode\":\"" + parent + "\",\"categoryCode\":\"test_leaf\",\"categoryName\":\"시험 카테고리\"}";
		send(md, "/categories", b).andExpect(status().isOk());
		assertThat(jdbc.queryForMap("SELECT depth, is_active, created_by FROM product_category WHERE category_code = 'TEST_LEAF'"))
				.containsEntry("depth", 3).containsEntry("is_active", "Y").containsEntry("created_by", "A:md_admin");
		send(md, "/categories", b).andExpect(status().isBadRequest());
		send(md, "/categories", b.replace("test_leaf", "test_two")).andExpect(jsonPath("$.message").value("같은 상위 카테고리에 같은 이름이 있습니다."));
		send(md, "/categories", b.replace(parent, "TEST_LEAF").replace("test_leaf", "test_4")).andExpect(status().isOk()); // 4단계까지
		send(md, "/categories", b.replace(parent, "TEST_4").replace("test_leaf", "test_5")).andExpect(jsonPath("$.message").value("카테고리는 4단계까지 만들 수 있습니다."));
		String hide = "{\"categoryName\":\"시험\",\"sortOrder\":9,\"noticeType\":\"CLOTHING\",\"active\":false}";
		send(md, "/categories/TEST_LEAF", hide).andExpect(status().isBadRequest()); // 하위가 사용 중
		send(md, "/categories/TEST_4", hide).andExpect(status().isOk());
		send(md, "/categories/TEST_LEAF", hide).andExpect(status().isOk());
		String used = jdbc.queryForObject("SELECT category_code FROM product WHERE product_code = '1000123'", String.class);
		send(md, "/categories/" + used, hide).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", containsString("숨길 수 없습니다")));
		send(md, "/categories/" + parent, hide).andExpect(status().isBadRequest()); // 하위가 사용 중
		send(md, "/categories/NOPE", hide).andExpect(status().isNotFound());
		read(md, "/categories").andExpect(jsonPath("$.categories[?(@.categoryCode == 'TEST_LEAF')].active").value(false));
	}

	@Test
	void 배송_관리는_주문_안의_브랜드마다_한_줄() throws Exception {
		MockHttpSession cs = login("cs_admin");
		for (String st : new String[] { "ORDERED", "PREPARING", "SHIPPING", "DELIVERED", "CONFIRMED" }) {
			int n = count("SELECT COUNT(DISTINCT i.order_no, i.brand_id) FROM order_item i JOIN orders o USING (order_no) WHERE o.status = 'PAID' AND i.status = ?", st);
			read(cs, "/shippings?status=" + st).andExpect(status().isOk()).andExpect(jsonPath("$.total").value(n)).andExpect(jsonPath("$.counts." + st).value(n))
					.andExpect(jsonPath("$.rows.length()").value(Math.min(n, 20)));
		}
		String invoice = jdbc.queryForObject("SELECT s.invoice_no FROM delivery_shipment s JOIN order_item i USING (order_no, brand_id)"
				+ " WHERE i.status = 'CONFIRMED' AND s.claim_no IS NULL LIMIT 1", String.class);
		read(cs, "/shippings?status=CONFIRMED&q=" + invoice).andExpect(jsonPath("$.total").value(1)).andExpect(jsonPath("$.rows[0].invoiceNo").value(invoice))
				.andExpect(jsonPath("$.rows[0].carrierName").isNotEmpty()).andExpect(jsonPath("$.rows[0].ordererName", containsString("*")));
		send(cs, "/orders/search", "{}").andExpect(jsonPath("$.counts.ALL").value(count("SELECT COUNT(*) FROM orders")))
				.andExpect(jsonPath("$.counts.PAID").value(count("SELECT COUNT(*) FROM orders WHERE status = 'PAID'")));
	}

	@Test
	void 매출은_결제_원장과_같음() throws Exception {
		MockHttpSession cs = login("cs_admin");
		long net = jdbc.queryForObject("SELECT SUM(amount) FROM payment WHERE status = 'COMPLETED' AND completed_at >= '2026-11-01' AND completed_at < '2026-12-01'",
				Long.class);
		String body = read(cs, "/stats/sales?ym=2026-11").andExpect(status().isOk()).andExpect(jsonPath("$.ym").value("2026-11"))
				.andExpect(jsonPath("$.days.length()").value(30)).andExpect(jsonPath("$.months[?(@.month == 11)].net").value((int) net))
				.andReturn().getResponse().getContentAsString();
		long paid = 0;
		for (var d : tools.jackson.databind.json.JsonMapper.builder().build().readTree(body).get("days")) {
			paid += d.get("paid").asLong() - d.get("refund").asLong();
		}
		assertThat(paid).isEqualTo(net);
		read(cs, "/stats/sales?ym=2999-01").andExpect(jsonPath("$.ym").value(LocalDate.now().toString().substring(0, 7)));
		read(login("mk_admin"), "/stats/sales").andExpect(status().isForbidden());
	}

	@Test
	void 상품_순위와_장바구니_찜_검색어_방문() throws Exception {
		MockHttpSession cs = login("cs_admin");
		jdbc.update("UPDATE orders SET paid_at = NOW() WHERE order_no = '20261128000001'");
		for (String g : new String[] { "PRODUCT", "BRAND", "CATEGORY" }) {
			read(cs, "/stats/ranking?days=7&sort=AMOUNT&group=" + g).andExpect(status().isOk()).andExpect(jsonPath("$.items[0].rank.quantity").isNumber())
					.andExpect(jsonPath("$.items[0].rank.name").isNotEmpty());
		}
		read(cs, "/stats/ranking?group=CART").andExpect(jsonPath("$.items.length()").value(count("SELECT COUNT(DISTINCT product_code) FROM cart_item")));
		read(cs, "/stats/ranking?group=LIKE").andExpect(jsonPath("$.items[0].interest.members").value(
				count("SELECT COUNT(*) AS n FROM product_like GROUP BY product_code ORDER BY n DESC LIMIT 1")));
		jdbc.update("UPDATE search_log SET created_at = NOW()");
		String one = jdbc.queryForObject("SELECT keyword FROM search_log GROUP BY keyword HAVING COUNT(DISTINCT visitor_key) = 1 LIMIT 1", String.class);
		read(login("mk_admin"), "/stats/keywords?days=7").andExpect(status().isOk()).andExpect(jsonPath("$.popular[0].visitors").isNumber())
				.andExpect(jsonPath("$.popular[?(@.keyword == '" + one + "')]").isEmpty()); // 한 사람만 검색한 말은 뺌
		read(login("mk_admin"), "/stats/visits").andExpect(status().isOk()).andExpect(jsonPath("$.days.length()").value(LocalDate.now().getDayOfMonth()))
				.andExpect(jsonPath("$.pages").isArray());
		read(login("op_admin"), "/stats/stay?group=MISS&days=7").andExpect(status().isOk()).andExpect(jsonPath("$.group").value("MISS"));
		read(login("mk_admin"), "/stats/stay").andExpect(status().isForbidden()); // 판매를 볼 수 없는 역할
	}

	@Test
	void 탈퇴_회원과_등급_기준() throws Exception {
		MockHttpSession op = login("op_admin");
		int gone = count("SELECT COUNT(*) FROM member_withdrawal");
		read(op, "/members/withdrawals").andExpect(jsonPath("$.total").value(gone)).andExpect(jsonPath("$.reasons.length()").value(8));
		send(op, "/members/search", "{\"status\":\"DORMANT\"}").andExpect(jsonPath("$.counts.WITHDRAWN").value(gone))
				.andExpect(jsonPath("$.counts.DORMANT").value(count("SELECT COUNT(*) FROM member_account WHERE status = 'DORMANT'")));
		read(op, "/members/grades").andExpect(jsonPath("$.grades.length()").value(4)).andExpect(jsonPath("$.benefits[0].benefitName").isNotEmpty());
		send(op, "/members/grades/BLUE", "{\"minScore\":300000,\"pointRate\":1.25,\"slogan\":\"새 문구\"}").andExpect(status().isOk());
		assertThat(jdbc.queryForObject("SELECT CONCAT(min_score, ':', point_rate, ':', slogan, ':', updated_by) FROM member_grade WHERE grade_code = 'BLUE'",
				String.class)).isEqualTo("300000:1.25:새 문구:A:op_admin");
		send(op, "/members/grades/BLUE", "{\"minScore\":600000,\"pointRate\":1}").andExpect(status().isBadRequest()); // GOLD와 같음
		send(op, "/members/grades/GREEN", "{\"minScore\":10,\"pointRate\":1}").andExpect(status().isBadRequest());
		send(op, "/members/grades/BLUE", "{\"minScore\":300000,\"pointRate\":1.255}").andExpect(status().isBadRequest());
		send(login("cs_admin"), "/members/grades/BLUE", "{\"minScore\":300000,\"pointRate\":1}").andExpect(status().isForbidden());
	}

	@Test
	void 포인트_내역은_권한에_따라_아이디를_가림() throws Exception {
		jdbc.update("UPDATE member_point_history SET created_at = NOW()");
		int all = count("SELECT COUNT(*) FROM member_point_history");
		send(login("op_admin"), "/points/search", "{\"days\":7}").andExpect(jsonPath("$.total").value(all))
				.andExpect(jsonPath("$.plus").value(count("SELECT SUM(change_point) FROM member_point_history WHERE change_point > 0")))
				.andExpect(jsonPath("$.rows[0].memberId", not(containsString("*"))));
		MockHttpSession mk = login("mk_admin");
		send(mk, "/points/search", "{\"days\":7}").andExpect(jsonPath("$.rows[*].memberId", everyItem(containsString("***"))))
				.andExpect(jsonPath("$.rows[*].orderNo", everyItem(is((Object) null))));
		String id = jdbc.queryForObject("SELECT member_id FROM member_point_history LIMIT 1", String.class);
		send(mk, "/points/search", "{\"days\":7,\"memberId\":\"" + id + "\"}").andExpect(status().isOk());
		assertThat(jdbc.queryForObject("SELECT member_id FROM admin_access_log WHERE admin_id = 'mk_admin' AND access_type = 'VIEW' ORDER BY log_no DESC LIMIT 1",
				String.class)).isEqualTo(id);
	}

	@Test
	void 대시보드_현황은_권한이_있는_상자만() throws Exception {
		read(login("md_admin"), "/dashboard").andExpect(jsonPath("$.cards.length()").value(1)).andExpect(jsonPath("$.cards[0].code").value("PRODUCT"))
				.andExpect(jsonPath("$.recents.orders").isEmpty());
		MockHttpSession cs = login("cs_admin");
		jdbc.update("UPDATE product_question SET is_secret = 'Y', question_content = '비밀 내용입니다 1234'");
		int waiting = count("SELECT COUNT(*) FROM product_question q LEFT JOIN product_question_answer a USING (product_code, question_no)"
				+ " WHERE q.status = 'ACTIVE' AND a.question_no IS NULL");
		read(cs, "/dashboard").andExpect(jsonPath("$.cards[*].code").value(org.hamcrest.Matchers.contains("ORDER", "CLAIM", "FEEDBACK")))
				.andExpect(jsonPath("$.cards[2].items[0].count").value(waiting)).andExpect(jsonPath("$.recents.orders.length()").value(5))
				.andExpect(content().string(not(containsString("비밀 내용입니다"))));
		read(cs, "/questions?status=WAITING").andExpect(jsonPath("$.total").value(waiting));
		read(cs, "/terms").andExpect(status().isForbidden());
		read(login("admin01"), "/terms").andExpect(status().isOk()).andExpect(jsonPath("$[0].content").isNotEmpty());
	}
}
