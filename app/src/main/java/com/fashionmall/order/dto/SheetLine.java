package com.fashionmall.order.dto;

/**
 * 주문서 한 줄: 장바구니 줄과 같은 상품·옵션의 지금 값 + 쿠폰 대상·수수료율을 정하는 카테고리·입점사.
 * 매퍼가 채우고 서비스가 상태(살 수 있는지)·사진을 정한다.
 */
public class SheetLine extends CartLine {

	private String categoryCode;
	private String sellerId;

	public String getCategoryCode() { return categoryCode; }
	public void setCategoryCode(String categoryCode) { this.categoryCode = categoryCode; }
	public String getSellerId() { return sellerId; }
	public void setSellerId(String sellerId) { this.sellerId = sellerId; }
}
