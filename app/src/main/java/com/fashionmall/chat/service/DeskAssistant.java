package com.fashionmall.chat.service;

import java.io.Serializable;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

import org.springframework.stereotype.Service;

import com.fashionmall.admin.service.AdminDeskService;
import com.fashionmall.admin.web.AdminPrincipal;
import com.fashionmall.chat.mapper.AssistMapper;

/**
 * 운영 비서 (운영자 페이지): 질문에 필요한 집계를 AI가 골라 조회하고 답한다. 조회만 있고 바꾸는 기능은 없다.
 * 기능마다 그 운영자의 권한을 다시 확인하고, 회원·주문을 알 수 있는 값은 조회하지 않는다. AI가 본 표는 답과 함께 화면에 그대로 보여 준다(숫자를 바로 대조할 수 있게).
 */
@Service
public class DeskAssistant {

	static final int HISTORY = 6;
	private static final int MAX_DAYS = 366;
	private static final int MAX_ROWS = 31;
	private static final int MAX_TABLES = 6;

	/** @param link 자세히 볼 운영자 페이지 주소 (없으면 null) */
	public record Table(String title, List<String> columns, List<List<String>> rows, String link) implements Serializable {
	}

	/** @param tables 답할 때 조회한 자료 */
	public record Turn(String question, String answer, List<Table> tables) implements Serializable {
	}

	record AnswerJson(String answer) {
	}

	private static final ChatAi.Job JOB = new ChatAi.Job("운영 비서", ChatPrompt.DESK,
			Map.of("answer", Map.of("type", "string", "description", "운영자에게 보일 답")));

	private static Map<String, Object> text(String description) {
		return Map.of("type", "string", "description", description);
	}

	private static Map<String, Object> pick(String description, String... values) {
		return Map.of("type", "string", "enum", List.of(values), "description", description);
	}

	private static final Map<String, Object> FROM = text("시작일 YYYY-MM-DD"), TO = text("끝일 YYYY-MM-DD (그날 포함)"),
			BRAND = text("브랜드 이름의 일부(영문 또는 한글). 전체면 넣지 않는다");

	private static final List<ChatAi.Skill> SKILLS = List.of(
			new ChatAi.Skill("todos", "지금 처리를 기다리는 일의 수(검수 대기, 오래된 취소 신청, 지급할 정산 등)", Map.of()),
			new ChatAi.Skill("visits", "방문자·페이지뷰·가입자·결제 완료 건수", Map.of("from", FROM, "to", TO, "by_day", Map.of("type", "boolean", "description", "날짜별로 볼지(31일까지). 기본은 합계"))),
			new ChatAi.Skill("sales", "결제한 날 기준 주문 수·판매 수량·판매 금액(할인 전 상품 금액, 나중에 취소·반품한 것도 포함)",
					Map.of("from", FROM, "to", TO, "group_by", pick("묶는 기준, 기본 BRAND", "BRAND", "CATEGORY", "PRODUCT", "DAY"), "brand", BRAND, "sort", pick("기본 AMOUNT", "AMOUNT", "QUANTITY"))),
			new ChatAi.Skill("compare_sales", "한 기간의 판매 합계를 바로 앞 같은 길이의 기간과 비교(차이와 증감률까지 계산해 줌). 매출이 늘었는지 줄었는지 물으면 이것을 쓴다", Map.of("from", FROM, "to", TO, "brand", BRAND)),
			new ChatAi.Skill("claims", "반품·교환·결제 뒤 취소의 신청 수. 브랜드·상품으로 묶으면 같은 기간 판매 수량도 나온다(그 기간에 판 것이 반품된 비율은 아님)",
					Map.of("from", FROM, "to", TO, "type", pick("반품 RETURN, 교환 EXCHANGE, 주문 취소 CANCEL. 기본 RETURN", "RETURN", "EXCHANGE", "CANCEL"),
							"group_by", pick("묶는 기준, 기본 BRAND", "BRAND", "PRODUCT", "REASON"), "brand", BRAND)),
			new ChatAi.Skill("low_stock", "지금 재고가 적은 판매 중 옵션과 재입고 알림을 기다리는 사람 수", Map.of("max_stock", Map.of("type", "integer", "description", "이 수량 이하, 기본 0(품절)"), "brand", BRAND)),
			new ChatAi.Skill("search_keywords", "고객이 많이 찾은 검색어(두 사람 이상 검색한 것만)", Map.of("from", FROM, "to", TO, "no_result_only", Map.of("type", "boolean", "description", "찾은 상품이 없던 검색어만"))),
			new ChatAi.Skill("feedback", "브랜드별 리뷰 수·평균 별점·3점 이하 리뷰 수·문의 수·답변 안 한 문의 수", Map.of("from", FROM, "to", TO)),
			new ChatAi.Skill("read_reviews", "공개된 리뷰의 글을 별점 낮은 순으로 최대 15개", Map.of("from", FROM, "to", TO, "max_rating", Map.of("type", "integer", "description", "이 별점 이하, 기본 3"), "brand", BRAND)),
			new ChatAi.Skill("settlements", "한 달의 입점사별 정산 상태와 금액", Map.of("month", text("정산 월 YYYY-MM"))));

	private final ChatService chat;
	private final AssistMapper mapper;
	private final AdminDeskService desk;
	private final Clock clock;

	public DeskAssistant(ChatService chat, AssistMapper mapper, AdminDeskService desk, Clock clock) {
		this.chat = chat;
		this.mapper = mapper;
		this.desk = desk;
		this.clock = clock;
	}

	public boolean enabled() {
		return chat.enabled();
	}

	public boolean demo() {
		return chat.demo();
	}

	/** @throws ChatAiException 답을 만들지 못함 */
	public Turn ask(AdminPrincipal me, List<Turn> history, String question) {
		if (chat.ai() == null) {
			throw new ChatAiException("꺼져 있음");
		}
		LocalDate today = LocalDate.now(clock);
		String q = ChatService.maskPersonal(question);
		Lookup look = new Lookup(me, today);
		String answer;
		if (chat.demo()) {
			look.run(q.matches("(?s).*(반품|교환|취소).*") ? "claims" : q.contains("재고") || q.contains("품절") ? "low_stock" : q.contains("검색") ? "search_keywords"
					: q.contains("매출") || q.contains("판매") ? "sales" : "todos", Map.of());
			answer = "연습용 응답입니다. 질문과 가까운 자료를 아래에 찾아 두었습니다.";
		} else {
			List<ChatAi.Said> said = history.subList(Math.max(0, history.size() - HISTORY), history.size()).stream().map(t -> new ChatAi.Said(t.question(), t.answer())).toList();
			AnswerJson a = chat.ai().work(JOB, said, "<today>" + today + " " + today.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.KOREAN) + "</today>\n" + lookedUp(history) + q, SKILLS, look::run, AnswerJson.class);
			answer = DraftService.plain(a.answer(), 2000);
			if (answer.isEmpty()) {
				throw new ChatAiException("빈 답");
			}
		}
		// 기간을 넓혀 다시 찾았으면 비어 있던 표는 뺌
		List<Table> found = look.tables.values().stream().filter(t -> !t.rows().isEmpty()).toList();
		return new Turn(q, answer, found.isEmpty() ? List.copyOf(look.tables.values()) : found);
	}

	/** 바로 앞 답에서 조회한 표: "그 브랜드는?" 같은 이어지는 질문을 알아듣게 */
	private static String lookedUp(List<Turn> history) {
		if (history.isEmpty() || history.get(history.size() - 1).tables().isEmpty()) {
			return "";
		}
		StringBuilder sb = new StringBuilder("<previous_tables>\n");
		for (Table t : history.get(history.size() - 1).tables()) {
			sb.append(t.title()).append('\n').append(String.join(" | ", t.columns())).append('\n');
			t.rows().stream().limit(10).forEach(r -> sb.append(String.join(" | ", r)).append('\n'));
			sb.append(t.rows().isEmpty() ? "(자료 없음)\n\n" : "\n");
		}
		return sb.append("</previous_tables>\n").toString();
	}

	/** 질문 하나 동안의 조회 */
	private final class Lookup {

		private final AdminPrincipal me;
		private final LocalDate today;
		private final Map<String, Table> tables = new LinkedHashMap<>(); // 같은 것을 다시 조회하면 한 번만 보여 줌

		Lookup(AdminPrincipal me, LocalDate today) {
			this.me = me;
			this.today = today;
		}

		Map<String, Object> run(String name, Map<?, ?> in) {
			return switch (name) {
				case "todos" -> show("처리할 일", null, () -> desk.dashboard(me).todos().stream().map(t -> {
					LinkedHashMap<String, Object> r = new LinkedHashMap<>();
					r.put("할 일", t.label());
					r.put("수", t.count());
					return r;
				}).toList());
				case "visits" -> period(null, in, (from, to) -> {
					boolean byDay = Boolean.TRUE.equals(in.get("by_day"));
					if (byDay && from.plusDays(MAX_ROWS - 1).isBefore(to)) {
						return Map.of("error", "날짜별은 " + MAX_ROWS + "일까지만 볼 수 있음");
					}
					return show("방문·가입·결제 " + from + " ~ " + to, "/admin", () -> mapper.visits(from, to, byDay));
				});
				case "sales" -> period("ORDER_MANAGE", in, (from, to) -> {
					String g = one(in, "group_by", "BRAND", Set.of("CATEGORY", "PRODUCT", "DAY"));
					Map<String, Object> found = show(Map.of("BRAND", "브랜드별", "CATEGORY", "카테고리별", "PRODUCT", "상품별", "DAY", "날짜별").get(g) + " 판매 " + from + " ~ " + to + suffix(in), "/admin/orders",
							() -> mapper.sales(from, to, g, brand(in), "QUANTITY".equals(in.get("sort")), "DAY".equals(g) ? MAX_ROWS : 15));
					Map<String, Object> out = new LinkedHashMap<>(found);
					out.put("total", mapper.salesTotal(from, to, brand(in))); // 표는 앞의 몇 줄이라 합계는 따로
					return out;
				});
				case "compare_sales" -> period("ORDER_MANAGE", in, (from, to) -> {
					long days = ChronoUnit.DAYS.between(from, to) + 1;
					return show("판매 비교 " + from + " ~ " + to + suffix(in), "/admin/orders", () -> compare(
							mapper.salesTotal(from.minusDays(days), from.minusDays(1), brand(in)), mapper.salesTotal(from, to, brand(in)),
							from.minusDays(days) + " ~ " + from.minusDays(1), from + " ~ " + to));
				});
				case "claims" -> period("ORDER_MANAGE", in, (from, to) -> {
					String type = one(in, "type", "RETURN", Set.of("EXCHANGE", "CANCEL"));
					String g = one(in, "group_by", "BRAND", Set.of("PRODUCT", "REASON"));
					String title = Map.of("BRAND", "브랜드별 ", "PRODUCT", "상품별 ", "REASON", "사유별 ").get(g) + Map.of("RETURN", "반품", "EXCHANGE", "교환", "CANCEL", "주문 취소").get(type)
							+ " 신청 " + from + " ~ " + to + suffix(in);
					return "CANCEL".equals(type) ? show(title, "/admin/cancels", () -> mapper.cancels(from, to, g, brand(in), 15))
							: show(title, "/admin/claims?type=" + type, () -> mapper.claims(from, to, type, g, brand(in), 15));
				});
				case "low_stock" -> {
					int max = number(in, "max_stock", 0, 0, 1000);
					yield denied("PRODUCT_INSPECT") ? DENIED : show((max == 0 ? "품절 옵션" : "재고 " + max + "개 이하 옵션") + suffix(in), null, () -> mapper.lowStocks(max, brand(in), 20));
				}
				case "search_keywords" -> period(null, in, (from, to) -> {
					boolean none = Boolean.TRUE.equals(in.get("no_result_only"));
					return show((none ? "결과가 없던 검색어 " : "많이 찾은 검색어 ") + from + " ~ " + to, null, () -> {
						List<LinkedHashMap<String, Object>> rows = mapper.keywords(from, to, none, 20);
						rows.forEach(r -> r.computeIfPresent("검색어", (k, v) -> DraftService.clean(v.toString(), 50)));
						return rows;
					});
				});
				case "feedback" -> period("REVIEW_HIDE", in, (from, to) -> show("브랜드별 리뷰·문의 " + from + " ~ " + to, "/admin/reviews", () -> mapper.feedback(from, to, 20)));
				case "read_reviews" -> period("REVIEW_HIDE", in, (from, to) -> {
					int max = number(in, "max_rating", 3, 1, 5);
					return show("별점 " + max + "점 이하 리뷰 " + from + " ~ " + to + suffix(in), "/admin/reviews", () -> {
						List<LinkedHashMap<String, Object>> rows = mapper.reviews(from, to, max, brand(in), 15);
						rows.forEach(r -> r.computeIfPresent("내용", (k, v) -> DraftService.clean(v.toString(), 200)));
						return rows;
					});
				});
				case "settlements" -> {
					String ym = in.get("month") instanceof String s ? s.replace("-", "") : "";
					yield denied("SETTLEMENT_MANAGE") ? DENIED : !ym.matches("20\\d{2}(0[1-9]|1[0-2])") ? Map.of("error", "month는 YYYY-MM")
							: show(ym.substring(0, 4) + "년 " + Integer.parseInt(ym.substring(4)) + "월 정산", "/admin/settlements?ym=" + ym, () -> mapper.settlements(ym));
				}
				default -> Map.of("error", "없는 기능: " + name);
			};
		}

		private interface Between {
			Map<String, Object> run(LocalDate from, LocalDate to);
		}

		private boolean denied(String permission) {
			return permission != null && !me.can(permission);
		}

		private Map<String, Object> period(String permission, Map<?, ?> in, Between work) {
			if (denied(permission)) {
				return DENIED;
			}
			try {
				LocalDate to = in.get("to") instanceof String s && !s.isBlank() ? LocalDate.parse(s.strip()) : today;
				LocalDate from = in.get("from") instanceof String s && !s.isBlank() ? LocalDate.parse(s.strip()) : to.minusDays(29);
				if (from.isAfter(to) || from.plusDays(MAX_DAYS).isBefore(to)) {
					return Map.of("error", "from은 to보다 앞이고 기간은 " + MAX_DAYS + "일까지");
				}
				return work.run(from, to);
			} catch (DateTimeException e) {
				return Map.of("error", "날짜는 YYYY-MM-DD");
			}
		}

		private Map<String, Object> show(String title, String link, Supplier<? extends List<? extends Map<String, Object>>> find) {
			List<? extends Map<String, Object>> rows = find.get();
			Set<String> columns = new LinkedHashSet<>();
			rows.forEach(r -> columns.addAll(r.keySet()));
			if (tables.size() < MAX_TABLES || tables.containsKey(title)) {
				List<List<String>> cells = new ArrayList<>();
				rows.forEach(r -> cells.add(columns.stream().map(c -> cell(r.get(c))).toList()));
				tables.put(title, new Table(title, List.copyOf(columns), cells, link));
			}
			return rows.isEmpty() ? Map.of("title", title, "rows", rows, "note", "조건에 맞는 자료가 없음") : Map.of("title", title, "rows", rows);
		}
	}

	private static List<Map<String, Object>> compare(Map<String, Object> before, Map<String, Object> now, String beforeLabel, String nowLabel) {
		List<Map<String, Object>> rows = new ArrayList<>();
		now.forEach((name, v) -> {
			long a = ((Number) before.get(name)).longValue(), b = ((Number) v).longValue();
			Map<String, Object> r = new LinkedHashMap<>();
			r.put("구분", name);
			r.put(beforeLabel, a);
			r.put(nowLabel, b);
			r.put("차이", b - a);
			r.put("증감률", a == 0 ? "-" : String.format("%+.1f%%", (b - a) * 100.0 / a));
			rows.add(r);
		});
		return rows;
	}

	private static final Map<String, Object> DENIED = Map.of("error", "이 운영자는 이 자료를 볼 권한이 없음");

	private static String cell(Object v) {
		return v == null ? "-" : v instanceof Number n && !(v instanceof java.math.BigDecimal d && d.scale() > 0) ? String.format("%,d", n.longValue()) : v.toString();
	}

	private static String brand(Map<?, ?> in) {
		return in.get("brand") instanceof String s && !s.isBlank() ? s.strip() : null;
	}

	private static String suffix(Map<?, ?> in) {
		return brand(in) == null ? "" : " · " + DraftService.plain(brand(in), 30);
	}

	private static String one(Map<?, ?> in, String key, String basic, Set<String> others) {
		return in.get(key) instanceof String s && others.contains(s) ? s : basic;
	}

	private static int number(Map<?, ?> in, String key, int basic, int min, int max) {
		return in.get(key) instanceof Number n ? Math.min(max, Math.max(min, n.intValue())) : basic;
	}
}
