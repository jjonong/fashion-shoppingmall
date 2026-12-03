package com.fashionmall.product.domain;

import java.time.LocalDateTime;

/** [표준 세탁 기호] product_std_care 테이블 한 행 */
public class ProductStdCare {

	private String careCode; // 표준 세탁 기호 코드
	private String careGroupType; // 세탁 분류 유형
	private String careName; // 세탁 기호 이름
	private String iconUrl; // 세탁 기호 아이콘 주소
	private Integer sortOrder = 0; // 정렬 순서 (DB 기본값)
	private String isActive = "Y"; // 사용 여부 (DB 기본값)
	private String createdBy; // 등록자
	private String updatedBy; // 수정자
	private LocalDateTime createdAt; // 등록일시
	private LocalDateTime updatedAt; // 수정일시

	public String getCareCode() {
		return careCode;
	}

	public void setCareCode(String careCode) {
		this.careCode = careCode;
	}

	public String getCareGroupType() {
		return careGroupType;
	}

	public void setCareGroupType(String careGroupType) {
		this.careGroupType = careGroupType;
	}

	public String getCareName() {
		return careName;
	}

	public void setCareName(String careName) {
		this.careName = careName;
	}

	public String getIconUrl() {
		return iconUrl;
	}

	public void setIconUrl(String iconUrl) {
		this.iconUrl = iconUrl;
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
