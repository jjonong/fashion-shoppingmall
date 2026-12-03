package com.fashionmall.product.domain;

import java.time.LocalDateTime;

/** [실측 항목] product_measure_item 테이블 한 행 */
public class ProductMeasureItem {

	private String measureItemCode; // 실측 항목 코드
	private String measureItemName; // 실측 항목 이름
	private String itemType; // 품목 유형
	private String measureGuide; // 측정 방법
	private Integer sortOrder = 0; // 정렬 순서 (DB 기본값)
	private String isActive = "Y"; // 사용 여부 (DB 기본값)
	private String createdBy; // 등록자
	private String updatedBy; // 수정자
	private LocalDateTime createdAt; // 등록일시
	private LocalDateTime updatedAt; // 수정일시

	public String getMeasureItemCode() {
		return measureItemCode;
	}

	public void setMeasureItemCode(String measureItemCode) {
		this.measureItemCode = measureItemCode;
	}

	public String getMeasureItemName() {
		return measureItemName;
	}

	public void setMeasureItemName(String measureItemName) {
		this.measureItemName = measureItemName;
	}

	public String getItemType() {
		return itemType;
	}

	public void setItemType(String itemType) {
		this.itemType = itemType;
	}

	public String getMeasureGuide() {
		return measureGuide;
	}

	public void setMeasureGuide(String measureGuide) {
		this.measureGuide = measureGuide;
	}

	public Integer getSortOrder() {
		return sortOrder;
	}

	public void setSortOrder(Integer sortOrder) {
		this.sortOrder = sortOrder;
	}

	public String getIsActive() {
		return isActive;
	}

	public void setIsActive(String isActive) {
		this.isActive = isActive;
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
