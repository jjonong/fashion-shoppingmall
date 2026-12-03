package com.fashionmall.brand.domain;

import java.time.LocalDateTime;

/** [브랜드] brand 테이블 한 행 */
public class Brand {

	private String brandId; // 브랜드 아이디
	private String sellerId; // 입점사 아이디
	private String brandNameKo; // 브랜드 한글명
	private String brandNameEn; // 브랜드 영문명
	private String brandType; // 브랜드 유형
	private String logoUrl; // 로고 이미지
	private String bannerImageUrl; // 배너 이미지
	private String description; // 소개
	private String asManagerName; // A/S 책임자 이름
	private String asPhone; // A/S 전화번호
	private String qualityWarranty; // 품질보증기준
	private String status = "ACTIVE"; // 상태 (DB 기본값)
	private LocalDateTime closedAt; // 퇴점일시
	private Integer likeCount = 0; // 찜 수 (DB 기본값)
	private String createdBy; // 등록자
	private String updatedBy; // 수정자
	private LocalDateTime createdAt; // 등록일시
	private LocalDateTime updatedAt; // 수정일시

	public String getBrandId() {
		return brandId;
	}

	public void setBrandId(String brandId) {
		this.brandId = brandId;
	}

	public String getSellerId() {
		return sellerId;
	}

	public void setSellerId(String sellerId) {
		this.sellerId = sellerId;
	}

	public String getBrandNameKo() {
		return brandNameKo;
	}

	public void setBrandNameKo(String brandNameKo) {
		this.brandNameKo = brandNameKo;
	}

	public String getBrandNameEn() {
		return brandNameEn;
	}

	public void setBrandNameEn(String brandNameEn) {
		this.brandNameEn = brandNameEn;
	}

	public String getBrandType() {
		return brandType;
	}

	public void setBrandType(String brandType) {
		this.brandType = brandType;
	}

	public String getLogoUrl() {
		return logoUrl;
	}

	public void setLogoUrl(String logoUrl) {
		this.logoUrl = logoUrl;
	}

	public String getBannerImageUrl() {
		return bannerImageUrl;
	}

	public void setBannerImageUrl(String bannerImageUrl) {
		this.bannerImageUrl = bannerImageUrl;
	}

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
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

	public String getQualityWarranty() {
		return qualityWarranty;
	}

	public void setQualityWarranty(String qualityWarranty) {
		this.qualityWarranty = qualityWarranty;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
	}

	public LocalDateTime getClosedAt() {
		return closedAt;
	}

	public void setClosedAt(LocalDateTime closedAt) {
		this.closedAt = closedAt;
	}

	public Integer getLikeCount() {
		return likeCount;
	}

	public void setLikeCount(Integer likeCount) {
		this.likeCount = likeCount;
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
