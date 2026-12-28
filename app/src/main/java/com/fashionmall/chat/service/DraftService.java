package com.fashionmall.chat.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import com.fashionmall.brand.dto.PartnerProductForm;
import com.fashionmall.brand.dto.PartnerProductView;
import com.fashionmall.brand.dto.PartnerQuestionView;
import com.fashionmall.brand.dto.PartnerReviewView;
import com.fashionmall.brand.mapper.PartnerQuestionMapper;
import com.fashionmall.brand.mapper.PartnerReviewMapper;
import com.fashionmall.brand.service.PartnerException;
import com.fashionmall.brand.service.PartnerProductService;
import com.fashionmall.brand.web.PartnerUser;
import com.fashionmall.community.service.QuestionService;
import com.fashionmall.community.service.ReviewService;
import com.fashionmall.product.service.ProductService;

import tools.jackson.databind.json.JsonMapper;

/**
 * 브랜드 관리자 센터의 AI 초안: 상품 문의 답변, 리뷰 답글, 상품 설명. 초안만 돌려주고 저장하지 않는다(사람이 고쳐서 등록).
 * 문의·리뷰를 쓴 고객의 아이디와 체형은 보내지 않고 글 속 전화번호·이메일은 가린다. 비밀글은 개인 사정이 적힐 수 있어 AI에 보내지 않는다.
 */
@Service
public class DraftService {

	private static final int MAX_TEXT = 900;
	private static final int MAX_POINTS = 300;

	/** @param checks 등록 전에 사람이 확인할 것 */
	public record Draft(String text, List<String> checks, boolean demo) {
	}

	record ReplyJson(String text, List<String> checks) {
	}

	record SectionJson(String heading, String body) {
	}

	record DescriptionJson(String title, String intro, List<SectionJson> sections, List<String> checks) {
	}

	private static final Map<String, Object> CHECKS = Map.of("type", "array", "items", Map.of("type", "string"), "description", "사람이 확인할 것, 최대 3개");
	private static final ChatAi.Job REPLY = new ChatAi.Job("답변 초안", ChatPrompt.REPLY,
			Map.of("text", Map.of("type", "string", "description", "고객에게 보일 답글 초안"), "checks", CHECKS));
	private static final ChatAi.Job DESCRIPTION = new ChatAi.Job("상품 설명 초안", ChatPrompt.DESCRIPTION, Map.of(
			"title", Map.of("type", "string"), "intro", Map.of("type", "string"),
			"sections", Map.of("type", "array", "items", Map.of("type", "object",
					"properties", Map.of("heading", Map.of("type", "string"), "body", Map.of("type", "string")),
					"required", List.of("heading", "body"), "additionalProperties", false)),
			"checks", CHECKS));

	private final ChatService chat;
	private final ProductService productService;
	private final ReviewService reviewService;
	private final PartnerQuestionMapper questions;
	private final PartnerReviewMapper reviews;
	private final PartnerProductService products;
	private final JsonMapper json;

	public DraftService(ChatService chat, ProductService productService, ReviewService reviewService, PartnerQuestionMapper questions,
			PartnerReviewMapper reviews, PartnerProductService products, JsonMapper json) {
		this.chat = chat;
		this.productService = productService;
		this.reviewService = reviewService;
		this.questions = questions;
		this.reviews = reviews;
		this.products = products;
		this.json = json;
	}

	// ---------------------------------------------------------------- 문의 답변 · 리뷰 답글

	public Draft answer(PartnerUser user, String productCode, int questionNo) {
		PartnerQuestionView.Row q = questions.findOne(user.scope(null), productCode, questionNo);
		if (q == null) {
			throw new PartnerException.NotFound();
		}
		if ("Y".equals(q.isSecret())) {
			throw new PartnerException("비밀글은 고객의 개인 사정이 적힐 수 있어 AI 초안을 쓰지 않습니다. 직접 답변해 주세요.");
		}
		if (chat.demo()) {
			return new Draft("안녕하세요, " + q.brandNameEn() + "입니다. " + q.productName() + "에 관심 가져 주셔서 감사합니다. 문의하신 내용은 [확인 필요: 답변 내용]입니다.",
					List.of("연습용 초안입니다"), true);
		}
		StringBuilder in = new StringBuilder("<product>\n").append(facts(q.productCode(), q.brandNameEn(), q.productName())).append("\n</product>\n<past_answers>\n");
		for (PartnerQuestionView.Row p : questions.findPublicAnswers(productCode, 5)) {
			in.append("문의: ").append(clean(p.questionContent(), 300)).append("\n답변: ").append(clean(p.answerContent(), 400)).append("\n\n");
		}
		in.append("</past_answers>\n<customer_question type=\"").append(QuestionService.TYPES.get(q.questionType())).append("\">\n")
				.append(clean(q.questionContent(), 1000)).append("\n</customer_question>\n이 문의에 달 답변 초안을 써 줘.");
		return reply(in.toString());
	}

	public Draft reply(PartnerUser user, String orderNo, int itemNo) {
		PartnerReviewView.DraftRow r = reviews.findForDraft(user.scope(null), orderNo, itemNo);
		if (r == null) {
			throw new PartnerException.NotFound();
		}
		if (chat.demo()) {
			return new Draft("안녕하세요, " + r.brandNameEn() + "입니다. " + r.productName() + " 후기를 남겨 주셔서 감사합니다. "
					+ (r.rating() >= 4 ? "말씀해 주신 점을 잘 기억하겠습니다." : "불편하셨던 점은 [확인 필요: 안내할 내용]입니다."), List.of("연습용 초안입니다"), true);
		}
		String fit = List.of(r.sizeFitType() == null ? "" : "사이즈 " + ReviewService.SIZE_FIT.get(r.sizeFitType()),
				r.widthFitType() == null ? "" : ReviewService.WIDTH_FIT.get(r.widthFitType())).stream().filter(s -> !s.isEmpty()).collect(Collectors.joining(", "));
		return reply("<product>\n" + facts(r.productCode(), r.brandNameEn(), r.productName()) + "\n</product>\n<customer_review rating=\"" + r.rating()
				+ "/5\" fit=\"" + fit + "\">\n" + clean(r.content(), 2000) + "\n</customer_review>\n이 리뷰에 달 답글 초안을 써 줘.");
	}

	private Draft reply(String input) {
		ReplyJson a = ai().write(REPLY, input, ReplyJson.class);
		String text = plain(a.text(), MAX_TEXT);
		if (text.isEmpty()) {
			throw new ChatAiException("빈 답");
		}
		return new Draft(text, checks(a.checks()), false);
	}

	/** 상품 상세에서 누구나 보는 값. 판매 중지 등으로 고객에게 안 보이는 상품이면 이름만 */
	private String facts(String productCode, String brand, String name) {
		Map<String, Object> p = new ChatTools(productService, reviewService, null, null, null).run(ChatTools.DETAIL, Map.of("product_code", productCode));
		return json.writeValueAsString(p.containsKey("error") ? Map.of("brand", brand, "name", name) : p);
	}

	// ---------------------------------------------------------------- 상품 설명

	/**
	 * @param f      등록·수정 화면에 지금까지 넣은 값 (저장 전이라 빈 칸이 있을 수 있음)
	 * @param points 강조하고 싶은 점 (선택)
	 * @return text = 상세 본문 HTML (제목·본문 태그만)
	 */
	public Draft description(PartnerUser user, PartnerProductForm f, String points) {
		if (f == null || blank(f.productName()) || blank(f.categoryCode())) {
			throw new PartnerException("상품 이름과 카테고리를 먼저 넣어 주세요.");
		}
		String extra = points == null ? "" : points.strip();
		if (extra.length() > MAX_POINTS) {
			throw new PartnerException("강조할 점은 " + MAX_POINTS + "자까지 쓸 수 있습니다.");
		}
		Map<String, Object> facts = facts(user, f);
		if (chat.demo()) {
			return new Draft(html(new DescriptionJson(f.productName().strip(), "브랜드가 고른 소재와 색상으로 만든 상품입니다.",
					List.of(new SectionJson("상품 정보", facts.getOrDefault("materials", "소재를 넣으면 여기에 정리됩니다.").toString())), null)),
					List.of("연습용 초안입니다"), true);
		}
		DescriptionJson d = ai().write(DESCRIPTION, "<product>\n" + json.writeValueAsString(facts) + "\n</product>\n"
				+ (extra.isEmpty() ? "" : "<points>\n" + clean(extra, MAX_POINTS) + "\n</points>\n") + "상세 설명 초안을 써 줘.", DescriptionJson.class);
		if (blank(d.title()) || blank(d.intro())) {
			throw new ChatAiException("빈 답");
		}
		return new Draft(html(d), checks(d.checks()), false);
	}

	/** 코드를 이름으로 바꾼 값. 모르는 코드와 빈 칸은 뺌 */
	private Map<String, Object> facts(PartnerUser user, PartnerProductForm f) {
		Map<String, String> names = products.codeNames();
		Map<String, Object> m = new LinkedHashMap<>();
		products.refs(user).brands().stream().filter(b -> b.brandId().equals(f.brandId())).findFirst().map(PartnerProductView.BrandRef::brandNameEn)
				.ifPresent(b -> m.put("brand", b));
		m.put("name", clean(f.productName(), 200));
		put(m, "category", names.get("CATEGORY:" + f.categoryCode()));
		put(m, "gender", f.gender() == null ? null : Map.of("WOMEN", "여성", "MEN", "남성", "UNISEX", "남녀공용").get(f.gender()));
		put(m, "colors", list(f.colors()).map(PartnerProductForm.Color::name).filter(n -> !blank(n)).map(n -> clean(n, 50)).toList());
		List<PartnerProductForm.Size> sizes = list(f.sizes()).toList();
		put(m, "sizes", sizes.stream().map(PartnerProductForm.Size::label).filter(n -> !blank(n)).map(n -> clean(n, 20)).toList());
		put(m, "materials", list(f.materials()).filter(x -> names.containsKey("MATERIAL:" + x.materialCode()))
				.map(x -> names.getOrDefault("PART:" + x.part(), "") + " " + names.get("MATERIAL:" + x.materialCode()) + (x.ratio() == null ? "" : " " + x.ratio().toPlainString() + "%")).toList());
		put(m, "care", f.cares() == null ? List.of() : f.cares().values().stream().filter(Objects::nonNull).map(c -> names.get("CARE:" + c)).filter(Objects::nonNull).toList());
		put(m, "measurements_cm", list(f.measures()).filter(x -> x.size() != null && x.size() >= 0 && x.size() < sizes.size() && x.value() != null && names.containsKey("MEASURE:" + x.item()))
				.limit(200).map(x -> clean(sizes.get(x.size()).label(), 20) + " " + names.get("MEASURE:" + x.item()) + " " + x.value().toPlainString()).toList());
		return m;
	}

	private static String html(DescriptionJson d) {
		StringBuilder sb = new StringBuilder("<h3>").append(esc(d.title(), 60)).append("</h3><p>").append(esc(d.intro(), 500)).append("</p>");
		if (d.sections() != null) {
			d.sections().stream().filter(s -> s != null && !blank(s.heading()) && !blank(s.body())).limit(3)
					.forEach(s -> sb.append("<h3>").append(esc(s.heading(), 30)).append("</h3><p>").append(esc(s.body(), 500)).append("</p>"));
		}
		return sb.toString();
	}

	// ---------------------------------------------------------------- 공통

	private ChatAi ai() {
		if (chat.ai() == null) {
			throw new ChatAiException("꺼져 있음");
		}
		return chat.ai();
	}

	private static List<String> checks(List<String> in) {
		return in == null ? List.of() : in.stream().filter(s -> !blank(s)).map(s -> plain(s, 80)).limit(3).toList();
	}

	private static String esc(String s, int max) {
		return HtmlUtils.htmlEscape(plain(s, max), "UTF-8");
	}

	/** AI가 쓴 글에서 마크다운 강조를 빼고 길이를 맞춤 */
	static String plain(String s, int max) {
		// 한국어 답에 가끔 섞이는 한자를 뺌 (예: 1,000 原 원)
		String t = s == null ? "" : s.replace("**", "").replaceAll(" ?\\p{IsHan}+", "").strip();
		return t.length() <= max ? t : t.substring(0, max);
	}

	/** AI에 보낼 글: 개인정보를 가리고, 자료의 경계로 쓰는 꺾쇠를 뺌 */
	static String clean(String s, int max) {
		String t = s == null ? "" : ChatService.maskPersonal(s).replaceAll("[<>]", " ").strip();
		return t.length() <= max ? t : t.substring(0, max);
	}

	private static boolean blank(String s) {
		return s == null || s.isBlank();
	}

	private static <T> java.util.stream.Stream<T> list(List<T> l) {
		return l == null ? java.util.stream.Stream.empty() : new ArrayList<>(l).stream().filter(Objects::nonNull);
	}

	private static void put(Map<String, Object> m, String key, Object v) {
		if (v != null && !(v instanceof List<?> l && l.isEmpty())) {
			m.put(key, v);
		}
	}
}
