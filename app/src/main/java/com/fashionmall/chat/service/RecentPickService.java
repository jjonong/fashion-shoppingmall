package com.fashionmall.chat.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.fashionmall.common.security.RateLimiter;
import com.fashionmall.product.domain.Product;
import com.fashionmall.product.domain.ProductCategory;
import com.fashionmall.product.dto.ProductCard;
import com.fashionmall.product.dto.ProductSearch;
import com.fashionmall.product.mapper.ProductMapper;
import com.fashionmall.product.service.ProductService;

/**
 * 최근 본 상품으로 추천 (목록 화면 오른쪽 리모컨). 서버가 재고 있는 후보(비슷한 상품 + 다른 품목)를 뽑고 AI는 그 안에서 고르고 이유만 붙인다.
 * AI에는 상품 정보만 보낸다(누가 봤는지는 보내지 않음). AI가 꺼졌거나 실패하거나 하루 횟수를 넘으면 후보에서 규칙대로 골라 보여 준다.
 */
@Service
public class RecentPickService {

	private static final Logger log = LoggerFactory.getLogger(RecentPickService.class);

	public static final int PICKS = 3;
	/** 추천에 쓰는 최근 상품 수 */
	static final int SOURCES = 5;
	private static final int SIMILAR = 12;
	private static final int PER_ROOT = 4;
	private static final int MAX_REASON = 30;
	private static final int CACHE_SIZE = 500;
	private static final Duration CACHE_TIME = Duration.ofHours(6);

	/** @param reason AI가 붙인 이유 (없으면 null) */
	public record Pick(ProductCard product, String reason) {
	}

	/** @param ai AI가 고른 추천인지 */
	public record Picks(boolean ai, List<Pick> items) {
	}

	private record Cached(List<ChatAi.Pick> picks, Instant until) {
	}

	private final ProductService productService;
	private final ProductMapper productMapper;
	private final ChatService chatService;
	private final RateLimiter limiter;
	private final Clock clock;
	/** 같은 상품들을 본 사람에게는 고른 것을 다시 씀 (AI 요금). 오래 안 쓴 것부터 지움 */
	private final Map<String, Cached> cache = new LinkedHashMap<>(64, 0.75f, true) {
		private static final long serialVersionUID = 1L;

		@Override
		protected boolean removeEldestEntry(Map.Entry<String, Cached> eldest) {
			return size() > CACHE_SIZE;
		}
	};

	public RecentPickService(ProductService productService, ProductMapper productMapper, ChatService chatService, RateLimiter limiter, Clock clock) {
		this.productService = productService;
		this.productMapper = productMapper;
		this.chatService = chatService;
		this.limiter = limiter;
		this.clock = clock;
	}

	/**
	 * @param codes 최근 본 상품 코드 (최근 순). 비어 있으면 인기 상품
	 * @param who   하루 횟수를 셀 대상 (회원 또는 IP). AI에는 보내지 않음
	 */
	public Picks picks(List<String> codes, String who) {
		List<ProductCard> recent = chatService.cards(codes, null);
		List<ProductCard> sources = recent.subList(0, Math.min(SOURCES, recent.size()));
		if (!sources.isEmpty() && chatService.ai() != null && !chatService.demo()) {
			String key = sources.stream().map(ProductCard::getProductCode).sorted().collect(Collectors.joining(","));
			Picks cached = view(cached(key), codes);
			if (cached != null) {
				return cached;
			}
			List<ChatAi.Item> candidates = candidates(sources, codes);
			List<ChatAi.Pick> picks = ask(sources, candidates, who);
			if (!picks.isEmpty()) {
				synchronized (cache) {
					cache.put(key, new Cached(picks, clock.instant().plus(CACHE_TIME)));
				}
				Picks v = view(picks, codes);
				if (v != null) {
					return v;
				}
			}
			return byRule(candidates);
		}
		return byRule(candidates(sources, codes));
	}

	private List<ChatAi.Pick> cached(String key) {
		synchronized (cache) {
			Cached c = cache.get(key);
			return c == null || c.until().isBefore(clock.instant()) ? List.of() : c.picks();
		}
	}

	private List<ChatAi.Pick> ask(List<ProductCard> sources, List<ChatAi.Item> candidates, String who) {
		if (candidates.size() < PICKS || limiter.acquire("recent-day", who) > 0 || limiter.acquire("recent-total", "all") > 0) {
			return List.of();
		}
		Map<String, String> paths = paths();
		List<ChatAi.Item> seen = sources.stream().map(c -> item(c, paths.get(categoryOf(c.getProductCode())))).toList();
		Set<String> allowed = candidates.stream().map(ChatAi.Item::productCode).collect(Collectors.toCollection(HashSet::new));
		try {
			List<ChatAi.Pick> picks = chatService.ai().pick(seen, candidates, PICKS).stream()
					.filter(p -> allowed.remove(p.productCode())) // 후보에 없는 코드와 두 번 고른 상품은 버림
					.limit(PICKS).map(p -> new ChatAi.Pick(p.productCode(), reason(p.reason()))).toList();
			return picks.size() < PICKS ? List.of() : picks;
		} catch (ChatAiException e) {
			log.warn("최근 본 상품 추천: AI가 고르지 못해 규칙으로 고름 ({})", e.getMessage());
			return List.of();
		}
	}

	/** 숫자나 가격 이야기가 든 이유는 보이지 않음: 가격·할인은 바뀔 수 있어서 */
	static String reason(String s) {
		String r = s == null ? "" : s.replaceAll("[*\\r\\n]+", " ").strip();
		return r.isEmpty() || r.length() > MAX_REASON || r.matches(".*(\\d|가격|할인|저렴).*") ? null : r;
	}

	/** 지금 살 수 있는 것만 지금 값으로. 판매가 끝났거나 그 사이 본 상품이 있으면 null (다시 고름) */
	private Picks view(List<ChatAi.Pick> picks, List<String> codes) {
		if (picks.isEmpty() || picks.stream().anyMatch(p -> codes.contains(p.productCode()) || !productService.inStock(p.productCode()))) {
			return null;
		}
		Map<String, String> reasons = new HashMap<>();
		picks.forEach(p -> reasons.put(p.productCode(), p.reason()));
		List<Pick> items = chatService.cards(picks.stream().map(ChatAi.Pick::productCode).toList(), null).stream()
				.map(c -> new Pick(c, reasons.get(c.getProductCode()))).toList();
		return items.size() < picks.size() ? null : new Picks(true, items);
	}

	/** 후보는 비슷한 상품이 앞, 다른 품목이 뒤: 앞에서 2개, 뒤에서 1개 */
	private Picks byRule(List<ChatAi.Item> candidates) {
		List<String> codes = new ArrayList<>(candidates.stream().limit(PICKS - 1).map(ChatAi.Item::productCode).toList());
		if (candidates.size() >= PICKS) {
			int similar = (int) candidates.stream().filter(ChatAi.Item::similar).count();
			codes.add(candidates.get(similar >= PICKS - 1 && similar < candidates.size() ? similar : PICKS - 1).productCode());
		}
		return new Picks(false, chatService.cards(codes, null).stream().map(c -> new Pick(c, null)).toList());
	}

	// ---------------------------------------------------------------- 후보

	private List<ChatAi.Item> candidates(List<ProductCard> sources, List<String> exclude) {
		Set<String> used = new HashSet<>(exclude);
		Map<String, ProductCategory> tree = productMapper.findCategories().stream()
				.collect(Collectors.toMap(ProductCategory::getCategoryCode, c -> c, (a, b) -> a, LinkedHashMap::new));
		Map<String, String> paths = paths();
		List<ChatAi.Item> out = new ArrayList<>();
		if (sources.isEmpty()) {
			add(out, used, null, null, null, PICKS, true);
			return out;
		}
		List<Product> products = sources.stream().map(c -> productMapper.findVisibleProduct(c.getProductCode(), java.time.LocalDateTime.now(clock)))
				.filter(Objects::nonNull).toList();
		// 본 상품이 모두 여성(또는 남성)용이면 그 성별과 남녀공용만
		Set<String> genders = products.stream().map(Product::getGender).filter(g -> !"UNISEX".equals(g)).collect(Collectors.toSet());
		String gender = genders.size() == 1 ? genders.iterator().next() : null;
		// 비슷한 상품: 본 상품의 중분류
		Set<String> middles = products.stream().map(p -> tree.get(p.getCategoryCode())).filter(Objects::nonNull)
				.map(c -> c.getParentCode() == null ? c.getCategoryCode() : c.getParentCode()).collect(Collectors.toCollection(LinkedHashSet::new));
		for (String m : middles) {
			add(out, used, m, gender, paths.get(m), Math.max(PICKS, SIMILAR / middles.size()), true);
		}
		// 함께 쓸 상품: 대분류마다 인기 상품. 아직 보지 않은 대분류가 먼저
		Set<String> seenRoots = sources.stream().map(ProductCard::getRootCategory).collect(Collectors.toSet());
		List<String> roots = tree.values().stream().filter(c -> c.getParentCode() == null).map(ProductCategory::getCategoryCode)
				.sorted(java.util.Comparator.comparing(seenRoots::contains)).toList();
		for (String r : roots) {
			add(out, used, r, gender, paths.get(r), PER_ROOT, false);
		}
		return out;
	}

	private void add(List<ChatAi.Item> out, Set<String> used, String category, String gender, String label, int max, boolean similar) {
		ProductSearch c = new ProductSearch();
		c.setCategory(category);
		c.setGender(gender);
		c.setSort("popular");
		c.setSize(max * 2 + used.size());
		int n = 0;
		for (ProductCard p : productService.cards(c, null)) {
			if (n == max) {
				break;
			}
			if (!used.contains(p.getProductCode()) && productService.inStock(p.getProductCode())) {
				used.add(p.getProductCode());
				out.add(new ChatAi.Item(p.getProductCode(), p.getBrandNameEn(), p.getProductName(), label, p.getSalePrice(), similar));
				n++;
			}
		}
	}

	private static ChatAi.Item item(ProductCard c, String category) {
		return new ChatAi.Item(c.getProductCode(), c.getBrandNameEn(), c.getProductName(), category, c.getSalePrice(), false);
	}

	private String categoryOf(String code) {
		Product p = productMapper.findVisibleProduct(code, java.time.LocalDateTime.now(clock));
		return p == null ? null : p.getCategoryCode();
	}

	private Map<String, String> paths() {
		return ChatCatalog.of(productMapper.findCategories(), List.of(), List.of()).categories();
	}
}
