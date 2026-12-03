package com.fashionmall.product.domain;

import java.time.LocalDateTime;

/** [상품 세탁 방법] product_care 테이블 한 행 */
public class ProductCare {

	private String productCode; // 상품 코드
	private String careGroupType; // 세탁 분류 유형
	private String careCode; // 표준 세탁 기호 코드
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

	public String getCareGroupType() {
		return careGroupType;
	}

	public void setCareGroupType(String careGroupType) {
		this.careGroupType = careGroupType;
	}

	public String getCareCode() {
		return careCode;
	}

	public void setCareCode(String careCode) {
		this.careCode = careCode;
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
