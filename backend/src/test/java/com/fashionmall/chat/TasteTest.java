package com.fashionmall.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.TestSessions;
import com.fashionmall.chat.service.ChatService;
import com.fashionmall.chat.service.RelatedService;
import com.fashionmall.chat.service.TasteFinder;
import com.fashionmall.chat.service.TasteService;
import com.fashionmall.member.web.LoginMember;
import com.fashionmall.member.web.LoginSession;
import com.fashionmall.product.dto.ProductSearch;
import com.sun.net.httpserver.HttpServer;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 연관 상품과 취향 추천. Claude API 자리에 가짜 서버를 두고 주고받는 내용을 검사 (요금 없음) */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class TasteTest {

	private static final HttpServer SERVER;
	private static final Deque<String> REPLIES = new ArrayDeque<>();
	private static final List<String> REQUESTS = new ArrayList<>();

	static {
		try {
			SERVER = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
		SERVER.createContext("/v1/messages", ex -> {
			REQUESTS.add(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
			String body = REPLIES.poll();
			byte[] b = (body == null ? "{\"type\":\"error\",\"error\":{\"type\":\"invalid_request_error\",\"message\":\"no reply\"}}" : body).getBytes(StandardCharsets.UTF_8);
			ex.getResponseHeaders().add("Content-Type", "application/json");
			ex.sendResponseHeaders(body == null ? 400 : 200, b.length);
			ex.getResponseBody().write(b);
			ex.close();
		});
		SERVER.start();
	}

	@DynamicPropertySource
	static void props(DynamicPropertyRegistry r) {
		r.add("fashionmall.chat.model", () -> "claude-haiku-5-5");
		r.add("anthropic.api-key", () -> "test-secret-key");
		r.add("anthropic.base-url", () -> "http://127.0.0.1:" + SERVER.getAddress().getPort());
	}

	@AfterAll
	static void stop() {
		SERVER.stop(0);
	}

	@Autowired
	MockMvc mvc;
	@Autowired
	JdbcTemplate jdbc;
	@Autowired
	JsonMapper json;
	@Autowired
	TasteFinder finder;
	@Autowired
	TasteService taste;
	@Autowired
	RelatedService related;
	@Autowired
	ChatService chat;
	@Autowired
	LoginSession loginSession;

	@BeforeEach
	void reset() {
		REPLIES.clear();
		REQUESTS.clear();
	}

	private void reply(String stop, Object content) {
		REPLIES.add(json.writeValueAsString(Map.of("id", "msg_1", "type", "message", "role", "assistant", "model", "claude-haiku-5-5",
				"content", List.of(content), "stop_reason", stop, "usage", Map.of("input_tokens", 100, "output_tokens", 20))));
	}

	private void answer(Object value) {
		reply("end_turn", Map.of("type", "text", "text", json.writeValueAsString(value)));
	}

	private void use(String name, Map<String, Object> input) {
		reply("tool_use", Map.of("type", "tool_use", "id", "toolu_1", "name", name, "input", input));
	}

	private static Map<String, String> pick(String code, String reason) {
		return Map.of("code", code, "reason", reason);
	}

	/** 스타일이 같은 회원 3명이 찾은 상품을 만듦 (기초 데이터의 회원) */
	private List<String> peers(String style, String product) {
		List<String> ids = jdbc.queryForList("SELECT member_id FROM member_account m WHERE status = 'ACTIVE' ORDER BY EXISTS (SELECT 1 FROM orders o JOIN order_item i ON i.order_no = o.order_no WHERE o.member_id = m.member_id AND i.product_code = '1000123'), member_id LIMIT 4", String.class);
		jdbc.update("DELETE FROM member_style");
		jdbc.update("DELETE FROM product_like");
		for (String id : ids) {
			jdbc.update("INSERT INTO member_style (member_id, style_code, created_by, updated_by) VALUES (?, ?, ?, ?)", id, style, id, id);
		}
		for (String id : ids.subList(1, 4)) {
			like(id, product);
		}
		return ids;
	}

	private void like(String id, String product) {
		jdbc.update("INSERT INTO product_like (member_id, product_code, liked_price, created_by, updated_by) VALUES (?, ?, 1000, ?, ?)", id, product, id, id);
	}

	private List<String> found(List<String> styles, String me) {
		return finder.find(styles, me, new ProductSearch(), 100).stream().map(f -> f.product().getProductCode()).toList();
	}

	@Test
	void 취향이_겹치는_여러_명이_찾은_상품만_나오고_내가_찜한_상품은_빠짐() {
		List<String> ids = peers("MINIMAL", "1000123");
		like(ids.get(1), "1000124"); // 한 사람만 찜
		assertThat(finder.find(List.of("MINIMAL"), null, new ProductSearch(), 100)).filteredOn(f -> f.product().getProductCode().equals("1000123"))
				.singleElement().satisfies(f -> assertThat(f.people()).isGreaterThanOrEqualTo(3));
		Integer bought = jdbc.queryForObject("SELECT COUNT(DISTINCT o.member_id) FROM order_item i JOIN orders o ON o.order_no = i.order_no JOIN member_style s ON s.member_id = o.member_id WHERE i.product_code = '1000124'", Integer.class);
		if (bought == 0) {
			assertThat(found(List.of("MINIMAL"), null)).doesNotContain("1000124");
		}
		assertThat(found(List.of("STREET"), null)).isEmpty();
		assertThat(found(List.of("MINIMAL"), ids.get(1))).doesNotContain("1000123");
		assertThat(found(List.of(), null)).isEmpty();
		// 정지된 회원은 세지 않음
		jdbc.update("UPDATE member_account SET status = 'SUSPENDED' WHERE member_id IN (?, ?, ?)", ids.get(0), ids.get(1), ids.get(2));
		assertThat(found(List.of("MINIMAL"), null)).doesNotContain("1000123");
	}

	@Test
	void AI가_조회한_상품만_보이고_찾은_사람_수는_DB_값이며_회원은_보내지_않음() {
		List<String> ids = peers("MINIMAL", "1000123");
		use("taste_products", Map.of("max_price", 9_000_000));
		answer(Map.of("message", "고객 90%가 찾습니다", "picks", List.of(pick("1000123", "단정한 겨울 코트"), pick("9999999", "없는 상품"), pick("1000123", "또"))));
		TasteService.Result r = taste.recommend(taste.known(List.of("MINIMAL", "없음")), null, "전화 010-1234-5678 코트", ids.get(0), "m:t1");
		assertThat(r.ai()).isTrue();
		assertThat(r.message()).isNull(); // 비율을 지어낸 말은 버림
		assertThat(r.items()).singleElement().satisfies(i -> {
			assertThat(i.product().getProductCode()).isEqualTo("1000123");
			assertThat(i.reason()).isEqualTo("단정한 겨울 코트");
			assertThat(i.people()).isGreaterThanOrEqualTo(3);
		});
		assertThat(REQUESTS).hasSize(2);
		assertThat(String.join("", REQUESTS)).contains("미니멀").doesNotContain("1234-5678").doesNotContain(ids.get(0) + "\"").doesNotContain(ids.get(1) + "\"");
	}

	@Test
	void AI가_실패하면_많이_찾은_순으로() {
		List<String> ids = peers("CLASSIC", "1000123");
		TasteService.Result r = taste.recommend(taste.known(List.of("CLASSIC")), null, null, ids.get(0), "m:t2");
		assertThat(r.ai()).isFalse();
		assertThat(r.items()).extracting(i -> i.product().getProductCode()).contains("1000123");
	}

	@Test
	void 연관_상품은_후보_안에서만_고르고_한_번_고르면_다시_씀() {
		RelatedService.Related rule = related.related("1000301", null); // 답이 없어 규칙으로
		assertThat(rule.ai()).isFalse();
		assertThat(rule.match()).isNotEmpty();
		assertThat(rule.similar()).extracting(p -> p.product().getProductCode()).doesNotContain("1000301");

		REQUESTS.clear();
		answer(Map.of("similar", List.of(), "match", List.of()));
		related.related("1000123", null); // 덜 고르면 쓰지 않음
		JsonNode sent = json.readTree(REQUESTS.get(0));
		String text = sent.get("messages").toString();
		assertThat(text).contains("similar_candidates", "match_candidates").doesNotContain("member");
		assertThat(related.related("1000123", null).ai()).isFalse();
		assertThat(REQUESTS).hasSize(1); // 실패한 뒤 바로 다시 묻지 않음

		List<String> similar = candidates(text, "similar_candidates"), match = candidates(text, "match_candidates");
		assertThat(similar).doesNotContain("1000123").doesNotContainAnyElementsOf(match);
	}

	private List<String> candidates(String text, String tag) {
		String part = text.substring(text.indexOf("<" + tag + ">"), text.indexOf("</" + tag + ">"));
		return java.util.regex.Pattern.compile("code\\W+(\\d{7})").matcher(part).results().map(m -> m.group(1)).toList();
	}

	@Test
	void 쇼핑_도우미는_저장해_둔_취향으로_찾고_모르면_물어보게_함() {
		List<String> ids = peers("MINIMAL", "1000123");
		use("products_by_taste", Map.of());
		answer(Map.of("answer", "골라 봤습니다.", "product_codes", List.of("1000123")));
		assertThat(chat.ask(ids.get(0), List.of(), "내 취향 상품", null).shown()).extracting(s -> s.productCode()).containsExactly("1000123");
		REQUESTS.clear();
		use("products_by_taste", Map.of());
		answer(Map.of("answer", "어떤 스타일을 좋아하세요?", "product_codes", List.of()));
		chat.ask(null, List.of(), "내 취향 상품", null);
		assertThat(REQUESTS.get(1)).contains("고객의 취향을 모름");
	}

	@Test
	void 취향은_로그인한_회원만_세_개까지_저장() throws Exception {
		mvc.perform(get("/api/taste")).andExpect(status().isOk()).andExpect(jsonPath("$.mine").isEmpty()).andExpect(jsonPath("$.styles.length()").value(6));
		mvc.perform(post("/api/my/styles").contentType(MediaType.APPLICATION_JSON).content("{\"styles\":[\"MINIMAL\"]}")).andExpect(status().isUnauthorized());
		mvc.perform(post("/api/taste").contentType(MediaType.APPLICATION_JSON).content("{\"styles\":[\"X\"]}")).andExpect(status().isBadRequest());
		MockHttpSession s = new MockHttpSession();
		TestSessions.login(loginSession, s, new LoginMember("jiwoo01", "지우", "GREEN"));
		mvc.perform(post("/api/my/styles").session(s).contentType(MediaType.APPLICATION_JSON).content("{\"styles\":[\"MINIMAL\",\"STREET\",\"SPORTY\",\"CASUAL\"]}"))
				.andExpect(status().isBadRequest());
		mvc.perform(post("/api/my/styles").session(s).contentType(MediaType.APPLICATION_JSON).content("{\"styles\":[\"STREET\",\"STREET\"]}"))
				.andExpect(status().isOk()).andExpect(jsonPath("$.mine[0]").value("STREET")).andExpect(jsonPath("$.mine.length()").value(1));
		mvc.perform(get("/api/products/9999999/related")).andExpect(status().isOk()).andExpect(jsonPath("$.data.similar").isEmpty());
	}
}
