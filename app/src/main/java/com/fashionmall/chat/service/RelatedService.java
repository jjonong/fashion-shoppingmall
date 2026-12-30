package com.fashionmall.chat.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.fashionmall.chat.mapper.TasteMapper;
import com.fashionmall.common.security.RateLimiter;
import com.fashionmall.product.domain.Product;
import com.fashionmall.product.domain.ProductCategory;
import com.fashionmall.product.dto.ProductCard;
import com.fashionmall.product.dto.ProductSearch;
import com.fashionmall.product.mapper.ProductMapper;
import com.fashionmall.product.service.ProductService;

import tools.jackson.databind.json.JsonMapper;

/**
 * 상품 상세의 연관 상품: 비슷한 상품 + 함께 코디할 상품. 서버가 재고 있는 후보를 뽑고(같은 종류 / 이 상품을 찾은 회원이 함께 찾은 상품·다른 종류의 인기 상품)
 * AI는 그 안에서 고르고 이유만 붙인다. 상품마다 하루 한 번만 고르고 모두에게 같은 것을 보여 준다(서버 메모리). AI가 꺼졌거나 실패하면 규칙으로 고른다.
 */
@Service
public class RelatedService {

	private static final Logger log = LoggerFactory.getLogger(RelatedService.class);

	public static final int SHOW = 4;
	/** 더 골라 둠: 그 사이 품절된 것을 뺄 수 있게 */
	private static final int KEEP = 5;
	private static final int SIMILAR = 12;
	private static final int TOGETHER = 8;
	private static final int PER_KIND = 2;
	private static final Duration CACHE_TIME = Duration.ofHours(24);
	private static final Duration RETRY = Duration.ofMinutes(10);
	private static final int CACHE_SIZE = 1000;

	public record Pick(ProductCard product, String reason) {
	}

	/** @param similar 비슷한 상품, match 함께 코디할 상품 */
	public record Related(boolean ai, List<Pick> similar, List<Pick> match) {
	}

	record PickJson(String code, String reason) {
	}

	record AnswerJson(List<PickJson> similar, List<PickJson> match) {
	}

	private record Cached(boolean ai, AnswerJson answer, Instant until) {
	}

	/** 고른 상품 목록의 모양 (취향 추천도 같이 씀) */
	static final Map<String, Object> PICK_LIST = Map.of("type", "array", "items", Map.of("type", "object",
			"properties", Map.of("code", Map.of("type", "string", "description", "조회한 상품의 상품 코드"),
					"reason", Map.of("type", "string", "description", "고른 이유, 공백 포함 20자 안쪽")),
			"required", List.of("code", "reason"), "additionalProperties", false));
	private static final ChatAi.Job JOB = new ChatAi.Job("연관 상품", ChatPrompt.RELATED, Map.of("similar", PICK_LIST, "match", PICK_LIST), true);

	private final ProductService productService;
	private final ProductMapper productMapper;
	private final TasteMapper tasteMapper;
	private final ChatService chat;
	private final RateLimiter limiter;
	private final JsonMapper json;
	private final Clock clock;
	private final Set<String> making = ConcurrentHashMap.newKeySet();
	private final Map<String, Cached> cache = new LinkedHashMap<>(64, 0.75f, true) {
		private static final long serialVersionUID = 1L;

		@Override
		protected boolean removeEldestEntry(Map.Entry<String, Cached> eldest) {
			return size() > CACHE_SIZE;
		}
	};

	public RelatedService(ProductService productService, ProductMapper productMapper, TasteMapper tasteMapper, ChatService chat, RateLimiter limiter,
			JsonMapper json, Clock clock) {
		this.productService = productService;
		this.productMapper = productMapper;
		this.tasteMapper = tasteMapper;
		this.chat = chat;
		this.limiter = limiter;
		this.json = json;
		this.clock = clock;
	}

	/** @param memberId 찜 표시용 (AI에는 보내지 않음) */
	public Related related(String productCode, String memberId) {
		Product product = productMapper.findVisibleProduct(productCode, LocalDateTime.now(clock));
		if (product == null) {
			return new Related(false, List.of(), List.of());
		}
		Cached c;
		synchronized (cache) {
			c = cache.get(productCode);
		}
		if (c == null || c.until().isBefore(clock.instant())) {
			c = make(product);
		}
		return new Related(c.ai(), view(c.answer().similar(), memberId), view(c.answer().match(), memberId));
	}

	private Cached make(Product product) {
		String code = product.getProductCode();
		List<ChatAi.Item> similar = new ArrayList<>(), match = new ArrayList<>();
		candidates(product, similar, match);
		Cached rule = new Cached(false, new AnswerJson(plain(similar), plain(spread(match, ChatAi.Item::category))), clock.instant().plus(RETRY));
		if (chat.ai() == null || chat.demo() || similar.size() + match.size() < SHOW || !making.add(code)) {
			return rule; // 다른 사람이 같은 상품을 고르는 중이면 이번에는 규칙으로
		}
		try {
			AnswerJson a = limiter.acquire("related-total", "all") > 0 ? null : ask(product, similar, match);
			Cached made = a == null ? rule : new Cached(true, a, clock.instant().plus(CACHE_TIME));
			synchronized (cache) {
				cache.put(code, made);
			}
			return made;
		} finally {
			making.remove(code);
		}
	}

	private AnswerJson ask(Product product, List<ChatAi.Item> similar, List<ChatAi.Item> match) {
		Map<String, Object> self = new LinkedHashMap<>();
		self.put("name", product.getProductName());
		self.put("category", paths().get(product.getCategoryCode()));
		self.put("gender", product.getGender());
		self.put("price", product.getSalePrice());
		self.put("colors", productMapper.findColors(product.getProductCode()).stream().map(c -> c.getBrandColorName()).toList());
		String input = "<product>" + json.writeValueAsString(self) + "</product>\n<similar_candidates>" + json.writeValueAsString(rows(similar))
				+ "</similar_candidates>\n<match_candidates>" + json.writeValueAsString(rows(match)) + "</match_candidates>\n각각 " + KEEP + "개까지 골라 줘.";
		try {
			AnswerJson a = chat.ai().write(JOB, input, AnswerJson.class);
			AnswerJson out = new AnswerJson(allowed(a.similar(), similar), spread(allowed(a.match(), match), kinds(match)));
			boolean enough = out.similar().size() >= Math.min(SHOW, similar.size()) && out.match().size() >= Math.min(SHOW, match.size());
			return enough ? out : null;
		} catch (ChatAiException e) {
			log.warn("연관 상품: AI가 고르지 못해 규칙으로 고름 ({})", e.getMessage());
			return null;
		}
	}

	/** 후보에 없는 코드와 두 번 고른 상품은 버림 */
	private static List<PickJson> allowed(List<PickJson> picks, List<ChatAi.Item> candidates) {
		Set<String> codes = candidates.stream().map(ChatAi.Item::productCode).collect(Collectors.toCollection(HashSet::new));
		return (picks == null ? List.<PickJson>of() : picks).stream().filter(p -> codes.remove(p.code())).limit(KEEP)
				.map(p -> new PickJson(p.code(), RecentPickService.reason(p.reason()))).toList();
	}

	private static List<Map<String, Object>> rows(List<ChatAi.Item> items) {
		return items.stream().map(i -> {
			Map<String, Object> m = new LinkedHashMap<>();
			m.put("code", i.productCode());
			m.put("brand", i.brand());
			m.put("name", i.name());
			m.put("category", i.category());
			m.put("price", i.price());
			if (i.similar()) {
				m.put("wanted_together", true);
			}
			return m;
		}).toList();
	}

	private static List<PickJson> plain(List<ChatAi.Item> items) {
		return items.stream().limit(KEEP).map(i -> new PickJson(i.productCode(), null)).toList();
	}

	private static Function<PickJson, String> kinds(List<ChatAi.Item> items) {
		Map<String, String> m = new HashMap<>();
		items.forEach(i -> m.put(i.productCode(), i.category()));
		return p -> m.get(p.code());
	}

	/** 함께 코디할 상품은 종류가 겹치지 않는 것이 앞, 겹치는 것은 뒤 */
	private static <T> List<T> spread(List<T> items, Function<T, String> kind) {
		Set<String> kinds = new HashSet<>();
		List<T> first = new ArrayList<>(), rest = new ArrayList<>();
		items.forEach(i -> (kinds.add(String.valueOf(kind.apply(i))) ? first : rest).add(i));
		first.addAll(rest);
		return first;
	}

	/** 지금 살 수 있는 것만 지금 값으로 */
	private List<Pick> view(List<PickJson> picks, String memberId) {
		Map<String, String> reasons = new HashMap<>();
		picks.forEach(p -> reasons.put(p.code(), p.reason()));
		return chat.cards(picks.stream().map(PickJson::code).toList(), memberId).stream().filter(c -> productService.inStock(c.getProductCode()))
				.limit(SHOW).map(c -> new Pick(c, reasons.get(c.getProductCode()))).toList();
	}

	// ---------------------------------------------------------------- 후보

	/** match의 similar 표시는 '이 상품을 찾은 회원이 함께 찾음' */
	private void candidates(Product product, List<ChatAi.Item> similar, List<ChatAi.Item> match) {
		Map<String, ProductCategory> tree = productMapper.findCategories().stream()
				.collect(Collectors.toMap(ProductCategory::getCategoryCode, c -> c, (a, b) -> a, LinkedHashMap::new));
		Map<String, String> paths = paths();
		String gender = "UNISEX".equals(product.getGender()) ? null : product.getGender();
		String leaf = product.getCategoryCode();
		ProductCategory at = tree.get(leaf);
		while (at.getDepth() > 2) {
			at = tree.get(at.getParentCode());
		}
		String middle = at.getCategoryCode();
		Set<String> used = new HashSet<>(Set.of(product.getProductCode()));

		// 비슷한 상품: 같은 말단 카테고리 먼저, 모자라면 같은 중분류
		add(similar, used, search(leaf, gender, List.of()), paths.get(leaf), SIMILAR, false);
		add(similar, used, search(middle, gender, List.of()), paths.get(middle), SIMILAR - similar.size(), false);

		// 함께 코디: 이 상품을 찾은 회원이 함께 찾은 다른 종류 → 종류마다 인기 상품
		List<String> together = tasteMapper.findTogether(product.getProductCode(), TasteFinder.MIN_PEOPLE, 50).stream().map(TasteMapper.Wanted::productCode).toList();
		List<String> kinds = tree.values().stream().filter(c -> c.getDepth() == 2 && !c.getCategoryCode().equals(middle)).map(ProductCategory::getCategoryCode).toList();
		if (!together.isEmpty()) {
			for (String kind : kinds) {
				add(match, used, search(kind, gender, together), paths.get(kind), Math.min(PER_KIND, TOGETHER - match.size()), true);
			}
		}
		for (String kind : kinds) {
			add(match, used, search(kind, gender, List.of()), paths.get(kind), PER_KIND, false);
		}
	}

	private static ProductSearch search(String category, String gender, List<String> codes) {
		ProductSearch c = new ProductSearch();
		c.setCategory(category);
		c.setGender(gender);
		c.setCodes(codes);
		c.setSort("popular");
		return c;
	}

	private void add(List<ChatAi.Item> out, Set<String> used, ProductSearch where, String label, int max, boolean together) {
		if (max <= 0) {
			return;
		}
		where.setSize(max * 3 + 5);
		int n = 0;
		for (ProductCard p : productService.cards(where, null)) {
			if (n == max) {
				break;
			}
			if (!used.contains(p.getProductCode()) && productService.inStock(p.getProductCode())) {
				used.add(p.getProductCode());
				out.add(new ChatAi.Item(p.getProductCode(), p.getBrandNameEn(), p.getProductName(), label, p.getSalePrice(), together));
				n++;
			}
		}
	}

	private Map<String, String> paths() {
		return ChatCatalog.of(productMapper.findCategories(), List.of(), List.of()).categories();
	}
}
