package com.fashionmall.product.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** [상품 실측] product_size_measure 테이블 한 행 */
public class ProductSizeMeasure {

	private String productCode; // 상품 코드
	private Integer sizeNo; // 사이즈 번호
	private String measureItemCode; // 실측 항목 코드
	private BigDecimal measureValue; // 실측값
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

	public Integer getSizeNo() {
		return sizeNo;
	}

	public void setSizeNo(Integer sizeNo) {
		this.sizeNo = sizeNo;
	}

	public String getMeasureItemCode() {
		return measureItemCode;
	}

	public void setMeasureItemCode(String measureItemCode) {
		this.measureItemCode = measureItemCode;
	}

	public BigDecimal getMeasureValue() {
		return measureValue;
	}

	public void setMeasureValue(BigDecimal measureValue) {
		this.measureValue = measureValue;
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
