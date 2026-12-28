package com.fashionmall.chat.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.fashionmall.chat.dto.ChatTurn;
import com.fashionmall.community.service.ReviewService;
import com.fashionmall.product.dto.ProductCard;
import com.fashionmall.product.dto.ProductSearch;
import com.fashionmall.product.mapper.ProductMapper;
import com.fashionmall.product.service.ProductService;

import tools.jackson.databind.json.JsonMapper;

/**
 * 쇼핑 도우미 (AI 챗봇). AI는 말만 만들고, 보여 줄 상품의 이름·가격·판매 여부는 서버가 DB에서 다시 읽는다.
 * AI를 기다리는 동안 DB 연결을 잡고 있지 않게 트랜잭션을 걸지 않는다(조회마다 따로).
 */
@Service
public class ChatService {

	private static final Logger log = LoggerFactory.getLogger(ChatService.class);

	public static final int MAX_CARDS = 4;
	/** AI에 함께 보내는 앞선 대화 수 (길어질수록 요금이 늘어서) */
	static final int HISTORY = 8;

	private final ProductService productService;
	private final ReviewService reviewService;
	private final ProductMapper productMapper;
	private final TasteFinder tasteFinder;
	private final ChatAi ai; // null이면 꺼짐

	/** @param model demo(연습용 응답, 연습용 기능이 꺼진 서버에서는 도우미도 끔) · off · Claude 모델 이름 */
	public ChatService(ProductService productService, ReviewService reviewService, ProductMapper productMapper, TasteFinder tasteFinder, JsonMapper json,
			@Value("${fashionmall.chat.model:off}") String model, @Value("${fashionmall.demo.enabled:false}") boolean demo,
			@Value("${anthropic.api-key:}") String apiKey, @Value("${anthropic.base-url:}") String baseUrl) {
		this.productService = productService;
		this.reviewService = reviewService;
		this.productMapper = productMapper;
		this.tasteFinder = tasteFinder;
		this.ai = switch (model.strip()) {
			case "", "off" -> null;
			case "demo" -> demo ? new DemoChatAi() : null;
			default -> new ClaudeChatAi(model.strip(), apiKey.strip(), baseUrl.strip(), json);
		};
	}

	public boolean enabled() {
		return ai != null;
	}

	/** 꺼져 있으면 null */
	ChatAi ai() {
		return ai;
	}

	public boolean demo() {
		return ai != null && ai.demo();
	}

	/**
	 * @param memberId    로그인 회원 (비회원이면 null)
	 * @param pageProduct 보고 있는 상품 코드 (없으면 null)
	 * @throws ChatAiException 답을 만들지 못함
	 */
	public ChatTurn ask(String memberId, List<ChatTurn> history, String question, String pageProduct) {
		List<ChatTurn> recent = history.subList(Math.max(0, history.size() - HISTORY), history.size());
		ChatTools tools = new ChatTools(productService, reviewService,
				ChatCatalog.of(productMapper.findCategories(), productMapper.findStdColors(), productMapper.findStdMaterials()), memberId, tasteFinder);
		ChatAi.Answer a = ai.answer(recent, new ChatTurn(maskPersonal(question), pageProduct, null, List.of()), tools);

		// 이번에 찾았거나 앞에서 보여 준 상품만 (AI가 지어낸 코드는 버림)
		Set<String> known = new HashSet<>(tools.seen());
		recent.forEach(t -> t.shown().forEach(s -> known.add(s.productCode())));
		List<String> codes = a.productCodes().stream().distinct().filter(known::contains).limit(MAX_CARDS).toList();
		if (codes.size() < a.productCodes().size()) {
			log.info("쇼핑 도우미: 보여 줄 수 없는 상품 코드 {}개를 뺌", a.productCodes().size() - codes.size());
		}
		List<ChatTurn.Shown> shown = cards(codes, null).stream().map(c -> new ChatTurn.Shown(c.getProductCode(), c.getProductName())).toList();
		return new ChatTurn(maskPersonal(question), pageProduct, a.text().replace("**", "").strip(), shown);
	}

	/** 지금 값으로 상품 카드 (판매가 끝난 상품은 빠짐, 준 순서대로) */
	public List<ProductCard> cards(List<String> codes, String memberId) {
		if (codes.isEmpty()) {
			return List.of();
		}
		ProductSearch c = new ProductSearch();
		c.setCodes(codes);
		c.setSize(codes.size());
		List<ProductCard> cards = new ArrayList<>(productService.cards(c, memberId));
		cards.sort(Comparator.comparingInt(x -> codes.indexOf(x.getProductCode())));
		return cards;
	}

	/** 고객이 실수로 적은 이메일·전화번호·주문 번호·카드 번호는 외부 AI로 보내지도, 대화에 남기지도 않음 (상품 코드 7자리·가격·치수는 그대로) */
	static String maskPersonal(String s) {
		return s.replaceAll("[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+", "(이메일)")
				.replaceAll("(?<!\\d)0\\d{1,2}[ .-]?\\d{3,4}[ .-]?\\d{4}(?!\\d)|\\d(?:-?\\d){8,}|(?<!\\d)\\d{4}(?: \\d{4}){3}(?!\\d)", "(번호)");
	}
}
