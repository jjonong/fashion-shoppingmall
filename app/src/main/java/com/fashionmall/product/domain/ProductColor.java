package com.fashionmall.product.domain;

import java.time.LocalDateTime;

/** [상품 컬러] product_color 테이블 한 행 */
public class ProductColor {

	private String productCode; // 상품 코드
	private Integer colorNo; // 컬러 번호
	private String brandColorName; // 브랜드 색상 이름
	private String colorCode; // 표준 색상 코드
	private Integer sortOrder = 0; // 정렬 순서 (DB 기본값)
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

	public Integer getColorNo() {
		return colorNo;
	}

	public void setColorNo(Integer colorNo) {
		this.colorNo = colorNo;
	}

	public String getBrandColorName() {
		return brandColorName;
	}

	public void setBrandColorName(String brandColorName) {
		this.brandColorName = brandColorName;
	}

	public String getColorCode() {
		return colorCode;
	}

	public void setColorCode(String colorCode) {
		this.colorCode = colorCode;
	}

	public Integer getSortOrder() {
		return sortOrder;
	}

	public void setSortOrder(Integer sortOrder) {
		this.sortOrder = sortOrder;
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
