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
	/** 가격 빠른 선택(판매가 기준, 원): 코드 = 최소-최대 (양 끝 포함) */
	public static final String[][] PRICES = { { "-50000", "~5만" }, { "50000-100000", "5~10만" }, { "100000-300000", "10~30만" }, { "300000-", "30만~" } };

	private List<String> codes = List.of(); // 이 상품 코드들만 (쇼핑 도우미가 고른 상품 카드, 주소로는 받지 않음)
	private String brand; // 브랜드 아이디 (브랜드관만)
	private String q; // 검색어 (검색 화면만, 정규화한 값: 공백 정리·영문 소문자)
	private String category; // 카테고리 코드(어느 단계든, 하위 카테고리 포함)
	private String gender; // WOMEN/MEN (남녀공용 UNISEX는 양쪽에 나옴)
	private List<String> color = new ArrayList<>(); // 표준 색상 코드(상품 컬러 중 하나라도)
	private List<String> material = new ArrayList<>(); // 표준 소재 코드
	private String price; // 가격 범위 "최소-최대" (한쪽은 비워도 됨, 예: 120000-350000, 300000-)
	private String exclusive; // Y면 단독 상품만
	private String sort = "new";
	private int page = 1;
	private int size = 40;


	/** 가격 범위: 판매가 min 이상 max 이하 (null이면 그쪽 끝 없음) */
	public record PriceRange(Long min, Long max) {
	}

	private static final java.util.regex.Pattern PRICE_PATTERN = java.util.regex.Pattern.compile("^(\\d{1,9})?-(\\d{1,9})?$");

	/** 주소의 가격 범위(예: 120000-350000)를 구간으로. 형식이 틀렸거나 양쪽 다 비면 null, 최소가 최대보다 크면 서로 바꿈 */
	public PriceRange getPriceRange() {
		java.util.regex.Matcher m = PRICE_PATTERN.matcher(price == null ? "" : price.trim());
		if (!m.matches() || (m.group(1) == null && m.group(2) == null)) {
			return null;
		}
		Long min = m.group(1) == null ? null : Long.valueOf(m.group(1));
		Long max = m.group(2) == null ? null : Long.valueOf(m.group(2));
		if (min != null && max != null && min > max) {
			return new PriceRange(max, min);
		}
		return new PriceRange(min, max);
	}

	/** 가격 범위만 뺀 같은 조건 (가격 슬라이더 양 끝 계산용) */
	public ProductSearch withoutPrice() {
		ProductSearch c = new ProductSearch();
		c.codes = codes;
		c.q = q;
		c.brand = brand;
		c.category = category;
		c.gender = gender;
		c.color = color;
		c.material = material;
		c.exclusive = exclusive;
		return c;
	}

	public int getOffset() {
		return (Math.max(page, 1) - 1) * size;
	}

	public boolean isFiltered() {
		return !color.isEmpty() || !material.isEmpty() || getPriceRange() != null;
	}

	/** 검색어 낱말 (공백으로 나눔, 최대 5개, LIKE 특수 문자 이스케이프): 낱말마다 상품 이름·브랜드·카테고리·소재·컬러 중 하나에 들어 있어야 함 */
	public List<String> getTerms() {
		if (q == null || q.isBlank()) {
			return List.of();
		}
		return java.util.Arrays.stream(q.strip().split("\\s+")).limit(5)
				.map(t -> t.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")).toList();
	}

	public List<String> getCodes() {
		return codes;
	}

	public void setCodes(List<String> codes) {
		this.codes = codes;
	}

	public String getBrand() {
		return brand;
	}

	public void setBrand(String brand) {
		this.brand = brand;
	}

	public String getQ() {
		return q;
	}

	public void setQ(String q) {
		this.q = q;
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

	public String getPrice() {
		return price;
	}

	public void setPrice(String price) {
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
