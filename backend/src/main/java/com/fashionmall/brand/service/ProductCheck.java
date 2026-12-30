package com.fashionmall.brand.service;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.springframework.web.util.HtmlUtils;

import com.fashionmall.brand.dto.InspectCheck;
import com.fashionmall.brand.dto.PartnerProductForm;
import com.fashionmall.brand.dto.PartnerProductView.CategoryRef;
import com.fashionmall.brand.dto.PartnerProductView.Code;

/**
 * 검수 리포트 가운데 규칙으로 찾는 것: 빠진 칸, 서로 안 맞는 칸, 남아 있는 연습용 문구. AI를 쓰지 않아 요금이 없고 같은 상품이면 늘 같은 답이다.
 * 알리기만 하고 승인을 막지 않는다. 사진과 글을 견주는 일은 AI가 한다(chat.service.InspectAiService).
 */
final class ProductCheck {

	private static final Pattern PRACTICE = Pattern.compile("연습용|테스트|예시 ?상품|임시 ?상품|ㅁㄴㅇㄹ|(?i:asdf|qwer|lorem ipsum|\\btest\\b|\\bsample\\b)");
	private static final Pattern SEE_PAGE = Pattern.compile("(상세 ?(페이지|설명|정보)|별도).{0,6}(참조|참고|표기|확인)|^[-.·x]+$|^(없음|모름|미정|해당 ?없음)$");
	private static final Pattern CONTACT = Pattern.compile("01[016-9][-. ]?\\d{3,4}[-. ]?\\d{4}|(?i:https?://|www\\.)|카카오톡|카톡|오픈 ?채팅|인스타그램|계좌 ?번호");
	private static final Pattern CLAIM = Pattern.compile("(세계|국내|업계) ?(최초|유일|1위)|최저가|완치|치료|통증|혈액 ?순환|피로 ?회복|디톡스|원적외선|항암");
	private static final Pattern YM = Pattern.compile("(\\d{4})\\D{1,3}(\\d{1,2})");
	private static final Pattern KOREA = Pattern.compile("대한민국|한국|국내|(?i:korea)");
	private static final Pattern WASHABLE = Pattern.compile("손세탁|(물|기계|세탁기) ?세탁 ?(가능|권장|하세요|해 ?주세요)");
	private static final List<String> SIZE_ORDER = List.of("XXS", "XS", "S", "M", "L", "XL", "XXL", "XXXL");
	/** 카테고리 이름에는 없지만 상품 이름에 자주 쓰는 말 → 카테고리의 말 */
	private static final Map<String, String> ALIAS = Map.ofEntries(Map.entry("스웨터", "니트"), Map.entry("스웨트셔츠", "맨투맨"), Map.entry("블레이저", "재킷"),
			Map.entry("자켓", "재킷"), Map.entry("후드", "후디"), Map.entry("바지", "팬츠"), Map.entry("드레스", "원피스"), Map.entry("조끼", "베스트"),
			Map.entry("이어링", "귀걸이"), Map.entry("블루종", "점퍼"), Map.entry("구두", "펌프스"));
	/** 고시 문구에 소재를 다르게 적는 말 (표준 이름은 늘 인정) */
	private static final Map<String, String> MATERIAL_WORDS = Map.of("COTTON", "면|코튼", "WOOL", "울|양모|모직|모 ?\\d", "POLYESTER", "폴리", "COW_LEATHER", "가죽|레더|우피",
			"DUCK_DOWN", "다운|오리|솜털", "SPANDEX", "스판|폴리우레탄|엘라스", "SILVER_925", "은|실버|925", "STAINLESS_STEEL", "스테인리스|스틸", "LINEN", "린넨|리넨|마 ?\\d",
			"RUBBER", "고무|러버");

	private final List<InspectCheck> out = new ArrayList<>();
	private final PartnerProductForm f;
	private final CategoryRef category;
	private final Map<String, String> names;

	private ProductCheck(PartnerProductForm f, CategoryRef category, Map<String, String> names) {
		this.f = f;
		this.category = category;
		this.names = names;
	}

	/** @param names 코드 → 이름 ("MATERIAL:WOOL" → 울) */
	static List<InspectCheck> of(PartnerProductForm f, List<CategoryRef> categories, Map<String, String> names, YearMonth now) {
		CategoryRef own = categories.stream().filter(c -> c.code().equals(f.categoryCode())).findFirst().orElse(null);
		ProductCheck c = new ProductCheck(f, own, names);
		c.practice();
		c.categoryName(categories);
		c.photos();
		c.price();
		c.stock();
		c.materials();
		c.cares();
		c.measures();
		c.notice(now);
		c.detail();
		return c.out;
	}

	private void warn(String area, String title, String detail, String fix) {
		out.add(new InspectCheck(area, true, title, detail, fix, false));
	}

	// ---------------------------------------------------------------- 문구

	private void practice() {
		found(PRACTICE, f.productName()).ifPresent(w -> warn("productName", "상품 이름에 연습용 문구가 있습니다", "'" + f.productName() + "'", "상품 이름을 실제 이름으로 변경해 주십시오."));
		PartnerProductForm.Notice n = f.notice();
		if (n != null) {
			found(PRACTICE, n.itemKind()).ifPresent(w -> warn("itemKind", "고시 종류에 연습용 문구가 있습니다", "'" + n.itemKind() + "'", "고시의 종류를 실제 품목으로 변경해 주십시오."));
			found(PRACTICE, n.manufacturerName()).ifPresent(w -> warn("manufacturer", "제조자에 연습용 문구가 있습니다", "'" + n.manufacturerName() + "'", "제조자를 실제 이름으로 변경해 주십시오."));
		}
	}

	/** 상품 이름의 품목(맨 뒤에 나오는 말)이 고른 카테고리와 큰 분류부터 다른지. 재킷과 점퍼처럼 같은 분류 안의 차이는 브랜드가 고를 일이라 알리지 않음 */
	private void categoryName(List<CategoryRef> all) {
		if (category == null || f.productName() == null) {
			return;
		}
		Map<String, Set<String>> groups = new HashMap<>(); // 품목 → 그 품목이 있는 큰 분류
		all.forEach(c -> groups.computeIfAbsent(kind(c), k -> new HashSet<>()).add(group(c)));
		Map<String, String> words = new HashMap<>(ALIAS);
		groups.keySet().forEach(k -> words.put(k, k));
		String name = f.productName();
		int end = 0;
		String said = null;
		for (Map.Entry<String, String> e : words.entrySet()) {
			String w = e.getKey();
			int to = w.length() < 2 || !groups.containsKey(e.getValue()) ? -1 : name.lastIndexOf(w) < 0 ? -1 : name.lastIndexOf(w) + w.length();
			if (to > end || to == end && said != null && w.length() > said.length()) { // 티셔츠와 셔츠가 함께 맞으면 긴 쪽
				end = to;
				said = w;
			}
		}
		if (said == null || groups.get(words.get(said)).contains(group(category)) || name.contains(kind(category))) {
			return;
		}
		warn("category", "상품 이름과 카테고리가 다릅니다", "이름은 '" + said + "', 카테고리는 '" + leaf() + "'", "상품 이름과 카테고리를 일치하도록 수정해 주십시오.");
	}

	private static String kind(CategoryRef c) {
		return c.path().substring(c.path().lastIndexOf(' ') + 1);
	}

	private static String group(CategoryRef c) {
		String[] path = c.path().split(" > ");
		return path[Math.min(1, path.length - 1)];
	}

	private String leaf() {
		return category.path().substring(category.path().lastIndexOf('>') + 1).strip();
	}

	// ---------------------------------------------------------------- 사진·가격·재고

	private void photos() {
		if (list(f.images()).size() < 2) {
			warn("images", "사진이 1장뿐입니다", "뒷모습이나 상세 모습을 볼 수 없습니다", "후면 및 상세 사진을 추가로 등록해 주십시오.");
		}
		if (list(f.labels()).isEmpty()) {
			out.add(new InspectCheck("labels", false, "라벨 사진이 없습니다", "소재와 제조국이 맞는지 견줄 사진이 없습니다", "소재와 제조국이 보이는 라벨 사진을 등록해 주십시오.", false));
		}
	}

	private void price() {
		if (f.listPrice() == null || f.salePrice() == null) {
			return;
		}
		long rate = f.listPrice() > 0 ? (f.listPrice() - f.salePrice()) * 100 / f.listPrice() : 0;
		if (rate >= 70) {
			warn("price", "할인율이 " + rate + "%입니다", String.format("정가 %,d원, 판매가 %,d원", f.listPrice(), f.salePrice()), "정가와 판매가가 맞는지 확인해 주십시오.");
		} else if (f.salePrice() < 1000) {
			warn("price", "판매가가 너무 낮습니다", String.format("%,d원", f.salePrice()), "판매가가 맞는지 확인해 주십시오.");
		}
	}

	private void stock() {
		List<PartnerProductForm.Option> on = list(f.options()).stream().filter(o -> !Boolean.FALSE.equals(o.active())).toList();
		if (on.isEmpty()) {
			warn("stock", "판매 중인 옵션이 없습니다", "모든 옵션이 판매 중지입니다", "판매할 옵션을 활성화해 주십시오.");
		} else if (on.stream().allMatch(o -> o.stock() == null || o.stock() == 0)) {
			warn("stock", "재고가 모두 0개입니다", "승인해도 품절로 보입니다", "옵션별 재고를 입력해 주십시오.");
		}
	}

	// ---------------------------------------------------------------- 소재·세탁·실측

	private void materials() {
		List<PartnerProductForm.Material> ms = list(f.materials());
		boolean clothing = category != null && "CLOTHING".equals(category.itemType());
		if (ms.isEmpty()) {
			warn("materials", "소재가 없습니다", null, clothing ? "부위별 소재와 혼용률(%)을 입력해 주십시오." : "부위별 소재를 입력해 주십시오.");
		} else if (clothing && ms.stream().anyMatch(m -> m.ratio() == null)) {
			warn("materials", "소재 혼용률이 없습니다", null, "소재마다 혼용률(%)을 입력해 주십시오.");
		}
		String text = f.notice() == null ? null : f.notice().materialText();
		if (text == null || ms.isEmpty() || SEE_PAGE.matcher(text.strip()).find()) {
			return; // 고시를 대충 적은 것은 notice()에서
		}
		List<String> missing = ms.stream().map(PartnerProductForm.Material::materialCode).distinct().filter(c -> !says(text, c)).map(this::material).toList();
		Set<String> codes = ms.stream().map(PartnerProductForm.Material::materialCode).collect(Collectors.toSet());
		List<String> extra = names.keySet().stream().filter(k -> k.startsWith("MATERIAL:")).map(k -> k.substring(9)).filter(c -> !codes.contains(c))
				.filter(c -> Pattern.compile("(^|[^가-힣])" + Pattern.quote(material(c)) + "\\s*\\d").matcher(text).find()).map(this::material).sorted().toList();
		List<String> ratios = text.contains("%") ? ms.stream().filter(m -> m.ratio() != null && says(text, m.materialCode()))
				.filter(m -> !Pattern.compile("(^|[^\\d.])" + Pattern.quote(plain(m.ratio())) + "(\\.0+)?\\s*%").matcher(text).find())
				.map(m -> material(m.materialCode()) + " " + plain(m.ratio()) + "%").toList() : List.of();
		if (!missing.isEmpty() || !extra.isEmpty() || !ratios.isEmpty()) {
			List<String> said = new ArrayList<>();
			if (!missing.isEmpty()) {
				said.add("고시에 없음: " + String.join(", ", missing));
			}
			if (!extra.isEmpty()) {
				said.add("소재 칸에 없음: " + String.join(", ", extra));
			}
			if (!ratios.isEmpty()) {
				said.add("비율이 다름: " + String.join(", ", ratios));
			}
			warn("materials", "소재 칸과 고시 소재가 다릅니다", String.join(" · ", said), "상품 정보와 고시의 소재를 라벨 표기와 일치하도록 수정해 주십시오.");
		}
	}

	private boolean says(String text, String code) {
		return text.contains(material(code)) || MATERIAL_WORDS.containsKey(code) && Pattern.compile(MATERIAL_WORDS.get(code)).matcher(text).find();
	}

	private String material(String code) {
		return names.getOrDefault("MATERIAL:" + code, code);
	}

	private void cares() {
		boolean clothing = category != null && "CLOTHING".equals(category.itemType());
		Map<String, String> cares = f.cares() == null ? Map.of() : f.cares();
		if (clothing && cares.values().stream().allMatch(v -> v == null || v.isBlank())) {
			warn("cares", "세탁 기호가 없습니다", null, "라벨의 세탁 기호를 선택해 주십시오.");
		} else if ("WASH_NO".equals(cares.get("WASH")) && f.notice() != null) {
			found(WASHABLE, f.notice().careText()).ifPresent(w -> warn("cares", "세탁 기호와 취급 주의사항이 다릅니다", "기호는 물세탁 금지, 주의사항은 '" + w + "'", "세탁 기호와 취급 시 주의사항이 일치하도록 수정해 주십시오."));
		}
	}

	private void measures() {
		if (category == null || category.measureItems().isEmpty() || list(f.sizes()).isEmpty()) {
			return;
		}
		int all = category.measureItems().size() * f.sizes().size();
		List<PartnerProductForm.Measure> ms = list(f.measures());
		if (ms.isEmpty()) {
			warn("measures", "실측이 없습니다", "고객이 사이즈를 고를 수 없습니다", "사이즈마다 실측을 입력해 주십시오.");
			return;
		}
		if (ms.size() < all) {
			warn("measures", "실측이 " + (all - ms.size()) + "칸 비었습니다", all + "칸 중 " + ms.size() + "칸만 적음", "누락된 실측값을 입력해 주십시오.");
		}
		// 큰 사이즈가 더 작게 적힌 것
		List<Integer> order = new ArrayList<>();
		for (int i = 0; i < f.sizes().size(); i++) {
			if (rank(f.sizes().get(i).label()) >= 0) {
				order.add(i);
			}
		}
		order.sort(Comparator.comparingInt(i -> rank(f.sizes().get(i).label())));
		for (Code item : category.measureItems()) {
			for (int k = 1; k < order.size(); k++) {
				BigDecimal small = measure(order.get(k - 1), item.code()), big = measure(order.get(k), item.code());
				if (small != null && big != null && big.compareTo(small) < 0) {
					warn("measures", "큰 사이즈의 실측이 더 작습니다", item.name() + ": " + f.sizes().get(order.get(k - 1)).label() + " " + plain(small) + "cm, "
							+ f.sizes().get(order.get(k)).label() + " " + plain(big) + "cm", "사이즈별 실측이 맞는지 확인해 주십시오.");
					return;
				}
			}
		}
	}

	private BigDecimal measure(int size, String item) {
		return list(f.measures()).stream().filter(m -> m.size() != null && m.size() == size && item.equals(m.item())).map(PartnerProductForm.Measure::value).findFirst().orElse(null);
	}

	/** 사이즈의 크기 순서. 견줄 수 없는 이름이면 -1 */
	private static int rank(String label) {
		String s = label == null ? "" : label.strip().toUpperCase();
		return s.matches("\\d{2,3}") ? 100 + Integer.parseInt(s) : SIZE_ORDER.indexOf(s);
	}

	// ---------------------------------------------------------------- 고시·상세 설명

	private void notice(YearMonth now) {
		PartnerProductForm.Notice n = f.notice();
		if (n == null) {
			warn("notice", "상품정보제공 고시가 없습니다", null, "상품정보제공 고시를 입력해 주십시오.");
			return;
		}
		Map<String, String> rows = new LinkedHashMap<>();
		rows.put("소재", n.materialText());
		rows.put("색상", n.colorText());
		rows.put("치수", n.sizeText());
		rows.put("제조자", n.manufacturerName());
		rows.put("제조국", n.madeIn());
		rows.put("취급 시 주의사항", n.careText());
		List<String> vague = rows.entrySet().stream().filter(e -> e.getValue() != null && SEE_PAGE.matcher(e.getValue().strip()).find())
				.filter(e -> !e.getKey().equals("치수") || list(f.measures()).isEmpty()) // 실측 표가 있으면 '사이즈 표 참고'로 충분
				.map(Map.Entry::getKey).toList();
		if (!vague.isEmpty()) {
			warn("notice", "고시에 실제 값이 없습니다", String.join(", ", vague) + " 칸", "고시의 " + String.join("·", vague) + " 칸에 실제 값을 입력해 주십시오.");
		}
		if (n.colorText() != null && !vague.contains("색상")) {
			String text = n.colorText().replace(" ", "").toLowerCase();
			List<String> missing = list(f.colors()).stream().map(PartnerProductForm.Color::name).filter(c -> !text.contains(c.replace(" ", "").toLowerCase())).toList();
			if (!missing.isEmpty()) {
				warn("colors", "고시 색상에 빠진 컬러가 있습니다", String.join(", ", missing), "고시의 색상 항목에 판매 중인 컬러를 모두 입력해 주십시오.");
			}
		}
		if (n.madeIn() != null && !vague.contains("제조국") && !KOREA.matcher(n.madeIn()).find() && (n.importerName() == null || n.importerName().isBlank())) {
			out.add(new InspectCheck("manufacturer", false, "수입자가 비어 있습니다", "제조국이 '" + n.madeIn() + "'입니다. 수입품은 수입자 정보도 입력해야 합니다", "수입품이면 고시에 수입자를 입력해 주십시오.", false));
		}
		if (n.manufacturedYm() != null) {
			Matcher m = YM.matcher(n.manufacturedYm());
			boolean read = m.find() && Integer.parseInt(m.group(2)) >= 1 && Integer.parseInt(m.group(2)) <= 12;
			if (!read) {
				warn("manufacturedYm", "제조연월을 알아볼 수 없습니다", "'" + n.manufacturedYm() + "'", "제조연월을 2026년 10월처럼 입력해 주십시오.");
			} else if (YearMonth.of(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))).isAfter(now)) {
				warn("manufacturedYm", "제조연월이 아직 오지 않은 달입니다", "'" + n.manufacturedYm() + "'", "제조연월이 맞는지 확인해 주십시오.");
			}
		}
	}

	private void detail() {
		String html = f.detailHtml() == null ? "" : f.detailHtml();
		String text = HtmlUtils.htmlUnescape(html.replaceAll("<[^>]*>", " ")).replaceAll("\\s+", " ").strip();
		if (found(PRACTICE, text).isPresent()) {
			warn("detail", "상세 설명에 연습용 문구가 있습니다", "'" + around(text, PRACTICE) + "'", "상세 설명을 실제 내용으로 변경해 주십시오.");
		} else if (text.length() < 30 && !html.contains("<img")) {
			warn("detail", "상세 설명이 너무 짧습니다", text.length() + "자, 사진 없음", "소재와 핏, 착용감을 상세 설명에 입력해 주십시오.");
		}
		found(CONTACT, text).ifPresent(w -> warn("detail", "상세 설명에 외부 연락처나 주소가 있습니다", "'" + around(text, CONTACT) + "'", "상세 설명의 연락처와 외부 주소를 삭제해 주십시오."));
		found(CLAIM, text).ifPresent(w -> warn("detail", "근거가 필요한 표현이 있습니다", "'" + around(text, CLAIM) + "'", "상세 설명의 '" + w + "' 표현을 삭제하거나 근거를 입력해 주십시오."));
	}

	/** 찾은 말의 앞뒤 몇 글자까지 */
	private static String around(String text, Pattern p) {
		Matcher m = p.matcher(text);
		if (!m.find()) {
			return "";
		}
		int from = Math.max(0, m.start() - 8), to = Math.min(text.length(), m.end() + 8);
		return (from > 0 ? "…" : "") + text.substring(from, to) + (to < text.length() ? "…" : "");
	}

	private static java.util.Optional<String> found(Pattern p, String s) {
		Matcher m = p.matcher(s == null ? "" : s);
		return m.find() ? java.util.Optional.of(m.group()) : java.util.Optional.empty();
	}

	private static String plain(BigDecimal v) {
		return v.stripTrailingZeros().toPlainString();
	}

	private static <T> List<T> list(List<T> l) {
		return l == null ? List.of() : l.stream().filter(Objects::nonNull).toList();
	}
}
