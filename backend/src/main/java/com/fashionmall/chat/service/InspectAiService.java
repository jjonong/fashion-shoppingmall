package com.fashionmall.chat.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import com.fashionmall.brand.dto.InspectCheck;
import com.fashionmall.brand.dto.PartnerProductForm;
import com.fashionmall.brand.dto.PartnerProductView;
import com.fashionmall.brand.service.PartnerProductService;
import com.fashionmall.common.security.RateLimiter;
import com.fashionmall.common.upload.ProductPhotoStore;

import tools.jackson.databind.json.JsonMapper;

/**
 * 상품 검수에서 사진과 글을 견주는 일: 사진 속 상품이 카테고리·이름·컬러와 맞는지, 라벨이 고시와 맞는지, 설명이 지나친지.
 * 확인할 점만 알려 주고 승인·반려는 운영자가 한다. 빠진 칸처럼 규칙으로 되는 것은 brand.service.ProductCheck가 먼저 찾는다.
 * 상품 내용이 바뀌기 전까지 한 번 만든 답을 다시 쓴다(서버 메모리).
 */
@Service
public class InspectAiService {

	private static final int MAX_PHOTOS = 8;
	private static final int PHOTO_SIDE = 1024;
	private static final int LABEL_SIDE = 1568; // 라벨의 작은 글자를 읽을 수 있는 크기
	private static final int MAX_ISSUES = 6;
	private static final int CACHE_SIZE = 300;

	/** 고칠 칸 → AI에게 알려 줄 이름 */
	private static final Map<String, String> AREAS = new LinkedHashMap<>();
	static {
		AREAS.put("images", "상품 사진");
		AREAS.put("labels", "라벨 사진");
		AREAS.put("category", "카테고리");
		AREAS.put("productName", "상품 이름");
		AREAS.put("gender", "성별");
		AREAS.put("colors", "컬러");
		AREAS.put("materials", "소재");
		AREAS.put("cares", "세탁 기호");
		AREAS.put("madeIn", "제조국");
		AREAS.put("manufacturer", "제조자");
		AREAS.put("notice", "그 밖의 고시");
		AREAS.put("detail", "상세 설명");
	}

	/** @param seen 사진에 보이는 상품 한 줄 (없으면 null) @param photos 본 상품 사진 수 @param labels 본 라벨 사진 수 */
	public record Report(boolean demo, String seen, int photos, int labels, List<InspectCheck> checks) {
	}

	/** 오늘 쓸 수 있는 횟수를 모두 씀 */
	public static class LimitException extends ChatAiException {
		private static final long serialVersionUID = 1L;

		LimitException() {
			super("오늘 횟수를 모두 씀");
		}
	}

	record IssueJson(String area, String title, String detail, String fix) {
	}

	record ReportJson(String seen, List<IssueJson> issues) {
	}

	private static final Map<String, Object> TEXT = Map.of("type", "string");
	private static final ChatAi.Job JOB = new ChatAi.Job("상품 검수", ChatPrompt.INSPECT + areas(), Map.of("seen", TEXT, "issues",
			Map.of("type", "array", "items", Map.of("type", "object",
					"properties", Map.of("area", Map.of("type", "string", "enum", List.copyOf(AREAS.keySet())), "title", TEXT, "detail", TEXT, "fix", TEXT),
					"required", List.of("area", "title", "detail", "fix"), "additionalProperties", false))));

	private final ChatService chat;
	private final PartnerProductService products;
	private final ProductPhotoStore store;
	private final RateLimiter limiter;
	private final JsonMapper json;
	private final Map<String, Object> locks = new ConcurrentHashMap<>();
	private final Map<String, Report> cache = new LinkedHashMap<>(64, 0.75f, true) {
		private static final long serialVersionUID = 1L;

		@Override
		protected boolean removeEldestEntry(Map.Entry<String, Report> eldest) {
			return size() > CACHE_SIZE;
		}
	};

	public InspectAiService(ChatService chat, PartnerProductService products, ProductPhotoStore store, RateLimiter limiter, JsonMapper json) {
		this.chat = chat;
		this.products = products;
		this.store = store;
		this.limiter = limiter;
		this.json = json;
	}

	public boolean enabled() {
		return chat.ai() != null;
	}

	/** 이미 만들어 둔 답 (없거나 상품이 바뀌었으면 null) */
	public Report known(PartnerProductView.Edit e) {
		return cached(key(e));
	}

	/** @throws ChatAiException AI가 꺼졌거나 답을 만들지 못함 */
	public Report report(String productCode, String adminId) {
		PartnerProductView.Edit e = products.view(productCode);
		if (chat.ai() == null) {
			throw new ChatAiException("꺼져 있음");
		}
		if (chat.demo()) {
			return new Report(true, null, 0, 0, List.of(new InspectCheck("images", false, "사진은 니트인데 카테고리는 코트입니다", "AI가 켜지면 사진을 보고 이런 점을 찾습니다", null, true)));
		}
		String key = key(e);
		// 같은 상품을 여러 화면에서 함께 열어도 한 번만
		synchronized (locks.computeIfAbsent(key, k -> new Object())) {
			try {
				Report r = cached(key);
				if (r == null) {
					if (limiter.acquire("inspect-ai-day", "a:" + adminId) > 0 || limiter.acquire("inspect-ai-total", "all") > 0) {
						throw new LimitException();
					}
					r = make(e);
					synchronized (cache) {
						cache.put(key, r);
					}
				}
				return r;
			} finally {
				locks.remove(key);
			}
		}
	}

	private Report cached(String key) {
		synchronized (cache) {
			return cache.get(key);
		}
	}

	private String key(PartnerProductView.Edit e) {
		PartnerProductForm f = e.form();
		return e.productCode() + ":" + facts(e).hashCode() + ":" + List.of(f.images().stream().map(PartnerProductForm.Image::url).toList(), f.labels()).hashCode();
	}

	private Report make(PartnerProductView.Edit e) {
		List<byte[]> photos = new ArrayList<>(e.form().images().stream().limit(MAX_PHOTOS).map(i -> store.small(i.url(), PHOTO_SIDE).orElse(null)).filter(Objects::nonNull).toList());
		List<byte[]> labels = e.form().labels().stream().map(u -> store.small(u, LABEL_SIDE).orElse(null)).filter(Objects::nonNull).toList();
		int n = photos.size();
		photos.addAll(labels);
		String input = "<photos>" + (n == 0 ? "상품 사진 없음" : "사진 1~" + n + ": 상품 사진") + (labels.isEmpty() ? ", 라벨 사진 없음" : ", 사진 " + (n + 1) + "~" + photos.size() + ": 라벨 사진")
				+ "</photos>\n<product>\n" + facts(e) + "\n</product>\n<found>" + String.join(" / ", e.checks().stream().map(InspectCheck::title).toList())
				+ "</found>\n이 상품에서 승인하기 전에 확인할 점을 찾아 줘.";
		ReportJson a = photos.isEmpty() ? chat.ai().write(JOB, input, ReportJson.class) : chat.ai().see(JOB, photos, input, ReportJson.class);
		List<InspectCheck> checks = new ArrayList<>();
		for (IssueJson i : a.issues() == null ? List.<IssueJson>of() : a.issues()) {
			String title = i == null ? "" : DraftService.plain(i.title(), 40);
			if (title.isEmpty() || !AREAS.containsKey(i.area()) || checks.size() == MAX_ISSUES || checks.stream().anyMatch(c -> c.title().equals(title))) {
				continue;
			}
			checks.add(new InspectCheck(i.area(), true, title, blank(DraftService.plain(i.detail(), 120)), blank(DraftService.plain(i.fix(), 80)), true));
		}
		return new Report(false, n == 0 ? null : blank(DraftService.plain(a.seen(), 60)), n, labels.size(), checks);
	}

	/** AI에 보낼 상품 정보. 사람 이름과 전화번호가 든 A/S 칸은 보내지 않음 */
	private String facts(PartnerProductView.Edit e) {
		PartnerProductForm f = e.form();
		Map<String, String> names = products.codeNames();
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("category", names.getOrDefault("CATEGORY:" + f.categoryCode(), f.categoryCode()));
		m.put("productName", text(f.productName(), 200));
		m.put("gender", f.gender());
		m.put("listPrice", f.listPrice());
		m.put("salePrice", f.salePrice());
		m.put("colors", f.colors().stream().map(c -> text(c.name(), 50)).toList());
		m.put("sizes", f.sizes().stream().map(s -> text(s.label(), 20)).toList());
		m.put("materials", f.materials().stream().map(x -> names.getOrDefault("PART:" + x.part(), x.part()) + " " + names.getOrDefault("MATERIAL:" + x.materialCode(), x.materialCode())
				+ (x.ratio() == null ? "" : " " + x.ratio().stripTrailingZeros().toPlainString() + "%")).toList());
		m.put("cares", f.cares().values().stream().map(c -> names.getOrDefault("CARE:" + c, c)).toList());
		PartnerProductForm.Notice n = f.notice();
		if (n != null) {
			Map<String, Object> x = new LinkedHashMap<>();
			x.put("종류", n.itemKind());
			x.put("소재", n.materialText());
			x.put("색상", n.colorText());
			x.put("치수", n.sizeText());
			x.put("제조자", n.manufacturerName());
			x.put("수입자", n.importerName());
			x.put("제조국", n.madeIn());
			x.put("취급 시 주의사항", n.careText());
			x.put("제조연월", n.manufacturedYm());
			x.put("주요 사양", n.specText());
			x.values().removeIf(Objects::isNull);
			x.replaceAll((k, v) -> text((String) v, 300));
			m.put("notice", x);
		}
		m.put("detail", text(HtmlUtils.htmlUnescape(f.detailHtml() == null ? "" : f.detailHtml().replaceAll("<[^>]*>", " ")).replaceAll("\\s+", " "), 2000));
		return json.writeValueAsString(m);
	}

	private static String text(String s, int max) {
		return DraftService.clean(s, max);
	}

	private static String blank(String s) {
		return s == null || s.isBlank() ? null : s;
	}

	private static String areas() {
		StringBuilder sb = new StringBuilder("<areas>\n");
		AREAS.forEach((k, v) -> sb.append(k).append('=').append(v).append('\n'));
		return sb.append("</areas>\n").toString();
	}
}
