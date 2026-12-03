package com.fashionmall.product.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** [상품 집계] product_stat 테이블 한 행 */
public class ProductStat {

	private String productCode; // 상품 코드
	private Integer likeCount = 0; // 찜 수 (DB 기본값)
	private Integer reviewCount = 0; // 리뷰 수 (DB 기본값)
	private Integer ratingSum = 0; // 별점 합계 (DB 기본값)
	private BigDecimal ratingAvg = new BigDecimal("0"); // 평균 별점 (DB 기본값)
	private Integer sizeSmallCount = 0; // 작아요 수 (DB 기본값)
	private Integer sizeTrueCount = 0; // 정사이즈 수 (DB 기본값)
	private Integer sizeLargeCount = 0; // 커요 수 (DB 기본값)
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

	public Integer getLikeCount() {
		return likeCount;
	}

	public void setLikeCount(Integer likeCount) {
		this.likeCount = likeCount;
	}

	public Integer getReviewCount() {
		return reviewCount;
	}

	public void setReviewCount(Integer reviewCount) {
		this.reviewCount = reviewCount;
	}

	public Integer getRatingSum() {
		return ratingSum;
	}

	public void setRatingSum(Integer ratingSum) {
		this.ratingSum = ratingSum;
	}

	public BigDecimal getRatingAvg() {
		return ratingAvg;
	}

	public void setRatingAvg(BigDecimal ratingAvg) {
		this.ratingAvg = ratingAvg;
	}

	public Integer getSizeSmallCount() {
		return sizeSmallCount;
	}

	public void setSizeSmallCount(Integer sizeSmallCount) {
		this.sizeSmallCount = sizeSmallCount;
	}

	public Integer getSizeTrueCount() {
		return sizeTrueCount;
	}

	public void setSizeTrueCount(Integer sizeTrueCount) {
		this.sizeTrueCount = sizeTrueCount;
	}

	public Integer getSizeLargeCount() {
		return sizeLargeCount;
	}

	public void setSizeLargeCount(Integer sizeLargeCount) {
		this.sizeLargeCount = sizeLargeCount;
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
