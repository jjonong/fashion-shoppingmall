package com.fashionmall.chat.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.fashionmall.common.security.RateLimiter;
import com.fashionmall.community.service.ReviewService;
import com.fashionmall.member.domain.Style;
import com.fashionmall.member.service.MemberRules;
import com.fashionmall.product.dto.ProductCard;
import com.fashionmall.product.dto.ProductSearch;
import com.fashionmall.product.mapper.ProductMapper;
import com.fashionmall.product.service.ProductService;

/**
 * 취향 추천: 고른 스타일이 겹치는 회원들의 찜과 구매를 AI가 직접 조회해 가며 고른다. AI에는 스타일 이름과 묶어서 센 숫자만 보내고 회원은 보내지 않는다.
 * 찾은 회원 수·이름·가격은 DB 값. AI가 꺼졌거나 실패하면 많이 찾은 순서대로 보여 준다.
 */
@Service
public class TasteService {

	private static final Logger log = LoggerFactory.getLogger(TasteService.class);

	public static final int PICKS = 8;
	private static final int MIN_PICKS = 4;
	private static final Duration CACHE_TIME = Duration.ofHours(6);
	private static final int CACHE_SIZE = 500;

	/** @param reason AI가 붙인 이유 (없으면 null) */
	public record Item(ProductCard product, long people, String reason) {
	}

	/** @param message AI의 한마디 (없으면 null) */
	public record Result(boolean ai, String message, List<Item> items) {
	}

	record PickJson(String code, String reason) {
	}

	record AnswerJson(String message, List<PickJson> picks) {
	}

	private record Cached(AnswerJson answer, Instant until) {
	}

	private static final Map<String, Object> TEXT = Map.of("type", "string");
	private static final ChatAi.Job JOB = new ChatAi.Job("취향 추천", ChatPrompt.TASTE, Map.of("message", TEXT, "picks", RelatedService.PICK_LIST));

	private final TasteFinder finder;
	private final ChatService chat;
	private final ProductService productService;
	private final ReviewService reviewService;
	private final ProductMapper productMapper;
	private final RateLimiter limiter;
	private final Clock clock;
	private final Map<String, Cached> cache = new LinkedHashMap<>(64, 0.75f, true) {
		private static final long serialVersionUID = 1L;

		@Override
		protected boolean removeEldestEntry(Map.Entry<String, Cached> eldest) {
			return size() > CACHE_SIZE;
		}
	};

	public TasteService(TasteFinder finder, ChatService chat, ProductService productService, ReviewService reviewService, ProductMapper productMapper,
			RateLimiter limiter, Clock clock) {
		this.finder = finder;
		this.chat = chat;
		this.productService = productService;
		this.reviewService = reviewService;
		this.productMapper = productMapper;
		this.limiter = limiter;
		this.clock = clock;
	}

	/** 고를 수 있는 스타일만 (최대 3개) */
	public List<Style> known(List<String> codes) {
		return codes == null ? List.of() : finder.styles().stream().filter(s -> codes.contains(s.getStyleCode())).limit(MemberRules.MAX_STYLES).toList();
	}

	/**
	 * @param gender   WOMEN / MEN / null
	 * @param request  더 바라는 점 (없으면 null)
	 * @param memberId 로그인 회원 (이미 찜하거나 산 상품은 뺌, 비회원이면 null)
	 * @param who      하루 횟수를 셀 대상. AI에는 보내지 않음
	 */
	public Result recommend(List<Style> styles, String gender, String request, String memberId, String who) {
		List<String> codes = styles.stream().map(Style::getStyleCode).toList();
		List<TasteFinder.Found> popular = finder.find(codes, memberId, where(gender), PICKS);
		if (popular.isEmpty() || chat.ai() == null || chat.demo()) {
			return byRule(popular);
		}
		String wish = request == null || request.isBlank() ? null : ChatService.maskPersonal(request.strip());
		String key = String.join(",", codes) + "|" + gender + "|" + (memberId == null ? "" : memberId);
		AnswerJson a = wish == null ? cached(key) : null;
		if (a == null) {
			a = ask(styles, codes, gender, wish, memberId, who);
			if (a != null && wish == null) {
				synchronized (cache) {
					cache.put(key, new Cached(a, clock.instant().plus(CACHE_TIME)));
				}
			}
		}
		if (a == null) {
			return byRule(popular);
		}
		Result r = view(a, codes, gender, memberId);
		// 바라는 점이 있으면 맞는 상품이 적거나 없다는 답도 그대로 보여 줌
		return wish == null && r.items().size() < Math.min(MIN_PICKS, popular.size()) ? byRule(popular) : r;
	}

	private AnswerJson cached(String key) {
		synchronized (cache) {
			Cached c = cache.get(key);
			return c == null || c.until().isBefore(clock.instant()) ? null : c.answer();
		}
	}

	private AnswerJson ask(List<Style> styles, List<String> codes, String gender, String wish, String memberId, String who) {
		if (limiter.acquire("taste-day", who) > 0 || limiter.acquire("taste-total", "all") > 0) {
			return null;
		}
		ChatCatalog catalog = ChatCatalog.of(productMapper.findCategories(), productMapper.findStdColors(), productMapper.findStdMaterials());
		// 체형 리뷰는 쓰지 않으므로 회원은 넘기지 않음. 이미 찾은 상품을 빼는 것은 서버가 조회할 때
		ChatTools tools = new ChatTools(productService, reviewService, catalog, null, null);
		Set<String> seen = new LinkedHashSet<>();
		String input = "<styles>" + String.join(", ", styles.stream().map(Style::getStyleName).toList()) + "</styles>\n"
				+ (gender == null ? "" : "<gender>" + gender + "</gender>\n")
				+ (wish == null ? "" : "<request>" + wish + "</request>\n")
				+ "<category_codes>\n" + ChatCatalog.lines(catalog.categories(), "\n") + "\n</category_codes>\n취향이 비슷한 고객이 많이 찾는 상품을 골라 줘.";
		try {
			AnswerJson a = chat.ai().work(JOB, List.of(), input, SKILLS, (name, in) -> switch (name) {
				case "taste_trends" -> finder.trends(codes, memberId);
				case "taste_products" -> products(in, catalog, codes, gender, memberId, seen);
				case ChatTools.DETAIL -> tools.run(ChatTools.DETAIL, in);
				default -> Map.of("error", "없는 기능: " + name);
			}, AnswerJson.class);
			// 이번에 조회한 상품만 (지어낸 코드와 두 번 고른 것은 버림)
			List<PickJson> picks = (a.picks() == null ? List.<PickJson>of() : a.picks()).stream().filter(p -> seen.remove(p.code())).limit(PICKS)
					.map(p -> new PickJson(p.code(), RecentPickService.reason(p.reason()))).toList();
			return new AnswerJson(message(a.message()), picks);
		} catch (ChatAiException e) {
			log.warn("취향 추천: AI가 고르지 못해 많이 찾은 순으로 보여 줌 ({})", e.getMessage());
			return null;
		}
	}

	private Map<String, Object> products(Map<?, ?> in, ChatCatalog catalog, List<String> codes, String gender, String memberId, Set<String> seen) {
		ProductSearch where = where(gender);
		String error = ChatTools.fill(where, in, catalog);
		if (error != null) {
			return Map.of("error", error);
		}
		where.setGender(gender); // 고객이 고른 성별이 먼저
		List<Map<String, Object>> rows = rows(finder.find(codes, memberId, where, 16), seen);
		return rows.isEmpty() ? Map.of("products", rows, "note", "이 조건으로 취향이 비슷한 고객이 찾은 상품이 없음. 조건을 줄여 다시 조회할 것") : Map.of("products", rows);
	}

	/** AI에 보내는 상품 줄. 쇼핑 도우미도 같이 씀 */
	static List<Map<String, Object>> rows(List<TasteFinder.Found> found, Set<String> seen) {
		List<Map<String, Object>> rows = new ArrayList<>();
		for (TasteFinder.Found f : found) {
			ProductCard p = f.product();
			seen.add(p.getProductCode());
			Map<String, Object> m = new LinkedHashMap<>();
			m.put("product_code", p.getProductCode());
			m.put("brand", p.getBrandNameEn());
			m.put("name", p.getProductName());
			m.put("price", p.getSalePrice());
			m.put("people_with_same_taste", f.people());
			if (p.getReviewCount() > 0) {
				m.put("rating", p.getRatingAvg());
			}
			rows.add(m);
		}
		return rows;
	}

	/** 저장해 둔 답이라도 이름·가격·찾은 회원 수는 지금 값으로, 품절되거나 그 사이 찜한 상품은 뺌 */
	private Result view(AnswerJson a, List<String> codes, String gender, String memberId) {
		Map<String, TasteFinder.Found> now = new HashMap<>();
		finder.find(codes, memberId, where(gender), Integer.MAX_VALUE).forEach(f -> now.put(f.product().getProductCode(), f));
		return new Result(true, a.message(), a.picks().stream().filter(p -> now.containsKey(p.code()))
				.map(p -> new Item(now.get(p.code()).product(), now.get(p.code()).people(), p.reason())).toList());
	}

	private static Result byRule(List<TasteFinder.Found> popular) {
		return new Result(false, null, popular.stream().map(f -> new Item(f.product(), f.people(), null)).toList());
	}

	/** 사람 수나 비율을 말한 글은 보이지 않음: 숫자는 상품마다 DB 값으로 보여 주므로 */
	private static String message(String s) {
		String t = s == null ? "" : s.replaceAll("[*\\r\\n]+", " ").replaceAll(" ?\\p{IsHan}+", "").strip();
		return t.isEmpty() || t.length() > 200 || t.matches(".*\\d\\s*(명|%|퍼센트).*") ? null : t;
	}

	private static ProductSearch where(String gender) {
		ProductSearch c = new ProductSearch();
		c.setGender(gender);
		return c;
	}

	private static final List<ChatAi.Skill> SKILLS = List.of(
			new ChatAi.Skill("taste_trends", "취향이 비슷한 고객들이 많이 찾는 상품 종류·브랜드·컬러와 찾은 고객 수", Map.of()),
			new ChatAi.Skill("taste_products", "취향이 비슷한 고객들이 찜하거나 산 상품을 많이 찾은 순으로 최대 16개. 지금 살 수 있는 상품만 나온다. 조건을 비우면 전체", Map.of(
					"category", Map.of("type", "string", "description", "카테고리 코드 (하위 포함)"),
					"min_price", Map.of("type", "integer", "description", "최소 판매가(원)"),
					"max_price", Map.of("type", "integer", "description", "최대 판매가(원)"),
					"keyword", Map.of("type", "string", "description", "상품 이름에 들어 있을 낱말"))),
			new ChatAi.Skill(ChatTools.DETAIL, "상품 하나의 소재·옵션·설명·리뷰. 바라는 점에 맞는지 확인할 때만", Map.of(
					"product_code", Map.of("type", "string", "description", "상품 코드"))));
}
