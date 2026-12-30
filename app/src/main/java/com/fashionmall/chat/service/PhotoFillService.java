package com.fashionmall.chat.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;

import com.fashionmall.brand.dto.PartnerProductView;
import com.fashionmall.brand.service.PartnerException;
import com.fashionmall.brand.service.PartnerProductService;
import com.fashionmall.brand.web.PartnerUser;
import com.fashionmall.common.upload.ProductPhotoStore;

/**
 * 상품 등록 화면에 올린 사진을 AI가 보고 칸에 넣을 값을 제안한다. 저장하지 않는다(화면이 빈 칸에만 넣고 사람이 확인해 등록).
 * AI가 준 코드는 모두 코드표에 있는 것만 남긴다.
 * 바로 등록할 수 있을 만큼 채운다(사용자 결정 2026-12-30): 소재·세탁은 라벨이 없으면 AI가 추정하고, 사진으로 알 수 없는
 * 가격·사이즈·실측·제조자·제조국은 이 브랜드가 전에 올린 비슷한 상품에서 가져온다. 이런 값은 guesses에 출처를 적고, 화면은 사람이
 * 확인했다고 표시해야 등록한다(고시는 법으로 정한 값). 재고는 지어내지 않는다.
 */
@Service
public class PhotoFillService {

	private static final String AI = "AI 추정";
	private static final String PAST = "지난 상품";
	private static final String USUAL = "보통 값";
	private static final int MAX_PHOTOS = 10;
	private static final int MAX_SIDE = 1568; // 라벨 글자를 읽을 수 있고, 더 커도 AI 쪽에서 줄이는 크기

	/** @param productName 이미 적은 상품 이름 (없으면 빈 값) @param labels 라벨 사진 (없으면 빈 목록이나 null) */
	public record Ask(List<String> images, String productName, String brandId, List<String> labels) {
	}

	/** @param photos 이 색상이 나온 사진 (images의 위치, 0부터) */
	public record FillColor(String name, String colorCode, List<Integer> photos) {
	}

	public record FillMaterial(String part, String materialCode, BigDecimal ratio) {
	}

	/** 실측 한 칸. size = 사이즈 이름 */
	public record FillMeasure(String size, String item, BigDecimal value) {
	}

	/** 모르는 값은 null이나 빈 목록. cares = 세탁 기호 분류 → 코드, guesses = 사진에서 읽은 것이 아닌 칸 → 어디서 왔는지 */
	public record Fill(String categoryCode, String gender, String productName, String itemKind, List<FillColor> colors, List<FillMaterial> materials,
			Map<String, String> cares, String madeIn, String manufacturer, String manufacturedYm, String detailHtml, Long listPrice, Long salePrice,
			List<String> sizes, List<FillMeasure> measures, String importer, Map<String, String> guesses, List<String> checks, boolean demo) {
	}

	record ColorJson(String name, String color_code, List<Integer> photos) {
	}

	record MaterialJson(String part, String material_code, BigDecimal ratio) {
	}

	record FillJson(String category_code, String gender, String product_name, String item_kind, List<ColorJson> colors, List<MaterialJson> materials,
			boolean materials_label, List<String> care_codes, boolean cares_label, String made_in, String manufacturer, String manufactured_ym, String title, String intro,
			List<DraftService.SectionJson> sections, List<String> checks) {
	}

	private static final Map<String, Object> TEXT = Map.of("type", "string");
	private static final Map<String, Object> FIELDS = fields();

	private static Map<String, Object> fields() {
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("category_code", TEXT);
		m.put("gender", Map.of("type", "string", "enum", List.of("WOMEN", "MEN", "UNISEX", "")));
		m.put("product_name", TEXT);
		m.put("item_kind", TEXT);
		m.put("colors", array(Map.of("name", TEXT, "color_code", TEXT, "photos", Map.of("type", "array", "items", Map.of("type", "integer")))));
		m.put("materials", array(Map.of("part", TEXT, "material_code", TEXT, "ratio", Map.of("type", "number"))));
		m.put("materials_label", Map.of("type", "boolean"));
		m.put("cares_label", Map.of("type", "boolean"));
		m.put("care_codes", Map.of("type", "array", "items", TEXT));
		m.put("made_in", TEXT);
		m.put("manufacturer", TEXT);
		m.put("manufactured_ym", TEXT);
		m.put("title", TEXT);
		m.put("intro", TEXT);
		m.put("sections", array(Map.of("heading", TEXT, "body", TEXT)));
		m.put("checks", Map.of("type", "array", "items", TEXT));
		return m;
	}

	private static Map<String, Object> array(Map<String, Object> item) {
		return Map.of("type", "array", "items", Map.of("type", "object", "properties", item, "required", List.copyOf(item.keySet()), "additionalProperties", false));
	}

	private final ChatService chat;
	private final PartnerProductService products;
	private final ProductPhotoStore store;
	private final Clock clock;

	public PhotoFillService(ChatService chat, PartnerProductService products, ProductPhotoStore store, Clock clock) {
		this.chat = chat;
		this.products = products;
		this.store = store;
		this.clock = clock;
	}

	public Fill fill(PartnerUser user, Ask ask) {
		List<String> urls = ask == null || ask.images() == null ? List.of() : ask.images();
		if (urls.isEmpty()) {
			throw new PartnerException("사진을 먼저 올려 주세요.");
		}
		if (urls.size() > MAX_PHOTOS) {
			throw new PartnerException("사진은 " + MAX_PHOTOS + "장까지 볼 수 있습니다.");
		}
		List<String> labels = list(ask.labels());
		if (labels.size() > PartnerProductService.MAX_LABELS) {
			throw new PartnerException("라벨 사진은 " + PartnerProductService.MAX_LABELS + "장까지 볼 수 있습니다.");
		}
		if (!Stream.concat(urls.stream(), labels.stream()).allMatch(store::exists)) {
			throw new PartnerException("올린 사진을 찾지 못했습니다. 다시 올려 주세요.");
		}
		PartnerProductView.FormRefs refs = products.refs(user);
		if (chat.demo()) {
			return complete(demo(refs, urls.size()), user, ask.brandId(), refs);
		}
		if (chat.ai() == null) {
			throw new ChatAiException("꺼져 있음");
		}
		List<byte[]> photos = Stream.concat(urls.stream(), labels.stream()).map(u -> store.small(u, MAX_SIDE).orElseThrow(() -> new PartnerException("올린 사진을 찾지 못했습니다. 다시 올려 주세요."))).toList();
		String typed = DraftService.clean(ask.productName(), 200);
		FillJson a = chat.ai().see(new ChatAi.Job("사진으로 상품 등록", ChatPrompt.PHOTOS + codes(refs), FIELDS), photos,
				(labels.isEmpty() ? "" : "<photos>사진 " + (urls.size() + 1) + (labels.size() == 1 ? "" : "~" + photos.size()) + "은 라벨 사진이다.</photos>\n") + (typed.isEmpty() ? "" : "<typed>상품 이름: " + typed + "</typed>\n") + "이 상품의 등록 칸을 채워 줘.", FillJson.class);
		return complete(check(a, refs, urls.size()), user, ask.brandId(), refs);
	}

	/** 사진으로 알 수 없는 칸을 전에 올린 비슷한 상품과 품목의 보통 값으로 */
	private Fill complete(Fill f, PartnerUser user, String brandId, PartnerProductView.FormRefs refs) {
		PartnerProductView.CategoryRef category = refs.categories().stream().filter(c -> c.code().equals(f.categoryCode())).findFirst().orElse(null);
		PartnerProductView.Past past = brandId == null ? null : products.past(user, brandId, f.categoryCode());
		if (past == null) {
			past = new PartnerProductView.Past(null, null, List.of(), List.of(), null, null, null);
		}
		Map<String, String> guesses = new LinkedHashMap<>(f.guesses());
		if (past.listPrice() != null) {
			guesses.put("price", PAST);
		}
		List<String> sizes = past.sizes();
		if (!sizes.isEmpty()) {
			guesses.put("sizes", PAST);
		} else if (category != null) {
			sizes = switch (category.itemType()) {
				case "CLOTHING" -> List.of("S", "M", "L");
				case "SHOES" -> "MEN".equals(f.gender()) ? List.of("250", "260", "270", "280") : "WOMEN".equals(f.gender()) ? List.of("230", "240", "250") : List.of("230", "240", "250", "260", "270");
				default -> List.of("FREE");
			};
			guesses.put("sizes", USUAL);
		}
		Set<String> items = category == null ? Set.of() : category.measureItems().stream().map(PartnerProductView.Code::code).collect(Collectors.toSet());
		List<String> labels = sizes;
		List<FillMeasure> measures = past.measures().stream().filter(m -> m.size() != null && m.size() < labels.size() && items.contains(m.item()))
				.map(m -> new FillMeasure(labels.get(m.size()), m.item(), m.value())).toList();
		if (!measures.isEmpty()) {
			guesses.put("measures", PAST);
		}
		String maker = f.manufacturer(), madeIn = f.madeIn(), ym = f.manufacturedYm(), importer = null;
		if (maker == null && past.manufacturer() != null) {
			maker = past.manufacturer();
			importer = past.importer();
			guesses.put("manufacturer", PAST);
		}
		if (madeIn == null && past.madeIn() != null) {
			madeIn = past.madeIn();
			guesses.put("madeIn", PAST);
		}
		if (ym == null) {
			YearMonth now = YearMonth.now(clock);
			ym = now.getYear() + "년 " + now.getMonthValue() + "월";
			guesses.put("manufacturedYm", "이번 달");
		}
		return new Fill(f.categoryCode(), f.gender(), f.productName(), f.itemKind(), f.colors(), f.materials(), f.cares(), madeIn, maker, ym, f.detailHtml(),
				past.listPrice(), past.salePrice(), sizes, measures, importer, guesses, f.checks(), f.demo());
	}

	private static String codes(PartnerProductView.FormRefs r) {
		StringBuilder sb = new StringBuilder("\n<categories>\n");
		r.categories().forEach(c -> sb.append(c.code()).append('=').append(c.path()).append('\n'));
		sb.append("</categories>\n<colors>").append(line(r.colors())).append("</colors>\n<materials>").append(line(r.materials()))
				.append("</materials>\n<parts>").append(line(r.parts())).append("</parts>\n<cares>\n");
		r.cares().forEach(g -> sb.append(g.name()).append(": ").append(line(g.codes())).append('\n'));
		return sb.append("</cares>\n").toString();
	}

	private static String line(List<PartnerProductView.Code> codes) {
		return codes.stream().map(c -> c.code() + "=" + c.name()).collect(Collectors.joining(", "));
	}

	/** AI의 답에서 코드표에 있는 값만 남김 */
	private static Fill check(FillJson a, PartnerProductView.FormRefs refs, int photoCount) {
		String category = refs.categories().stream().map(PartnerProductView.CategoryRef::code).filter(c -> c.equals(a.category_code())).findFirst().orElse(null);
		if (category == null && text(a.product_name(), 60) == null) {
			throw new PartnerException("사진에서 상품을 알아보지 못했습니다. 상품이 크게 나온 사진을 올려 주세요.");
		}
		List<String> checks = new ArrayList<>();
		String gender = Set.of("WOMEN", "MEN", "UNISEX").contains(String.valueOf(a.gender())) ? a.gender() : null;

		List<FillColor> colors = new ArrayList<>();
		Set<String> names = new HashSet<>();
		Set<Integer> used = new HashSet<>(); // 사진 한 장은 한 색상에만
		for (ColorJson c : list(a.colors())) {
			String name = text(c.name(), 50);
			if (name != null && has(refs.colors(), c.color_code()) && names.add(name.toLowerCase()) && colors.size() < 20) {
				colors.add(new FillColor(name, c.color_code(), list(c.photos()).stream().map(p -> p - 1).filter(p -> p >= 0 && p < photoCount && used.add(p)).toList()));
			}
		}

		List<FillMaterial> materials = new ArrayList<>();
		Map<String, BigDecimal> sums = new LinkedHashMap<>();
		Set<String> seen = new HashSet<>();
		for (MaterialJson m : list(a.materials())) {
			if (has(refs.parts(), m.part()) && has(refs.materials(), m.material_code()) && seen.add(m.part() + "|" + m.material_code())) {
				BigDecimal ratio = m.ratio() != null && m.ratio().signum() > 0 ? m.ratio() : null;
				materials.add(new FillMaterial(m.part(), m.material_code(), ratio));
				sums.merge(m.part(), ratio == null ? BigDecimal.ZERO : ratio, BigDecimal::add);
			}
		}
		// 신발·가방·잡화는 비율 없이도 등록할 수 있음
		boolean clothing = refs.categories().stream().anyMatch(c -> c.code().equals(category) && "CLOTHING".equals(c.itemType()));
		if (sums.values().stream().anyMatch(s -> s.compareTo(BigDecimal.valueOf(100)) != 0 && (clothing || s.signum() > 0))) {
			checks.add("소재 혼용률 합계가 100%가 아닙니다. 라벨을 보고 고쳐 주세요");
		} else if (!materials.isEmpty() && a.materials_label()) {
			checks.add("소재는 라벨 사진에서 읽은 값입니다. 라벨과 맞는지 확인해 주세요");
		}

		Map<String, String> cares = new LinkedHashMap<>();
		List<String> careCodes = list(a.care_codes());
		refs.cares().forEach(g -> careCodes.stream().filter(c -> has(g.codes(), c)).findFirst().ifPresent(c -> cares.put(g.group(), c)));

		Map<String, String> guesses = new LinkedHashMap<>();
		if (!materials.isEmpty() && !a.materials_label()) {
			guesses.put("materials", AI);
		}
		if (!cares.isEmpty() && !a.cares_label()) {
			guesses.put("cares", AI);
		}

		list(a.checks()).stream().map(s -> text(s, 80)).filter(Objects::nonNull).limit(3).forEach(checks::add);
		String title = text(a.title(), 60);
		String intro = text(a.intro(), 500);
		return new Fill(category, gender, text(a.product_name(), 60), text(a.item_kind(), 100), colors, materials, cares, text(a.made_in(), 100),
				text(a.manufacturer(), 100), text(a.manufactured_ym(), 50),
				title == null || intro == null ? null : DraftService.html(new DraftService.DescriptionJson(title, intro, a.sections(), null)),
				null, null, List.of(), List.of(), null, guesses, checks, false);
	}

	/** 연습용: 사진을 보지 않고 정해진 예시 값 */
	private static Fill demo(PartnerProductView.FormRefs refs, int photoCount) {
		String category = refs.categories().stream().filter(c -> c.path().contains("코트")).findFirst().or(() -> refs.categories().stream().findFirst())
				.map(PartnerProductView.CategoryRef::code).orElse(null);
		List<FillColor> colors = refs.colors().stream().limit(1)
				.map(c -> new FillColor(c.name(), c.code(), java.util.stream.IntStream.range(0, photoCount).boxed().toList())).toList();
		List<FillMaterial> materials = refs.materials().stream().filter(m -> m.name().equals("울")).findFirst().or(() -> refs.materials().stream().findFirst()).stream()
				.flatMap(m -> refs.parts().stream().limit(1).map(p -> new FillMaterial(p.code(), m.code(), BigDecimal.valueOf(100)))).toList();
		Map<String, String> cares = new LinkedHashMap<>();
		refs.cares().stream().filter(g -> g.group().equals("DRYCLEAN") && !g.codes().isEmpty()).forEach(g -> cares.put(g.group(), g.codes().get(0).code()));
		Map<String, String> guesses = new LinkedHashMap<>(Map.of("materials", "연습용 예시", "cares", "연습용 예시"));
		return new Fill(category, "WOMEN", "연습용 예시 상품", "연습용 예시", colors, materials, cares, null, null, null,
				DraftService.html(new DraftService.DescriptionJson("연습용 예시 제목", "연습용으로 넣은 설명입니다. 실제 내용으로 바꿔 주세요.", List.of(), null)),
				null, null, List.of(), List.of(), null, guesses, List.of("연습용 예시 값입니다. 사진을 분석한 결과가 아닙니다"), true);
	}

	private static boolean has(List<PartnerProductView.Code> codes, String code) {
		return codes.stream().anyMatch(c -> c.code().equals(code));
	}

	private static String text(String s, int max) {
		String t = DraftService.plain(s, max);
		return t.isBlank() ? null : t;
	}

	private static <T> List<T> list(List<T> l) {
		return l == null ? List.of() : l.stream().filter(Objects::nonNull).toList();
	}
}
