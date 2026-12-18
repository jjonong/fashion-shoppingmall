package com.fashionmall.product.dto;

import java.util.List;

import com.fashionmall.common.web.Link;
import com.fashionmall.product.domain.ProductCategory;
import com.fashionmall.product.domain.ProductStdColor;
import com.fashionmall.product.domain.ProductStdMaterial;

/** 상품 목록 화면 값 */
public class ProductListPage {

	private List<ProductCard> items;
	private int total; // 조건에 맞는 상품 수
	private String title; // 제목(카테고리 이름 또는 전체 상품)
	private List<ProductCategory> path; // 카테고리 경로(최상위 → 선택)
	private List<CategoryNode> categoryNav; // 카테고리 메뉴 (전체 트리, ＋로 펼침)
	private List<Link> genderLinks;
	private List<Link> sortLinks;
	private List<Link> pageLinks;
	private List<ProductStdColor> colors; // 색상 거르기 보기
	private List<ProductStdMaterial> materials; // 소재 거르기 보기
	private String[][] prices; // 가격 빠른 선택
	private PriceBounds priceBounds; // 가격 슬라이더 양 끝
	private ProductSearch cond; // 지금 조건
	private String resetUrl; // 색상·가격·소재 거르기만 지운 주소

	public List<ProductCard> getItems() {
		return items;
	}

	public void setItems(List<ProductCard> items) {
		this.items = items;
	}

	public int getTotal() {
		return total;
	}

	public void setTotal(int total) {
		this.total = total;
	}

	public String getTitle() {
		return title;
	}

	public void setTitle(String title) {
		this.title = title;
	}

	public List<ProductCategory> getPath() {
		return path;
	}

	public void setPath(List<ProductCategory> path) {
		this.path = path;
	}

	public List<CategoryNode> getCategoryNav() {
		return categoryNav;
	}

	public void setCategoryNav(List<CategoryNode> categoryNav) {
		this.categoryNav = categoryNav;
	}

	public List<Link> getGenderLinks() {
		return genderLinks;
	}

	public void setGenderLinks(List<Link> genderLinks) {
		this.genderLinks = genderLinks;
	}

	public List<Link> getSortLinks() {
		return sortLinks;
	}

	public void setSortLinks(List<Link> sortLinks) {
		this.sortLinks = sortLinks;
	}

	public List<Link> getPageLinks() {
		return pageLinks;
	}

	public void setPageLinks(List<Link> pageLinks) {
		this.pageLinks = pageLinks;
	}

	public List<ProductStdColor> getColors() {
		return colors;
	}

	public void setColors(List<ProductStdColor> colors) {
		this.colors = colors;
	}

	public List<ProductStdMaterial> getMaterials() {
		return materials;
	}

	public void setMaterials(List<ProductStdMaterial> materials) {
		this.materials = materials;
	}

	public PriceBounds getPriceBounds() {
		return priceBounds;
	}

	public void setPriceBounds(PriceBounds priceBounds) {
		this.priceBounds = priceBounds;
	}

	public String[][] getPrices() {
		return prices;
	}

	public void setPrices(String[][] prices) {
		this.prices = prices;
	}

	public ProductSearch getCond() {
		return cond;
	}

	public void setCond(ProductSearch cond) {
		this.cond = cond;
	}

	public String getResetUrl() {
		return resetUrl;
	}

	public void setResetUrl(String resetUrl) {
		this.resetUrl = resetUrl;
	}
}
