package com.fashionmall.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.chat.dto.ChatTurn;
import com.fashionmall.chat.service.ChatAiException;
import com.fashionmall.chat.service.ChatService;
import com.sun.net.httpserver.HttpServer;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 실제 AI를 쓰는 길: Claude API 자리에 이 PC의 가짜 서버를 두고 주고받는 내용을 검사 (요금 없음) */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
@ExtendWith(OutputCaptureExtension.class)
class ClaudeChatTest {

	private record Reply(int status, String body) {
	}

	private static final HttpServer SERVER;
	private static final Deque<Reply> REPLIES = new ArrayDeque<>();
	private static final List<String> REQUESTS = new ArrayList<>();

	static {
		try {
			SERVER = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
		SERVER.createContext("/v1/messages", ex -> {
			REQUESTS.add(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
			Reply r = REPLIES.size() > 1 ? REPLIES.poll() : REPLIES.peek(); // 마지막 답은 되풀이
			byte[] b = r.body().getBytes(StandardCharsets.UTF_8);
			ex.getResponseHeaders().add("Content-Type", "application/json");
			ex.sendResponseHeaders(r.status(), b.length);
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
	ChatService chat;
	@Autowired
	JsonMapper json;

	@BeforeEach
	void reset() {
		REPLIES.clear();
		REQUESTS.clear();
	}

	private void reply(String stop, Object... content) {
		REPLIES.add(new Reply(200, json.writeValueAsString(Map.of("id", "msg_1", "type", "message", "role", "assistant", "model", "claude-haiku-5-5",
				"content", content, "stop_reason", stop, "usage", Map.of("input_tokens", 100, "output_tokens", 20)))));
	}

	private void replyText(String answer, String... codes) {
		reply("end_turn", Map.of("type", "text", "text", json.writeValueAsString(Map.of("answer", answer, "product_codes", codes))));
	}

	private static Map<String, Object> toolUse(String name, Map<String, Object> input) {
		return Map.of("type", "tool_use", "id", "toolu_1", "name", name, "input", input);
	}

	private JsonNode request(int i) {
		return json.readTree(REQUESTS.get(i));
	}

	/** i번째 요청의 마지막 메시지에 담긴 기능 실행 결과 */
	private JsonNode toolResult(int i) {
		JsonNode messages = request(i).get("messages");
		return messages.get(messages.size() - 1).get("content").get(0);
	}

	private static String textOf(JsonNode n) {
		return n.isString() ? n.asString() : n.get(0).get("text").asString();
	}

	@Test
	void 상품을_찾아_답하고_지어낸_상품은_빼고_다음_질문에_앞_상품을_알려_줌() {
		reply("tool_use", Map.of("type", "thinking", "thinking", "", "signature", "sig-abc"),
				toolUse("search_products", Map.of("category", "COAT", "max_price", 400000)));
		replyText("**울 코트**를 권합니다.", "1000123", "9999999", "1000123");
		ChatTurn t = chat.ask(null, List.of(), "코트 추천해 줘", null);

		assertThat(t.answer()).isEqualTo("울 코트를 권합니다.");
		assertThat(t.shown()).extracting(ChatTurn.Shown::productCode).containsExactly("1000123");
		assertThat(chat.cards(List.of("1000123"), null)).singleElement().satisfies(c -> assertThat(c.getSalePrice()).isEqualTo(398_000));

		JsonNode first = request(0);
		assertThat(first.get("model").asString()).isEqualTo("claude-haiku-5-5");
		assertThat(first.has("temperature")).isFalse();
		assertThat(first.get("tools")).hasSize(2);
		assertThat(first.get("output_config").get("format").get("type").asString()).isEqualTo("json_schema");
		assertThat(first.get("system").toString()).contains("의류 > ", "=COAT");
		// 생각 블록은 받은 그대로 돌려보냄
		assertThat(request(1).get("messages").get(1).toString()).contains("\"signature\":\"sig-abc\"");
		JsonNode products = json.readTree(textOf(toolResult(1).get("content"))).get("products");
		assertThat(products).isNotEmpty();
		products.forEach(p -> assertThat(p.get("price").asLong()).isLessThanOrEqualTo(400_000));

		REQUESTS.clear();
		replyText("네, 그 코트요.", "1000123"); // 이번에 찾지 않았지만 앞에서 보여 준 상품
		REPLIES.poll();
		ChatTurn next = chat.ask(null, List.of(t), "첫 번째 거 더 알려 줘", null);
		assertThat(next.shown()).hasSize(1);
		JsonNode m = request(0).get("messages");
		assertThat(m).hasSize(3);
		assertThat(m.get(2).toString()).contains("1. 1000123 울 캐시미어 핸드메이드 코트");
	}

	@Test
	void 회원의_체형과_아이디는_보내지_않고_비슷한_체형_리뷰만_보냄() {
		reply("tool_use", toolUse("get_product", Map.of("product_code", "1000123")));
		replyText("S를 권합니다.");
		chat.ask("jiwoo01", List.of(), "이거 사이즈 어때?", "1000123");

		assertThat(request(0).get("messages").toString()).contains("<viewing_product>1000123</viewing_product>");
		JsonNode p = json.readTree(textOf(toolResult(1).get("content")));
		assertThat(p.get("measurements_cm")).isNotEmpty();
		assertThat(p.get("size_votes").get("정사이즈").asInt()).isEqualTo(7);
		assertThat(p.get("reviews_by_similar_body")).isNotEmpty();
		assertThat(p.get("reviews_by_similar_body").toString()).doesNotContain("reviewer_body");
		assertThat(String.join("", REQUESTS)).doesNotContain("jiwoo01", "20261", "test-secret-key");
	}

	@Test
	void 틀린_코드는_이유를_알려_주고_계속_찾기만_하면_멈춤() {
		reply("tool_use", toolUse("search_products", Map.of("category", "NOPE")));
		assertThatThrownBy(() -> chat.ask(null, List.of(), "코트", null)).isInstanceOf(ChatAiException.class);
		assertThat(REQUESTS).hasSize(5);
		assertThat(toolResult(1).get("is_error").asBoolean()).isTrue();
		assertThat(request(3).has("tool_choice")).isFalse();
		assertThat(request(4).get("tool_choice").get("type").asString()).isEqualTo("none");
	}

	@Test
	void 거절_잘린_답_틀린_모양_인증_실패는_답하지_못함으로(CapturedOutput out) {
		reply("refusal");
		assertThatThrownBy(() -> chat.ask(null, List.of(), "비밀질문", null)).isInstanceOf(ChatAiException.class);
		REPLIES.clear();
		reply("max_tokens", Map.of("type", "text", "text", "{\"answer\":\"반"));
		assertThatThrownBy(() -> chat.ask(null, List.of(), "비밀질문", null)).isInstanceOf(ChatAiException.class);
		REPLIES.clear();
		reply("end_turn", Map.of("type", "text", "text", "그냥 글"));
		assertThatThrownBy(() -> chat.ask(null, List.of(), "비밀질문", null)).isInstanceOf(ChatAiException.class);
		REPLIES.clear();
		REPLIES.add(new Reply(401, "{\"type\":\"error\",\"error\":{\"type\":\"authentication_error\",\"message\":\"invalid x-api-key\"}}"));
		assertThatThrownBy(() -> chat.ask(null, List.of(), "비밀질문", null)).isInstanceOf(ChatAiException.class);
		assertThat(out.getAll()).contains("인증 실패").doesNotContain("비밀질문", "test-secret-key");
	}
}
