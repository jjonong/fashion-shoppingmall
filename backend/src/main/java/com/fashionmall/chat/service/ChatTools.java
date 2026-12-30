package com.fashionmall.chat.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.web.util.HtmlUtils;

import com.fashionmall.common.web.Row;
import com.fashionmall.community.dto.ReviewSection;
import com.fashionmall.community.dto.ReviewView;
import com.fashionmall.community.service.ReviewService;
import com.fashionmall.product.domain.ProductColor;
import com.fashionmall.product.domain.ProductSize;
import com.fashionmall.member.domain.Style;
import com.fashionmall.member.service.MemberRules;
import com.fashionmall.product.domain.ProductStat;
import com.fashionmall.product.dto.OptionCell;
import com.fashionmall.product.dto.ProductCard;
import com.fashionmall.product.dto.ProductDetailView;
import com.fashionmall.product.dto.ProductSearch;
import com.fashionmall.product.service.ProductService;

/**
 * AI가 쓸 수 있는 기능 (질문 하나마다 새로 만듦). 조회만 있고 바꾸는 기능은 없으며, 고객 화면에서 누구나 보는 값만 돌려준다.
 * 회원의 키·몸무게는 AI에 보내지 않고, 비슷한 체형의 리뷰를 서버가 골라 그 사이즈 평가만 보낸다.
 */
public class ChatTools {

	public static final String SEARCH = "search_products";
	public static final String DETAIL = "get_product";
	public static final String TASTE = "products_by_taste";

	private static final int MAX_ITEMS = 8;
	private static final int MAX_REVIEWS = 6;

	private final ProductService productService;
	private final ReviewService reviewService;
	private final ChatCatalog catalog;
	private final String memberId;
	private final TasteFinder taste;
	private final Set<String> seen = new LinkedHashSet<>();

	/** @param taste 취향 추천 (쓰지 않는 곳이면 null) */
	ChatTools(ProductService productService, ReviewService reviewService, ChatCatalog catalog, String memberId, TasteFinder taste) {
		this.taste = taste;
		this.productService = productService;
		this.reviewService = reviewService;
		this.catalog = catalog;
		this.memberId = memberId;
	}

	/** 이번 질문에서 찾은 상품 코드 (여기 없는 코드를 AI가 지어내면 보여 주지 않음) */
	Set<String> seen() {
		return seen;
	}

	ChatCatalog catalog() {
		return catalog;
	}

	/** AI가 부른 기능 실행. 입력이 틀리면 고쳐서 다시 부를 수 있게 error에 이유를 담음 */
	public Map<String, Object> run(String name, Map<?, ?> input) {
		return switch (name) {
			case SEARCH -> search(input);
			case TASTE -> taste(input);
			case DETAIL -> detail(text(input, "product_code"));
			default -> Map.of("error", "없는 기능: " + name);
		};
	}

	// ---------------------------------------------------------------- 상품 찾기

	private Map<String, Object> search(Map<?, ?> in) {
		ProductSearch c = new ProductSearch();
		String error = fill(c, in, catalog);
		if (error != null) {
			return Map.of("error", error);
		}
		String sort = text(in, "sort");
		c.setSort(sort == null ? "popular" : sort); // 모르는 값은 SQL이 신상품순으로
		c.setSize(MAX_ITEMS * 3);

		List<Map<String, Object>> items = new ArrayList<>();
		for (ProductCard p : productService.cards(c, null)) {
			if (items.size() == MAX_ITEMS) {
				break;
			}
			if (!productService.inStock(p.getProductCode())) {
				continue; // 모든 옵션이 품절인 상품은 추천하지 않음
			}
			seen.add(p.getProductCode());
			Map<String, Object> m = new LinkedHashMap<>();
			m.put("product_code", p.getProductCode());
			m.put("brand", p.getBrandNameEn());
			m.put("name", p.getProductName());
			m.put("price", p.getSalePrice());
			if (p.getDiscountRate() > 0) {
				m.put("discount_percent", p.getDiscountRate());
			}
			m.put("likes", p.getLikeCount());
			if (p.getReviewCount() > 0) {
				m.put("rating", p.getRatingAvg());
				m.put("reviews", p.getReviewCount());
			}
			items.add(m);
		}
		if (items.isEmpty()) {
			return Map.of("products", items, "note", "조건에 맞고 재고가 있는 상품이 없음. 조건을 줄여 다시 찾거나 없다고 답할 것");
		}
		return Map.of("products", items);
	}

	/** AI가 준 조건을 상품 찾기 조건으로. 틀린 코드면 그 이유 (맞으면 null) */
	static String fill(ProductSearch c, Map<?, ?> in, ChatCatalog catalog) {
		String category = text(in, "category");
		if (category != null) {
			if (!catalog.categoryCodes().contains(category)) {
				return "없는 카테고리 코드: " + category + ". 안내한 목록의 코드만 쓸 것";
			}
			c.setCategory(category);
		}
		List<String> colors = list(in, "colors"), materials = list(in, "materials");
		if (!catalog.colors().keySet().containsAll(colors) || !catalog.materials().keySet().containsAll(materials)) {
			return "없는 색상 또는 소재 코드. 안내한 목록의 코드만 쓸 것";
		}
		c.setColor(colors);
		c.setMaterial(materials);
		String gender = text(in, "gender");
		if ("WOMEN".equals(gender) || "MEN".equals(gender)) {
			c.setGender(gender);
		}
		Long min = won(in, "min_price"), max = won(in, "max_price");
		if (min != null || max != null) {
			c.setPrice((min == null ? "" : min) + "-" + (max == null ? "" : max));
		}
		String keyword = text(in, "keyword");
		if (keyword != null) {
			String q = keyword.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
			c.setQ(q.substring(0, Math.min(50, q.length())));
		}
		return null;
	}

	// ---------------------------------------------------------------- 취향이 비슷한 고객이 찾는 상품

	/** 스타일을 말하지 않았으면 회원이 저장해 둔 취향으로 */
	private Map<String, Object> taste(Map<?, ?> in) {
		List<Style> all = taste.styles();
		List<String> said = list(in, "styles");
		List<Style> styles = said.isEmpty() ? taste.mine(memberId)
				: all.stream().filter(s -> said.contains(s.getStyleName()) || said.contains(s.getStyleCode())).limit(MemberRules.MAX_STYLES).toList();
		if (styles.isEmpty()) {
			return Map.of("error", "고객의 취향을 모름. 좋아하는 스타일을 물어볼 것", "styles", all.stream().map(Style::getStyleName).toList());
		}
		ProductSearch c = new ProductSearch();
		String error = fill(c, in, catalog);
		if (error != null) {
			return Map.of("error", error);
		}
		List<Map<String, Object>> items = TasteService.rows(taste.find(styles.stream().map(Style::getStyleCode).toList(), memberId, c, MAX_ITEMS), seen);
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("styles", styles.stream().map(Style::getStyleName).toList());
		m.put("products", items);
		if (items.isEmpty()) {
			m.put("note", "취향이 비슷한 고객이 찾은 상품 중에는 조건에 맞는 것이 없음. 조건을 줄이거나 " + SEARCH + "로 찾을 것");
		}
		return m;
	}

	// ---------------------------------------------------------------- 상품 하나

	private Map<String, Object> detail(String code) {
		Optional<ProductDetailView> found = code == null || !code.matches("\\d{1,20}") ? Optional.empty()
				: productService.detail(code, false, false, memberId);
		if (found.isEmpty()) {
			return Map.of("error", "없는 상품: " + code);
		}
		ProductDetailView v = found.get();
		seen.add(code);
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("product_code", code);
		m.put("brand", v.getBrand().getBrandNameEn());
		m.put("name", v.getProduct().getProductName());
		m.put("price", v.getProduct().getSalePrice());
		m.put("on_sale", "ACTIVE".equals(v.getProduct().getStatus()));
		m.put("description", plain(v.getDetailHtml()));
		m.put("options", options(v));
		List<Map<String, String>> sizes = new ArrayList<>();
		for (Row r : v.getSizeRows()) {
			Map<String, String> size = new LinkedHashMap<>();
			size.put("size", r.getLabel());
			for (int i = 0; i < v.getMeasureItems().size(); i++) {
				size.put(v.getMeasureItems().get(i).getMeasureItemName(), r.getCells().get(i));
			}
			sizes.add(size);
		}
		m.put("measurements_cm", sizes);
		m.put("materials", rows(v.getMaterials()));
		m.put("care", v.getCares().isEmpty() ? v.getCareNote() : rows(v.getCares()));
		m.put("shipping", rows(v.getShippingRows().stream().filter(r -> !"반품 주소".equals(r.getLabel())).toList()));
		ProductStat s = v.getStat();
		m.put("size_votes", Map.of("작아요", s.getSizeSmallCount(), "정사이즈", s.getSizeTrueCount(), "커요", s.getSizeLargeCount()));
		m.put("reviews", v.getReviews().getReviews().stream().limit(MAX_REVIEWS).map(r -> review(r, true)).toList());
		if (v.getReviews().getMe() != null) {
			ReviewSection similar = reviewService.section(code, false, true, memberId);
			// 체형 값을 빼고 보냄: 비슷한 리뷰의 키·몸무게를 보내면 이 회원의 체형을 짐작할 수 있어서
			m.put("reviews_by_similar_body", similar.getReviews().stream().limit(MAX_REVIEWS).map(r -> review(r, false)).toList());
		}
		return m;
	}

	private static List<String> options(ProductDetailView v) {
		List<String> out = new ArrayList<>();
		for (OptionCell c : v.getCells()) {
			String color = v.getColors().stream().filter(x -> x.getColorNo() == c.getColorNo()).map(ProductColor::getBrandColorName).findFirst().orElse("");
			String size = v.getSizes().stream().filter(x -> x.getSizeNo() == c.getSizeNo()).map(ProductSize::getSizeLabel).findFirst().orElse("");
			out.add(color + " / " + size + (c.isOnSale() ? " 구매 가능" : " 품절"));
		}
		return out;
	}

	private static Map<String, Object> review(ReviewView v, boolean body) {
		var r = v.getReview();
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("rating", r.getRating());
		m.put("option", v.getOptionLabel());
		if (v.getSizeFitLabel() != null) {
			m.put("size_fit", v.getSizeFitLabel());
		}
		if (v.getWidthFitLabel() != null) {
			m.put("width_fit", v.getWidthFitLabel());
		}
		if (body && r.getHeightCm() != null && r.getWeightKg() != null) { // 체형을 공개한 리뷰만 값이 있음
			m.put("reviewer_body", r.getHeightCm() + "cm " + r.getWeightKg() + "kg");
		}
		m.put("content", cut(r.getContent(), 200));
		return m;
	}

	private static List<String> rows(List<Row> rows) {
		return rows.stream().map(r -> r.getLabel() + ": " + r.getValue() + (r.getNote() == null ? "" : " " + r.getNote())).toList();
	}

	private static String plain(String html) {
		return cut(HtmlUtils.htmlUnescape(html.replaceAll("<[^>]*>", " ")).replaceAll("\\s+", " ").strip(), 500);
	}

	private static String cut(String s, int n) {
		return s == null ? "" : s.length() <= n ? s : s.substring(0, n) + "…";
	}

	// ---------------------------------------------------------------- 입력 읽기 (AI가 만든 값이라 형식을 믿지 않음)

	private static String text(Map<?, ?> in, String key) {
		return in.get(key) instanceof String s && !s.isBlank() ? s.strip() : null;
	}

	private static List<String> list(Map<?, ?> in, String key) {
		return in.get(key) instanceof List<?> l ? l.stream().filter(String.class::isInstance).map(String.class::cast).distinct().toList() : List.of();
	}

	private static Long won(Map<?, ?> in, String key) {
		return in.get(key) instanceof Number n && n.longValue() >= 0 && n.longValue() <= 999_999_999 ? Long.valueOf(n.longValue()) : null;
	}
}
