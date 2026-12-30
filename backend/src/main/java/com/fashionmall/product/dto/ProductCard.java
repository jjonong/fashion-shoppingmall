package com.fashionmall.product.dto;

import java.math.BigDecimal;
import java.util.List;

/** 상품 목록·메인의 상품 카드 한 장 */
public class ProductCard {

	private String productCode;
	private String brandId;
	private String brandNameEn; // 브랜드 영문명
	private String productName;
	private long listPrice; // 정가
	private long salePrice; // 판매가
	private int discountRate; // 할인율(%): (정가 - 판매가) / 정가, 반올림
	private boolean exclusive; // 단독
	private String imageUrl; // 목록 이미지
	private String bgColor; // 이미지 뒤 배경: 대표 컬러의 표준 색상
	private List<String> colors = List.of(); // 상품 컬러의 표준 색상값(목록의 색상 점), 목록 조회에서만 채움
	private BigDecimal ratingAvg; // 평균 별점
	private int reviewCount;
	private int likeCount;
	private boolean liked; // 보는 회원이 찜했는지 (비회원이면 false)
	private String rootCategory; // 최상위 카테고리 코드(메인 BEST 탭)

	public String getProductCode() {
		return productCode;
	}

	public void setProductCode(String productCode) {
		this.productCode = productCode;
	}

	public String getBrandId() {
		return brandId;
	}

	public void setBrandId(String brandId) {
		this.brandId = brandId;
	}

	public String getBrandNameEn() {
		return brandNameEn;
	}

	public void setBrandNameEn(String brandNameEn) {
		this.brandNameEn = brandNameEn;
	}

	public String getProductName() {
		return productName;
	}

	public void setProductName(String productName) {
		this.productName = productName;
	}

	public long getListPrice() {
		return listPrice;
	}

	public void setListPrice(long listPrice) {
		this.listPrice = listPrice;
	}

	public long getSalePrice() {
		return salePrice;
	}

	public void setSalePrice(long salePrice) {
		this.salePrice = salePrice;
	}

	public int getDiscountRate() {
		return discountRate;
	}

	public void setDiscountRate(int discountRate) {
		this.discountRate = discountRate;
	}

	public boolean isExclusive() {
		return exclusive;
	}

	public void setExclusive(boolean exclusive) {
		this.exclusive = exclusive;
	}

	public String getImageUrl() {
		return imageUrl;
	}

	public void setImageUrl(String imageUrl) {
		this.imageUrl = imageUrl;
	}

	public String getBgColor() {
		return bgColor;
	}

	public void setBgColor(String bgColor) {
		this.bgColor = bgColor;
	}

	public List<String> getColors() {
		return colors;
	}

	/** SQL이 쉼표로 이어 준 색상값 → 목록 (표준 색상이 같은 컬러는 점 하나로) */
	public void setColorCsv(String colorCsv) {
		this.colors = colorCsv == null ? List.of() : List.of(colorCsv.split(",")).stream().distinct().toList();
	}

	public BigDecimal getRatingAvg() {
		return ratingAvg;
	}

	public void setRatingAvg(BigDecimal ratingAvg) {
		this.ratingAvg = ratingAvg;
	}

	public int getReviewCount() {
		return reviewCount;
	}

	public void setReviewCount(int reviewCount) {
		this.reviewCount = reviewCount;
	}

	public int getLikeCount() {
		return likeCount;
	}

	public void setLikeCount(int likeCount) {
		this.likeCount = likeCount;
	}

	public boolean isLiked() {
		return liked;
	}

	public void setLiked(boolean liked) {
		this.liked = liked;
	}

	public String getRootCategory() {
		return rootCategory;
	}

	public void setRootCategory(String rootCategory) {
		this.rootCategory = rootCategory;
	}

}
