package com.fashionmall.benefit.domain;

import java.time.LocalDateTime;

/** [쿠폰 적용 대상] coupon_target 테이블 한 행 */
public class CouponTarget {

	private String couponCode; // 쿠폰 코드
	private Integer targetNo; // 대상 번호
	private String categoryCode; // 카테고리 코드
	private String productCode; // 상품 코드
	private String isExcluded = "N"; // 제외 여부 (DB 기본값)
	private String createdBy; // 등록자
	private String updatedBy; // 수정자
	private LocalDateTime createdAt; // 등록일시
	private LocalDateTime updatedAt; // 수정일시

	public String getCouponCode() {
		return couponCode;
	}

	public void setCouponCode(String couponCode) {
		this.couponCode = couponCode;
	}

	public Integer getTargetNo() {
		return targetNo;
	}

	public void setTargetNo(Integer targetNo) {
		this.targetNo = targetNo;
	}

	public String getCategoryCode() {
		return categoryCode;
	}

	public void setCategoryCode(String categoryCode) {
		this.categoryCode = categoryCode;
	}

	public String getProductCode() {
		return productCode;
	}

	public void setProductCode(String productCode) {
		this.productCode = productCode;
	}

	public String getIsExcluded() {
		return isExcluded;
	}

	public void setIsExcluded(String isExcluded) {
		this.isExcluded = isExcluded;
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
