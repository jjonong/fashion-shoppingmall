package com.fashionmall.product.domain;

import java.time.LocalDateTime;

/** [상품 정보 고시] product_notice 테이블 한 행 */
public class ProductNotice {

	private String productCode; // 상품 코드
	private String noticeType; // 고시 유형
	private String itemKind; // 종류
	private String materialText; // 소재
	private String colorText; // 색상
	private String sizeText; // 치수
	private String weightText; // 중량
	private String manufacturerName; // 제조자 이름
	private String importerName; // 수입자 이름
	private String madeIn; // 제조국
	private String careText; // 취급 시 주의사항
	private String manufacturedYm; // 제조연월
	private String specText; // 주요 사양
	private String isWarrantyCard; // 보증서 제공 여부
	private String qualityWarranty; // 품질보증기준
	private String asManagerName; // A/S 책임자 이름
	private String asPhone; // A/S 전화번호
	private String createdBy; // 등록자
	private String updatedBy; // 수정자
	private LocalDateTime createdAt; // 등록일시
	private LocalDateTime updatedAt; // 수정일시

	public String getProductCode() {
		return productCode;
	}

	public void setProductCode(String productCode) {
		this.productCode = productCode;
	}

	public String getNoticeType() {
		return noticeType;
	}

	public void setNoticeType(String noticeType) {
		this.noticeType = noticeType;
	}

	public String getItemKind() {
		return itemKind;
	}

	public void setItemKind(String itemKind) {
		this.itemKind = itemKind;
	}

	public String getMaterialText() {
		return materialText;
	}

	public void setMaterialText(String materialText) {
		this.materialText = materialText;
	}

	public String getColorText() {
		return colorText;
	}

	public void setColorText(String colorText) {
		this.colorText = colorText;
	}

	public String getSizeText() {
		return sizeText;
	}

	public void setSizeText(String sizeText) {
		this.sizeText = sizeText;
	}

	public String getWeightText() {
		return weightText;
	}

	public void setWeightText(String weightText) {
		this.weightText = weightText;
	}

	public String getManufacturerName() {
		return manufacturerName;
	}

	public void setManufacturerName(String manufacturerName) {
		this.manufacturerName = manufacturerName;
	}

	public String getImporterName() {
		return importerName;
	}

	public void setImporterName(String importerName) {
		this.importerName = importerName;
	}

	public String getMadeIn() {
		return madeIn;
	}

	public void setMadeIn(String madeIn) {
		this.madeIn = madeIn;
	}

	public String getCareText() {
		return careText;
	}

	public void setCareText(String careText) {
		this.careText = careText;
	}

	public String getManufacturedYm() {
		return manufacturedYm;
	}

	public void setManufacturedYm(String manufacturedYm) {
		this.manufacturedYm = manufacturedYm;
	}

	public String getSpecText() {
		return specText;
	}

	public void setSpecText(String specText) {
		this.specText = specText;
	}

	public String getIsWarrantyCard() {
		return isWarrantyCard;
	}

	public void setIsWarrantyCard(String isWarrantyCard) {
		this.isWarrantyCard = isWarrantyCard;
	}

	public String getQualityWarranty() {
		return qualityWarranty;
	}

	public void setQualityWarranty(String qualityWarranty) {
		this.qualityWarranty = qualityWarranty;
	}

	public String getAsManagerName() {
		return asManagerName;
	}

	public void setAsManagerName(String asManagerName) {
		this.asManagerName = asManagerName;
	}

	public String getAsPhone() {
		return asPhone;
	}

	public void setAsPhone(String asPhone) {
		this.asPhone = asPhone;
	}

	public String getCreatedBy() {
		return createdBy;
	}

	public void setCreatedBy(String createdBy) {
		this.createdBy = createdBy;
	}

	public String getUpdatedBy() {
		return updatedBy;
	}

	public void setUpdatedBy(String updatedBy) {
		this.updatedBy = updatedBy;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

	public LocalDateTime getUpdatedAt() {
		return updatedAt;
	}

	public void setUpdatedAt(LocalDateTime updatedAt) {
		this.updatedAt = updatedAt;
	}

}
