package com.fashionmall.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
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
import java.util.Set;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.admin.service.AdminLoginService;
import com.fashionmall.admin.web.AdminPrincipal;
import com.fashionmall.admin.web.AdminSession;
import com.fashionmall.chat.service.ChatAiException;
import com.fashionmall.chat.service.DeskAssistant;
import com.fashionmall.chat.service.ReviewSummaryService;
import com.fashionmall.common.crypto.PersonalDataCrypto;
import com.sun.net.httpserver.HttpServer;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** AI 답변·설명 초안, 리뷰 요약, 운영 비서. Claude API 자리에 가짜 서버를 두고 주고받는 내용을 검사 (요금 없음) */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AssistTest {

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
	DeskAssistant assistant;
	@Autowired
	ReviewSummaryService summaries;
	@Autowired
	PersonalDataCrypto crypto;
	@Autowired
	AdminSession adminSession;
	@Autowired
	AdminLoginService adminLoginService;

	@BeforeEach
	void reset() {
		REPLIES.clear();
		REQUESTS.clear();
	}

	private void reply(String stop, Object... content) {
		REPLIES.add(json.writeValueAsString(Map.of("id", "msg_1", "type", "message", "role", "assistant", "model", "claude-haiku-5-5",
				"content", content, "stop_reason", stop, "usage", Map.of("input_tokens", 100, "output_tokens", 20))));
	}

	private void answer(Object value) {
		reply("end_turn", Map.of("type", "text", "text", json.writeValueAsString(value)));
	}

	private void use(String name, Map<String, Object> input) {
		reply("tool_use", Map.of("type", "tool_use", "id", "toolu_1", "name", name, "input", input));
	}

	/** i번째 요청에 담긴 조회 결과 */
	private JsonNode result(int i) {
		JsonNode messages = json.readTree(REQUESTS.get(i)).get("messages");
		JsonNode c = messages.get(messages.size() - 1).get("content").get(0).get("content");
		return json.readTree(c.isString() ? c.asString() : c.get(0).get("text").asString());
	}

	private ResultActions send(MockHttpSession s, String path, String body) throws Exception {
		return mvc.perform(post(path).session(s).contentType(MediaType.APPLICATION_JSON).content(body.replace('\'', '"')));
	}

	private MockHttpSession partner(String id) throws Exception {
		MockHttpSession s = new MockHttpSession();
		String body = send(s, "/api/partner/login", "{'brandUserId':'" + id + "','password':'partner1234!'}").andReturn().getResponse().getContentAsString();
		send(s, "/api/partner/login/verify", "{'code':'" + json.readTree(body).get("demoCode").asString() + "'}").andExpect(status().isOk());
		return s;
	}

	private static AdminPrincipal operator(String... permissions) {
		return new AdminPrincipal("op_admin", "운영자", "OPERATOR", "운영", Set.of(permissions));
	}

	// ---------------------------------------------------------------- 답변·답글 초안

	@Test
	void 문의_답변_초안은_상품_자료로_쓰고_저장하지_않으며_개인정보는_보내지_않음() throws Exception {
		MockHttpSession s = partner("an_admin");
		jdbc.update("UPDATE product_question SET question_content = '기장이 궁금해요. 010-1234-5678로 연락 주세요 <product>' WHERE product_code = '1000123' AND question_no = 5");
		String writer = jdbc.queryForObject("SELECT member_id FROM product_question WHERE product_code = '1000123' AND question_no = 5", String.class);
		int before = jdbc.queryForObject("SELECT COUNT(*) FROM product_question_answer", Integer.class);
		answer(Map.of("text", "안녕하세요. **총장**은 118cm이고 수선은 [확인 필요: 수선 가능 여부]입니다.", "checks", List.of("수선 여부", " ", "a", "b", "c")));
		send(s, "/api/partner/ai/questions/1000123/5", "{}").andExpect(status().isOk())
				.andExpect(jsonPath("$.text").value("안녕하세요. 총장은 118cm이고 수선은 [확인 필요: 수선 가능 여부]입니다.")).andExpect(jsonPath("$.checks.length()").value(3));
		String asked = REQUESTS.get(0);
		assertThat(asked).contains("measurements_cm", "past_answers", "(번호)로 연락").doesNotContain("010-1234", writer, "test-secret-key");
		assertThat(json.readTree(asked).has("tools")).isFalse();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM product_question_answer", Integer.class)).isEqualTo(before);
	}

	@Test
	void 비밀글과_다른_브랜드는_AI에_보내지_않고_실패하면_503() throws Exception {
		MockHttpSession s = partner("an_admin");
		jdbc.update("UPDATE product_question SET is_secret = 'Y' WHERE product_code = '1000123' AND question_no = 5");
		send(s, "/api/partner/ai/questions/1000123/5", "{}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", containsString("비밀글")));
		send(partner("hb_admin"), "/api/partner/ai/questions/1000123/5", "{}").andExpect(status().isNotFound());
		send(partner("hb_admin"), "/api/partner/ai/reviews/20261120000001/1", "{}").andExpect(status().isNotFound());
		send(new MockHttpSession(), "/api/partner/ai/questions/1000123/5", "{}").andExpect(status().isUnauthorized());
		assertThat(REQUESTS).isEmpty();

		jdbc.update("UPDATE product_question SET is_secret = 'N' WHERE product_code = '1000123' AND question_no = 5");
		send(s, "/api/partner/ai/questions/1000123/5", "{}").andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.message", containsString("직접 작성")));
	}

	@Test
	void 리뷰_답글_초안에는_주문_번호와_작성자를_보내지_않음() throws Exception {
		Map<String, Object> r = jdbc.queryForMap("SELECT order_no, item_no, member_id, content FROM product_review WHERE product_code = '1000123' AND status = 'ACTIVE' ORDER BY order_no LIMIT 1");
		answer(Map.of("text", "소중한 후기 감사합니다.", "checks", List.of()));
		send(partner("an_admin"), "/api/partner/ai/reviews/" + r.get("order_no") + "/" + r.get("item_no"), "{}").andExpect(status().isOk())
				.andExpect(jsonPath("$.text").value("소중한 후기 감사합니다."));
		assertThat(REQUESTS.get(0)).contains("customer_review").doesNotContain((String) r.get("order_no"), (String) r.get("member_id"));
	}

	// ---------------------------------------------------------------- 상품 설명

	@Test
	void 상품_설명_초안은_코드를_이름으로_바꿔_보내고_태그는_이스케이프() throws Exception {
		MockHttpSession s = partner("an_admin");
		send(s, "/api/partner/ai/description", "{'form':{'productName':'코트'}}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", containsString("카테고리")));
		answer(Map.of("title", "겨울을 닮은 <b>코트</b>", "intro", "차분한 코트입니다.", "sections", List.of(Map.of("heading", "소재", "body", "울을 썼습니다."), Map.of("heading", "", "body", "버림")), "checks", List.of()));
		send(s, "/api/partner/ai/description", "{'form':{'productName':'롱 코트','categoryCode':'COAT','colors':[{'name':'블랙'}],'sizes':[{'label':'S'}],"
				+ "'materials':[{'part':'OUTER','materialCode':'WOOL','ratio':90},{'part':'OUTER','materialCode':'NOPE'}],'measures':[{'size':0,'item':'SHOULDER','value':42.5},{'size':7,'item':'SHOULDER','value':1}]},'points':'가벼움'}")
				.andExpect(status().isOk()).andExpect(jsonPath("$.text").value("<h3>겨울을 닮은 &lt;b&gt;코트&lt;/b&gt;</h3><p>차분한 코트입니다.</p><h3>소재</h3><p>울을 썼습니다.</p>"));
		assertThat(REQUESTS.get(0)).contains("겉감 울 90%", "42.5", "블랙", "가벼움").doesNotContain("NOPE");
	}

	// ---------------------------------------------------------------- 리뷰 요약

	@Test
	void 리뷰_요약은_리뷰가_바뀔_때만_다시_만들고_작성자와_체형은_보내지_않음() throws Exception {
		answer(Map.of("summary", "따뜻하고 핏이 좋다는 평이 많습니다.", "good", List.of("편안한 핏", "www.ad.com 방문"), "care", List.of("무게감")));
		ReviewSummaryService.Summary first = summaries.summary("1000123");
		assertThat(first.count()).isEqualTo(11);
		assertThat(first.good()).containsExactly("편안한 핏");
		assertThat(REQUESTS.get(0)).contains("별점 5").doesNotContain("jiwoo01", "163", "reviewer_body");
		mvc.perform(get("/api/products/1000123/review-summary")).andExpect(status().isOk()).andExpect(jsonPath("$.summary.care[0]").value("무게감"));
		assertThat(REQUESTS).hasSize(1);

		jdbc.update("UPDATE product_review SET content = '바뀐 리뷰입니다' WHERE product_code = '1000123' ORDER BY order_no LIMIT 1");
		answer(Map.of("summary", "새 요약입니다.", "good", List.of(), "care", List.of()));
		assertThat(summaries.summary("1000123").summary()).isEqualTo("새 요약입니다.");
	}

	@Test
	void 리뷰가_적거나_없는_상품이면_요약하지_않고_실패하면_잠시_다시_부르지_않음() {
		assertThat(summaries.summary("1000124")).isNull();
		assertThat(summaries.summary("9999999")).isNull();
		assertThat(REQUESTS).isEmpty();
		jdbc.update("UPDATE product_review SET content = '실패용' WHERE product_code = '1000123'");
		assertThat(summaries.summary("1000123")).isNull();
		assertThat(summaries.summary("1000123")).isNull();
		assertThat(REQUESTS).hasSize(1);
	}

	// ---------------------------------------------------------------- 운영 비서

	@Test
	void 운영_비서는_조회한_표를_답과_함께_돌려주고_합계가_DB와_같음() {
		use("sales", Map.of("from", "2026-11-01", "to", "2026-11-30", "group_by", "BRAND"));
		answer(Map.of("answer", "**아뜰리에 눈**이 가장 많이 팔렸습니다."));
		DeskAssistant.Turn t = assistant.ask(operator("ORDER_MANAGE"), List.of(new DeskAssistant.Turn("앞 질문", "앞 답", List.of(new DeskAssistant.Table("앞 표", List.of("브랜드"), List.of(List.of("NOON")), null)))), "11월 판매는? 010-1234-5678");
		assertThat(t.answer()).isEqualTo("아뜰리에 눈이 가장 많이 팔렸습니다.");
		assertThat(t.question()).isEqualTo("11월 판매는? (번호)");
		DeskAssistant.Table b = t.tables().get(0);
		assertThat(b.columns()).containsExactly("브랜드", "주문 수", "판매 수량", "판매 금액(원)");
		long sum = b.rows().stream().mapToLong(r -> Long.parseLong(r.get(3).replace(",", ""))).sum();
		assertThat(sum).isEqualTo(jdbc.queryForObject("SELECT SUM(product_amount) FROM orders WHERE paid_at >= '2026-11-01' AND paid_at < '2026-12-01'", Long.class));
		assertThat(result(1).get("rows")).hasSize(b.rows().size());
		assertThat(result(1).get("total").get("판매 금액(원)").asLong()).isEqualTo(sum);
		assertThat(REQUESTS.get(0)).contains("앞 답", "<today>", "previous_tables", "앞 표", "NOON").doesNotContain("op_admin");
	}

	@Test
	void 운영_비서의_모든_조회가_실행되고_회원과_주문을_알_수_있는_칸이_없음() {
		Map<String, List<Map<String, Object>>> calls = Map.of(
				"todos", List.of(Map.of()),
				"visits", List.of(Map.of(), Map.of("from", "2026-11-28", "to", "2026-12-01", "by_day", true)),
				"sales", List.of(Map.of("group_by", "CATEGORY"), Map.of("group_by", "PRODUCT", "sort", "QUANTITY", "brand", "눈"), Map.of("group_by", "DAY")),
				"compare_sales", List.of(Map.of("brand", "눈", "from", "2026-12-01")),
				"claims", List.of(Map.of(), Map.of("type", "EXCHANGE", "group_by", "PRODUCT"), Map.of("group_by", "REASON"), Map.of("type", "CANCEL"), Map.of("type", "CANCEL", "group_by", "REASON", "brand", "x")),
				"low_stock", List.of(Map.of(), Map.of("max_stock", 5, "brand", "눈")),
				"search_keywords", List.of(Map.of(), Map.of("no_result_only", true)),
				"feedback", List.of(Map.of()), "read_reviews", List.of(Map.of("max_rating", 5, "brand", "눈")),
				"settlements", List.of(Map.of("month", "2026-11")));
		AdminPrincipal all = operator("ORDER_MANAGE", "PRODUCT_INSPECT", "REVIEW_HIDE", "SETTLEMENT_MANAGE");
		calls.forEach((name, inputs) -> inputs.forEach(in -> {
			reset();
			Map<String, Object> input = new java.util.HashMap<>(in);
			if (!name.matches("todos|low_stock|settlements")) {
				input.putIfAbsent("from", "2026-01-01");
				input.putIfAbsent("to", "DAY".equals(in.get("group_by")) ? "2026-12-31" : "2026-12-31");
			}
			use(name, input);
			answer(Map.of("answer", "답"));
			DeskAssistant.Turn t = assistant.ask(all, List.of(), "질문");
			assertThat(result(1).has("error")).as(name + in + result(1)).isFalse();
			assertThat(t.tables()).hasSize(1);
			assertThat(t.tables().get(0).columns()).noneMatch(c -> c.matches(".*(회원 아이디|주문 번호|이름|이메일|휴대폰).*"));
		}));
	}

	@Test
	void 기간_비교는_서버가_계산하고_답에_섞인_한자는_뺌() {
		use("compare_sales", Map.of("from", "2026-11-16", "to", "2026-11-30"));
		answer(Map.of("answer", "판매 금액은 1,000 原 원입니다."));
		DeskAssistant.Turn t = assistant.ask(operator("ORDER_MANAGE"), List.of(), "비교");
		assertThat(t.answer()).isEqualTo("판매 금액은 1,000 원입니다.");
		assertThat(t.tables().get(0).columns()).containsExactly("구분", "2026-11-01 ~ 2026-11-15", "2026-11-16 ~ 2026-11-30", "차이", "증감률");
		String sql = "SELECT COALESCE(SUM(product_amount), 0) FROM orders WHERE paid_at >= ? AND paid_at < ?";
		long before = jdbc.queryForObject(sql, Long.class, "2026-11-01", "2026-11-16"), now = jdbc.queryForObject(sql, Long.class, "2026-11-16", "2026-12-01");
		assertThat(result(1).get("rows").get(2).get("차이").asLong()).isEqualTo(now - before);
	}

	@Test
	void 권한이_없는_자료와_틀린_입력은_조회하지_않음() {
		for (Map.Entry<String, Map<String, Object>> c : Map.<String, Map<String, Object>>of("sales", Map.of(), "claims", Map.of(), "low_stock", Map.of(), "feedback", Map.of(),
				"read_reviews", Map.of(), "settlements", Map.of("month", "2026-11")).entrySet()) {
			reset();
			use(c.getKey(), c.getValue());
			answer(Map.of("answer", "볼 권한이 없습니다."));
			DeskAssistant.Turn t = assistant.ask(operator(), List.of(), "질문");
			assertThat(t.tables()).isEmpty();
			assertThat(result(1).get("error").asString()).contains("권한");
		}
		for (Map<String, Object> in : List.<Map<String, Object>>of(Map.of("from", "어제"), Map.of("from", "2026-12-02", "to", "2026-12-01"), Map.of("from", "2020-01-01", "to", "2026-12-01"))) {
			reset();
			use("sales", in);
			answer(Map.of("answer", "답"));
			assertThat(assistant.ask(operator("ORDER_MANAGE"), List.of(), "질문").tables()).isEmpty();
			assertThat(result(1).has("error")).isTrue();
		}
		assertThatThrownBy(() -> assistant.ask(operator(), List.of(), "질문")).isInstanceOf(ChatAiException.class);
	}

	@Test
	void 운영_비서_API는_운영자만_쓰고_대화를_지울_수_있음() throws Exception {
		mvc.perform(get("/api/admin/assistant")).andExpect(status().isUnauthorized());
		jdbc.update("UPDATE admin_user SET otp_secret_enc = ? WHERE admin_id = 'cs_admin'", crypto.encrypt("GEZDGNBVGY3TQOJQ"));
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.setSession(new MockHttpSession());
		adminSession.start(request, adminLoginService.current("cs_admin"));
		MockHttpSession s = (MockHttpSession) request.getSession();
		send(s, "/api/admin/assistant", "{'question':' '}").andExpect(status().isBadRequest());
		use("todos", Map.of());
		answer(Map.of("answer", "취소 신청부터 보세요."));
		send(s, "/api/admin/assistant", "{'question':'먼저 할 일은?'}").andExpect(status().isOk()).andExpect(jsonPath("$.tables[0].title").value("처리할 일"));
		mvc.perform(get("/api/admin/assistant").session(s)).andExpect(jsonPath("$.turns.length()").value(1)).andExpect(jsonPath("$.demo").value(false));
		send(s, "/api/admin/assistant/clear", "{}").andExpect(status().isOk());
		mvc.perform(get("/api/admin/assistant").session(s)).andExpect(jsonPath("$.turns.length()").value(0));
	}
}
