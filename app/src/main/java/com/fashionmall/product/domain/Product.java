package com.fashionmall.product.domain;

import java.time.LocalDateTime;

/** [상품] product 테이블 한 행 */
public class Product {

	private String productCode; // 상품 코드
	private String brandId; // 브랜드 아이디
	private String categoryCode; // 카테고리 코드
	private String styleNo; // 브랜드 품번
	private String gender; // 성별
	private String listImageUrl; // 목록 이미지
	private String productName; // 상품 이름
	private Long listPrice; // 정가
	private Long salePrice; // 판매가
	private String isExclusive = "N"; // 단독 여부 (DB 기본값)
	private String inspectStatus = "PENDING"; // 검수 상태 (DB 기본값)
	private LocalDateTime inspectApprovedAt; // 검수 승인일시
	private String status = "ACTIVE"; // 상태 (DB 기본값)
	private LocalDateTime saleStartedAt; // 판매 시작일시
	private LocalDateTime endedAt; // 판매 종료일시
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

	public String getBrandId() {
		return brandId;
	}

	public void setBrandId(String brandId) {
		this.brandId = brandId;
	}

	public String getCategoryCode() {
		return categoryCode;
	}

	public void setCategoryCode(String categoryCode) {
		this.categoryCode = categoryCode;
	}

	public String getStyleNo() {
		return styleNo;
	}

	public void setStyleNo(String styleNo) {
		this.styleNo = styleNo;
	}

	public String getGender() {
		return gender;
	}

	public void setGender(String gender) {
		this.gender = gender;
	}

	public String getListImageUrl() {
		return listImageUrl;
	}

	public void setListImageUrl(String listImageUrl) {
		this.listImageUrl = listImageUrl;
	}

	public String getProductName() {
		return productName;
	}

	public void setProductName(String productName) {
		this.productName = productName;
	}

	public Long getListPrice() {
		return listPrice;
	}

	public void setListPrice(Long listPrice) {
		this.listPrice = listPrice;
	}

	public Long getSalePrice() {
		return salePrice;
	}

	public void setSalePrice(Long salePrice) {
		this.salePrice = salePrice;
	}

	public String getIsExclusive() {
		return isExclusive;
	}

	public void setIsExclusive(String isExclusive) {
		this.isExclusive = isExclusive;
	}

	public String getInspectStatus() {
		return inspectStatus;
	}

	public void setInspectStatus(String inspectStatus) {
		this.inspectStatus = inspectStatus;
	}

	public LocalDateTime getInspectApprovedAt() {
		return inspectApprovedAt;
	}

	public void setInspectApprovedAt(LocalDateTime inspectApprovedAt) {
		this.inspectApprovedAt = inspectApprovedAt;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
	}

	public LocalDateTime getSaleStartedAt() {
		return saleStartedAt;
	}

	public void setSaleStartedAt(LocalDateTime saleStartedAt) {
		this.saleStartedAt = saleStartedAt;
	}

	public LocalDateTime getEndedAt() {
		return endedAt;
	}

	public void setEndedAt(LocalDateTime endedAt) {
		this.endedAt = endedAt;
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
