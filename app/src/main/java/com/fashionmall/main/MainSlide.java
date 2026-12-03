package com.fashionmall.main;

/** 메인 슬라이드 한 장 = 브랜드관 배너 이미지가 있는 브랜드 (배너·기획전 표는 아직 없음) */
public class MainSlide {

	private final String brandId;
	private final String typeLabel; // 브랜드 유형: DESIGNER BRAND / OWN BRAND / IMPORT BRAND
	private final String brandNameEn;
	private final String description;
	private final String imageUrl;

	public MainSlide(String brandId, String typeLabel, String brandNameEn, String description, String imageUrl) {
		this.brandId = brandId;
		this.typeLabel = typeLabel;
		this.brandNameEn = brandNameEn;
		this.description = description;
		this.imageUrl = imageUrl;
	}

	public String getBrandId() {
		return brandId;
	}

	public String getTypeLabel() {
		return typeLabel;
	}

	public String getBrandNameEn() {
		return brandNameEn;
	}

	public String getDescription() {
		return description;
	}

	public String getImageUrl() {
		return imageUrl;
	}
}
