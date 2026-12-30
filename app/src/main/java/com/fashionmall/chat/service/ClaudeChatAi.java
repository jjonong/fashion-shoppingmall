package com.fashionmall.chat.service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.core.JsonValue;
import com.anthropic.core.RequestOptions;
import com.anthropic.errors.AnthropicException;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.errors.RateLimitException;
import com.anthropic.errors.UnauthorizedException;
import com.anthropic.models.messages.AssistantMessageParam;
import com.anthropic.models.messages.Base64ImageSource;
import com.anthropic.models.messages.CacheControlEphemeral;
import com.anthropic.models.messages.ContentBlock;
import com.anthropic.models.messages.ContentBlockParam;
import com.anthropic.models.messages.ImageBlockParam;
import com.anthropic.models.messages.JsonOutputFormat;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.MessageParam;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.StopReason;
import com.anthropic.models.messages.TextBlockParam;
import com.anthropic.models.messages.Tool;
import com.anthropic.models.messages.ToolChoiceNone;
import com.anthropic.models.messages.ToolResultBlockParam;
import com.anthropic.models.messages.ToolUseBlock;
import com.anthropic.models.messages.Usage;
import com.anthropic.models.messages.UserMessageParam;
import com.fashionmall.chat.dto.ChatTurn;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Claude API로 답 만들기. AI가 조회 기능을 부르면 서버가 실행해 결과를 돌려주고, 답이 나올 때까지 되풀이한다(최대 {@value #MAX_TOOL_ROUNDS}번).
 * 답은 정해진 모양(글 + 보여 줄 상품 코드)의 JSON으로 받는다. 질문·답은 로그에 남기지 않고 사용량(토큰 수)만 남긴다.
 */
public class ClaudeChatAi implements ChatAi {

	private static final Logger log = LoggerFactory.getLogger(ClaudeChatAi.class);

	static final int MAX_TOOL_ROUNDS = 4;
	private static final long MAX_TOKENS = 4000; // 생각하는 토큰도 여기 들어감

	private static final long PHOTO_MAX_TOKENS = 8000; // 상품 설명까지 한 번에 씀
	private static final Duration PHOTO_TIMEOUT = Duration.ofSeconds(60);

	private final String model;
	private final String apiKey;
	private final String baseUrl;
	private final JsonMapper json;
	private volatile AnthropicClient client;

	/** @param apiKey 비우면 환경 변수 ANTHROPIC_API_KEY 등 SDK가 찾는 인증 정보 */
	public ClaudeChatAi(String model, String apiKey, String baseUrl, JsonMapper json) {
		this.model = model;
		this.apiKey = apiKey;
		this.baseUrl = baseUrl;
		this.json = json;
	}

	@Override
	public boolean demo() {
		return false;
	}

	/** 처음 물어볼 때 만듦: 인증 정보가 없어도 쇼핑몰 서버는 켜지게 */
	private synchronized AnthropicClient client() {
		if (client == null) {
			AnthropicOkHttpClient.Builder b = AnthropicOkHttpClient.builder().fromEnv();
			if (!apiKey.isBlank()) {
				b.apiKey(apiKey);
			}
			if (!baseUrl.isBlank()) {
				b.baseUrl(baseUrl);
			}
			client = b.timeout(Duration.ofSeconds(30)).maxRetries(1).build();
		}
		return client;
	}

	@Override
	public Answer answer(List<ChatTurn> history, ChatTurn now, ChatTools tools) {
		List<MessageParam> messages = new ArrayList<>();
		ChatTurn before = null;
		for (ChatTurn t : history) {
			messages.add(user(before, t));
			messages.add(MessageParam.ofAssistant(AssistantMessageParam.builder().content(t.answer()).build()));
			before = t;
		}
		messages.add(user(before, now));
		return call(() -> parse(loop("쇼핑 도우미", false, ChatPrompt.system(tools.catalog()), messages, List.of(SEARCH_TOOL, TASTE_TOOL, DETAIL_TOOL), ANSWER_FORMAT, tools::run)));
	}

	@Override
	public <T> T work(Job job, List<Said> history, String input, List<Skill> skills, BiFunction<String, Map<?, ?>, Map<String, Object>> run, Class<T> type) {
		List<MessageParam> messages = new ArrayList<>();
		for (Said h : history) {
			messages.add(MessageParam.ofUser(UserMessageParam.builder().content(h.question()).build()));
			messages.add(MessageParam.ofAssistant(AssistantMessageParam.builder().content(h.answer()).build()));
		}
		messages.add(MessageParam.ofUser(UserMessageParam.builder().content(input).build()));
		return call(() -> {
			Message m = loop(job.name(), job.quick(), job.system(), messages, skills.stream().map(ClaudeChatAi::tool).toList(), format(job.fields()), run);
			return read(m, type);
		});
	}

	@Override
	public <T> T see(Job job, List<byte[]> photos, String input, Class<T> type) {
		List<ContentBlockParam> content = new ArrayList<>();
		for (int i = 0; i < photos.size(); i++) {
			content.add(ContentBlockParam.ofText(TextBlockParam.builder().text("사진 " + (i + 1)).build()));
			content.add(ContentBlockParam.ofImage(ImageBlockParam.builder().source(Base64ImageSource.builder()
					.mediaType(Base64ImageSource.MediaType.IMAGE_JPEG).data(Base64.getEncoder().encodeToString(photos.get(i))).build()).build()));
		}
		content.add(ContentBlockParam.ofText(TextBlockParam.builder().text(input).build()));
		return call(() -> {
			Message m = client().messages().create(MessageCreateParams.builder().model(model).maxTokens(PHOTO_MAX_TOKENS)
					.systemOfTextBlockParams(List.of(TextBlockParam.builder().text(job.system()).cacheControl(CacheControlEphemeral.builder().build()).build()))
					.messages(List.of(MessageParam.ofUserOfContentBlockParams(content)))
					.outputConfig(OutputConfig.builder().effort(OutputConfig.Effort.MEDIUM).format(format(job.fields())).build()).build(),
					RequestOptions.builder().timeout(PHOTO_TIMEOUT).build());
			log.info("{} 사용량: 사진 {}장, 입력 {} · 출력 {} 토큰", job.name(), photos.size(), m.usage().inputTokens(), m.usage().outputTokens());
			StopReason stop = m.stopReason().orElse(null);
			if (!StopReason.END_TURN.equals(stop)) {
				throw new ChatAiException("답이 끝나지 않음: " + (stop == null ? "" : stop.asString()));
			}
			return read(m, type);
		});
	}

	private <T> T read(Message m, Class<T> type) {
		try {
			T t = json.readValue(text(m), type);
			if (t == null) {
				throw new ChatAiException("빈 답");
			}
			return t;
		} catch (JacksonException e) {
			throw new ChatAiException("답의 모양이 다름");
		}
	}

	private static Tool tool(Skill s) {
		Tool.InputSchema.Properties.Builder p = Tool.InputSchema.Properties.builder();
		s.fields().forEach((k, v) -> p.putAdditionalProperty(k, JsonValue.from(v)));
		return Tool.builder().name(s.name()).description(s.description()).inputSchema(Tool.InputSchema.builder().properties(p.build()).build()).build();
	}

	private static JsonOutputFormat format(Map<String, Object> fields) {
		return JsonOutputFormat.builder().schema(JsonOutputFormat.Schema.builder()
				.putAdditionalProperty("type", JsonValue.from("object"))
				.putAdditionalProperty("properties", JsonValue.from(fields))
				.putAdditionalProperty("required", JsonValue.from(List.copyOf(fields.keySet())))
				.putAdditionalProperty("additionalProperties", JsonValue.from(false)).build()).build();
	}

	/** SDK 오류를 기록하고 {@link ChatAiException}으로 바꿈 */
	private static <T> T call(Supplier<T> work) {
		try {
			return work.get();
		} catch (UnauthorizedException e) {
			log.error("Claude API 인증 실패. anthropic.api-key를 확인할 것");
			throw new ChatAiException("인증 실패", e);
		} catch (RateLimitException e) {
			log.warn("Claude API 사용 한도 초과");
			throw new ChatAiException("사용 한도 초과", e);
		} catch (AnthropicServiceException e) {
			log.error("Claude API 오류 {} {}", e.statusCode(), e.type().map(Object::toString).orElse(""));
			throw new ChatAiException("API 오류", e);
		} catch (AnthropicException e) {
			log.error("Claude API에 연결하지 못함 ({})", e.getClass().getSimpleName());
			throw new ChatAiException("연결 실패", e);
		}
	}

	/** 기능을 부르지 않은 마지막 답이 나올 때까지 되풀이 */
	private Message loop(String name, boolean quick, String prompt, List<MessageParam> messages, List<Tool> tools, JsonOutputFormat format,
			BiFunction<String, Map<?, ?>, Map<String, Object>> run) {
		// 안내문은 누구에게나 같아서 따로 캐시 (대화는 아래 cacheControl이 이어서 캐시)
		List<TextBlockParam> system = List.of(TextBlockParam.builder().text(prompt).cacheControl(CacheControlEphemeral.builder().build()).build());
		long in = 0, cached = 0, out = 0;
		for (int round = 0;; round++) {
			MessageCreateParams.Builder b = MessageCreateParams.builder().model(model).maxTokens(MAX_TOKENS)
					.systemOfTextBlockParams(system).messages(messages)
					.outputConfig(OutputConfig.builder().effort(quick ? OutputConfig.Effort.LOW : OutputConfig.Effort.MEDIUM).format(format).build())
					.cacheControl(CacheControlEphemeral.builder().build());
			tools.forEach(b::addTool);
			if (round >= MAX_TOOL_ROUNDS && !tools.isEmpty()) {
				b.toolChoice(ToolChoiceNone.builder().build()); // 그만 찾고 지금까지 찾은 것으로 답하게
			}
			Message m = client().messages().create(b.build());
			Usage u = m.usage();
			in += u.inputTokens() + u.cacheCreationInputTokens().orElse(0L);
			cached += u.cacheReadInputTokens().orElse(0L);
			out += u.outputTokens();

			StopReason stop = m.stopReason().orElse(null);
			if (StopReason.TOOL_USE.equals(stop) && round < MAX_TOOL_ROUNDS) {
				messages.add(m.toParam()); // 생각 블록까지 받은 그대로 돌려보내야 함
				List<ContentBlockParam> results = new ArrayList<>();
				for (ContentBlock block : m.content()) {
					block.toolUse().ifPresent(use -> results.add(ContentBlockParam.ofToolResult(run(name, use, run))));
				}
				messages.add(MessageParam.ofUserOfContentBlockParams(results));
				continue;
			}
			log.info("{} 사용량: 호출 {}번, 입력 {} · 캐시 {} · 출력 {} 토큰", name, round + 1, in, cached, out);
			if (!StopReason.END_TURN.equals(stop)) {
				throw new ChatAiException("답이 끝나지 않음: " + (stop == null ? "" : stop.asString()));
			}
			return m;
		}
	}

	@Override
	public List<Pick> pick(List<Item> seen, List<Item> candidates, int count) {
		String products = "<seen_products>\n" + lines(seen, false) + "</seen_products>\n<candidates>\n" + lines(candidates, true) + "</candidates>\n" + count + "개를 골라 줘.";
		return call(() -> {
			Message m = client().messages().create(MessageCreateParams.builder().model(model).maxTokens(MAX_TOKENS)
					.system(ChatPrompt.PICK).addUserMessage(products)
					.outputConfig(OutputConfig.builder().effort(OutputConfig.Effort.LOW).format(PICK_FORMAT).build()).build(),
					RequestOptions.builder().timeout(Duration.ofSeconds(12)).build());
			log.info("최근 본 상품 추천 사용량: 입력 {} · 출력 {} 토큰", m.usage().inputTokens(), m.usage().outputTokens());
			StopReason stop = m.stopReason().orElse(null);
			if (!StopReason.END_TURN.equals(stop)) {
				throw new ChatAiException("답이 끝나지 않음: " + (stop == null ? "" : stop.asString()));
			}
			try {
				PicksJson p = json.readValue(text(m), PicksJson.class);
				return p.picks() == null ? List.of() : p.picks().stream().map(x -> new Pick(x.product_code(), x.reason())).toList();
			} catch (JacksonException e) {
				throw new ChatAiException("답의 모양이 다름");
			}
		});
	}

	private static String lines(List<Item> items, boolean kind) {
		StringBuilder sb = new StringBuilder();
		for (Item i : items) {
			sb.append(i.productCode()).append(" | ").append(i.category()).append(" | ").append(i.brand()).append(" | ").append(i.name())
					.append(" | ").append(i.price()).append("원").append(kind ? i.similar() ? " | 비슷한 품목" : " | 함께 쓸 품목" : "").append('\n');
		}
		return sb.toString();
	}

	private record PickJson(String product_code, String reason) {
	}

	private record PicksJson(List<PickJson> picks) {
	}

	private static String text(Message m) {
		return m.content().stream().flatMap(c -> c.text().stream()).map(t -> t.text()).reduce((a, b) -> b).orElse("");
	}

	private ToolResultBlockParam run(String name, ToolUseBlock use, BiFunction<String, Map<?, ?>, Map<String, Object>> tools) {
		ToolResultBlockParam.Builder r = ToolResultBlockParam.builder().toolUseId(use.id());
		try {
			Map<String, Object> result = tools.apply(use.name(), use._input().convert(Map.class));
			return r.content(json.writeValueAsString(result)).isError(result.containsKey("error")).build();
		} catch (RuntimeException e) {
			log.error("{}: {} 실행 실패", name, use.name(), e);
			return r.content("지금 조회할 수 없음").isError(true).build();
		}
	}

	private record AnswerJson(String answer, List<String> product_codes) {
	}

	private Answer parse(Message m) {
		try {
			AnswerJson a = json.readValue(text(m), AnswerJson.class);
			if (a.answer() == null || a.answer().isBlank()) {
				throw new ChatAiException("빈 답");
			}
			return new Answer(a.answer(), a.product_codes() == null ? List.of() : a.product_codes());
		} catch (JacksonException e) {
			throw new ChatAiException("답의 모양이 다름");
		}
	}

	/** 고객 말 앞에 서버가 아는 것(앞에서 보여 준 상품, 보고 있는 상품)을 붙임. 같은 대화는 늘 같은 글이 되어야 캐시가 맞음 */
	private static MessageParam user(ChatTurn before, ChatTurn t) {
		StringBuilder sb = new StringBuilder();
		if (before != null && !before.shown().isEmpty()) {
			sb.append("<shown_products>\n");
			for (int i = 0; i < before.shown().size(); i++) {
				sb.append(i + 1).append(". ").append(before.shown().get(i).productCode()).append(' ').append(before.shown().get(i).productName()).append('\n');
			}
			sb.append("</shown_products>\n");
		}
		if (t.pageProduct() != null) {
			sb.append("<viewing_product>").append(t.pageProduct()).append("</viewing_product>\n");
		}
		return MessageParam.ofUser(UserMessageParam.builder().content(sb.append(t.question()).toString()).build());
	}

	// ---------------------------------------------------------------- AI에 알려 주는 기능과 답의 모양

	private static JsonValue type(String type, String description) {
		return JsonValue.from(Map.of("type", type, "description", description));
	}

	private static JsonValue codes(String description) {
		return JsonValue.from(Map.of("type", "array", "items", Map.of("type", "string"), "description", description));
	}

	private static final Tool SEARCH_TOOL = Tool.builder().name(ChatTools.SEARCH)
			.description("지금 판매 중이고 재고가 있는 상품을 찾는다. 준 조건을 모두 만족하는 상품만 최대 8개 나온다. 상품을 추천하기 전에 반드시 부른다. 결과가 없으면 조건을 줄여 다시 부른다.")
			.inputSchema(Tool.InputSchema.builder().properties(Tool.InputSchema.Properties.builder()
					.putAdditionalProperty("category", type("string", "카테고리 코드 (하위 카테고리 포함). 고객이 품목을 말했으면 keyword 대신 이것을 쓴다"))
					.putAdditionalProperty("gender", JsonValue.from(Map.of("type", "string", "enum", List.of("WOMEN", "MEN"), "description", "남녀공용 상품은 양쪽에 나온다")))
					.putAdditionalProperty("colors", codes("표준 색상 코드, 하나라도 맞으면 나온다"))
					.putAdditionalProperty("materials", codes("표준 소재 코드, 하나라도 맞으면 나온다"))
					.putAdditionalProperty("min_price", type("integer", "최소 판매가(원)"))
					.putAdditionalProperty("max_price", type("integer", "최대 판매가(원)"))
					.putAdditionalProperty("keyword", type("string", "상품 이름이나 브랜드 이름에 들어 있을 낱말. '하객룩' 같은 분위기 말은 넣지 않는다"))
					.putAdditionalProperty("sort", JsonValue.from(Map.of("type", "string", "enum", List.of("popular", "new", "low", "high", "review"),
							"description", "인기(기본)·신상품·낮은 가격·높은 가격·리뷰 많은 순")))
					.build()).build())
			.build();

	private static final Tool TASTE_TOOL = Tool.builder().name(ChatTools.TASTE)
			.description("좋아하는 스타일이 비슷한 다른 고객들이 많이 찜하거나 산 상품을 찾는다. '내 취향에 맞는', '나랑 취향 비슷한 사람들이 찾는' 같은 질문에 쓴다. 회원이면 저장해 둔 취향을 서버가 넣는다.")
			.inputSchema(Tool.InputSchema.builder().properties(Tool.InputSchema.Properties.builder()
					.putAdditionalProperty("styles", codes("고객이 말한 스타일 이름 (미니멀, 스트릿, 스포티, 캐주얼, 클래식, 페미닌). 말하지 않았으면 비운다"))
					.putAdditionalProperty("category", type("string", "카테고리 코드 (하위 카테고리 포함)"))
					.putAdditionalProperty("gender", JsonValue.from(Map.of("type", "string", "enum", List.of("WOMEN", "MEN"), "description", "남녀공용 상품은 양쪽에 나온다")))
					.putAdditionalProperty("min_price", type("integer", "최소 판매가(원)"))
					.putAdditionalProperty("max_price", type("integer", "최대 판매가(원)"))
					.build()).build())
			.build();

	private static final Tool DETAIL_TOOL = Tool.builder().name(ChatTools.DETAIL)
			.description("상품 하나의 옵션별 재고, 사이즈 실측(cm), 소재, 세탁, 배송비, 리뷰를 본다. 사이즈·소재·재고·배송비 질문에 답하기 전에 부른다.")
			.inputSchema(Tool.InputSchema.builder().properties(Tool.InputSchema.Properties.builder()
					.putAdditionalProperty("product_code", type("string", "상품 코드")).build())
					.required(List.of("product_code")).build())
			.build();

	private static final JsonOutputFormat PICK_FORMAT = JsonOutputFormat.builder().schema(JsonOutputFormat.Schema.builder()
			.putAdditionalProperty("type", JsonValue.from("object"))
			.putAdditionalProperty("properties", JsonValue.from(Map.of("picks", Map.of("type", "array", "items", Map.of(
					"type", "object",
					"properties", Map.of(
							"product_code", Map.of("type", "string", "description", "candidates에 있는 상품 코드"),
							"reason", Map.of("type", "string", "description", "고른 이유, 공백 포함 20자 안쪽")),
					"required", List.of("product_code", "reason"),
					"additionalProperties", false)))))
			.putAdditionalProperty("required", JsonValue.from(List.of("picks")))
			.putAdditionalProperty("additionalProperties", JsonValue.from(false))
			.build()).build();

	private static final JsonOutputFormat ANSWER_FORMAT = JsonOutputFormat.builder().schema(JsonOutputFormat.Schema.builder()
			.putAdditionalProperty("type", JsonValue.from("object"))
			.putAdditionalProperty("properties", JsonValue.from(Map.of(
					"answer", Map.of("type", "string", "description", "고객에게 보일 답"),
					"product_codes", Map.of("type", "array", "items", Map.of("type", "string"), "description", "답과 함께 카드로 보여 줄 상품 코드, 추천 순서대로 최대 4개. 없으면 빈 배열"))))
			.putAdditionalProperty("required", JsonValue.from(List.of("answer", "product_codes")))
			.putAdditionalProperty("additionalProperties", JsonValue.from(false))
			.build()).build();
}
