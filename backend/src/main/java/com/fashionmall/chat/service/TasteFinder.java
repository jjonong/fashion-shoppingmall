package com.fashionmall.chat.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.fashionmall.chat.mapper.TasteMapper;
import com.fashionmall.member.domain.Style;
import com.fashionmall.member.mapper.MemberMapper;
import com.fashionmall.product.dto.ProductCard;
import com.fashionmall.product.dto.ProductSearch;
import com.fashionmall.product.service.ProductService;

/** 취향이 비슷한 회원들이 많이 찾은 상품 (취향 추천 화면과 쇼핑 도우미가 같이 씀). AI를 부르지 않음 */
@Service
public class TasteFinder {

	/** 이만큼은 찾은 상품만: 한 사람의 찜이나 구매가 드러나지 않게 */
	static final int MIN_PEOPLE = 2;
	private static final int POOL = 100;

	/** @param people 취향이 겹치는 회원 중 찜하거나 산 회원 수 */
	public record Found(ProductCard product, long people) {
	}

	private final TasteMapper mapper;
	private final MemberMapper memberMapper;
	private final ProductService productService;

	public TasteFinder(TasteMapper mapper, MemberMapper memberMapper, ProductService productService) {
		this.mapper = mapper;
		this.memberMapper = memberMapper;
		this.productService = productService;
	}

	public List<Style> styles() {
		return memberMapper.findActiveStyles();
	}

	public List<Style> mine(String memberId) {
		return memberId == null ? List.of() : mapper.findMemberStyles(memberId);
	}

	/**
	 * 지금 살 수 있는 상품만, 많이 찾은 순
	 *
	 * @param where 더 거를 조건 (카테고리·성별·가격…)
	 */
	public List<Found> find(List<String> styles, String memberId, ProductSearch where, int max) {
		if (styles.isEmpty()) {
			return List.of();
		}
		Map<String, Long> people = new LinkedHashMap<>();
		mapper.findByTaste(styles, memberId, MIN_PEOPLE, POOL).forEach(w -> people.put(w.productCode(), w.people()));
		if (people.isEmpty()) {
			return List.of();
		}
		List<String> order = List.copyOf(people.keySet());
		where.setCodes(order);
		where.setSize(POOL);
		List<ProductCard> cards = new ArrayList<>(productService.cards(where, memberId));
		cards.sort(Comparator.comparingInt(c -> order.indexOf(c.getProductCode())));
		List<Found> out = new ArrayList<>();
		for (ProductCard c : cards) {
			if (out.size() == max) {
				break;
			}
			if (productService.inStock(c.getProductCode())) {
				out.add(new Found(c, people.get(c.getProductCode())));
			}
		}
		return out;
	}

	/** 취향이 겹치는 회원들이 많이 찾는 종류·브랜드·컬러 */
	Map<String, Object> trends(List<String> styles, String memberId) {
		Map<String, Object> m = new LinkedHashMap<>();
		m.put("categories", mapper.findTrends(styles, memberId, "CATEGORY", MIN_PEOPLE));
		m.put("brands", mapper.findTrends(styles, memberId, "BRAND", MIN_PEOPLE));
		m.put("colors", mapper.findTrends(styles, memberId, "COLOR", MIN_PEOPLE));
		return m;
	}
}
