package com.fashionmall.product.dto;

import java.util.ArrayList;
import java.util.List;

/**
 * 상품 목록 검색 조건 (상품 목록 화면의 주소 파라미터와 이름이 같음).
 * 예: /products?category=OUTER&amp;gender=WOMEN&amp;color=BLACK&amp;sort=low
 */
public class ProductSearch {

	/** 정렬: 신상품순(판매 시작일시) · 인기순(찜 수) · 낮은 가격순 · 높은 가격순 · 리뷰 많은순 */
	public static final String[][] SORTS = { { "new", "신상품순" }, { "popular", "인기순" }, { "low", "낮은 가격순" }, { "high", "높은 가격순" }, { "review", "리뷰 많은순" } };
	/** 가격대(판매가 기준, 원): 코드 = 최소-최대 */
	public static final String[][] PRICES = { { "0-50000", "~ 50,000" }, { "50000-100000", "50,000 ~ 100,000" }, { "100000-300000", "100,000 ~ 300,000" }, { "300000-", "300,000 ~" } };

	private String category; // 카테고리 코드(어느 단계든, 하위 카테고리 포함)
	private String gender; // WOMEN/MEN (남녀공용 UNISEX는 양쪽에 나옴)
	private List<String> color = new ArrayList<>(); // 표준 색상 코드(상품 컬러 중 하나라도)
	private List<String> material = new ArrayList<>(); // 표준 소재 코드
	private List<String> price = new ArrayList<>(); // 가격대 코드
	private String exclusive; // Y면 단독 상품만
	private String sort = "new";
	private int page = 1;
	private int size = 40;


	/** 가격대 한 구간: 판매가 min 이상 max 미만 (max가 null이면 위로 끝 없음) */
	public record PriceRange(long min, Long max) {
	}

	/** 고른 가격대 코드(예: 50000-100000)를 구간으로. 형식이 틀린 코드는 버림 */
	public List<PriceRange> getPriceRanges() {
		List<PriceRange> ranges = new ArrayList<>();
		for (String p : price) {
			java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(\\d{1,9})-(\\d{1,9})?$").matcher(p == null ? "" : p);
			if (m.matches()) {
				ranges.add(new PriceRange(Long.parseLong(m.group(1)), m.group(2) == null ? null : Long.parseLong(m.group(2))));
			}
		}
		return ranges;
	}

	public int getOffset() {
		return (Math.max(page, 1) - 1) * size;
	}

	public boolean isFiltered() {
		return !color.isEmpty() || !material.isEmpty() || !price.isEmpty();
	}

	public String getCategory() {
		return category;
	}

	public void setCategory(String category) {
		this.category = category;
	}

	public String getGender() {
		return gender;
	}

	public void setGender(String gender) {
		this.gender = gender;
	}

	public List<String> getColor() {
		return color;
	}

	public void setColor(List<String> color) {
		this.color = color;
	}

	public List<String> getMaterial() {
		return material;
	}

	public void setMaterial(List<String> material) {
		this.material = material;
	}

	public List<String> getPrice() {
		return price;
	}

	public void setPrice(List<String> price) {
		this.price = price;
	}

	public String getExclusive() {
		return exclusive;
	}

	public void setExclusive(String exclusive) {
		this.exclusive = exclusive;
	}

	public String getSort() {
		return sort;
	}

	public void setSort(String sort) {
		this.sort = sort;
	}

	public int getPage() {
		return page;
	}

	public void setPage(int page) {
		this.page = page;
	}

	public int getSize() {
		return size;
	}

	public void setSize(int size) {
		this.size = size;
	}

}
