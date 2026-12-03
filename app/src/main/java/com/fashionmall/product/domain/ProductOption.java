package com.fashionmall.product.domain;

import java.time.LocalDateTime;

/** [상품 옵션] product_option 테이블 한 행 */
public class ProductOption {

	private String productCode; // 상품 코드
	private Integer optionNo; // 옵션 번호
	private Integer colorNo; // 컬러 번호
	private Integer sizeNo; // 사이즈 번호
	private Long extraPrice = 0L; // 추가 금액 (DB 기본값)
	private String status = "ACTIVE"; // 상태 (DB 기본값)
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

	public Integer getOptionNo() {
		return optionNo;
	}

	public void setOptionNo(Integer optionNo) {
		this.optionNo = optionNo;
	}

	public Integer getColorNo() {
		return colorNo;
	}

	public void setColorNo(Integer colorNo) {
		this.colorNo = colorNo;
	}

	public Integer getSizeNo() {
		return sizeNo;
	}

	public void setSizeNo(Integer sizeNo) {
		this.sizeNo = sizeNo;
	}

	public Long getExtraPrice() {
		return extraPrice;
	}

	public void setExtraPrice(Long extraPrice) {
		this.extraPrice = extraPrice;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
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
