package com.fashionmall.benefit.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** [쿠폰] coupon 테이블 한 행 */
public class Coupon {

	private String couponCode; // 쿠폰 코드
	private String brandId; // 브랜드 아이디
	private String couponName; // 쿠폰 이름
	private String couponType; // 쿠폰 유형
	private String discountType; // 할인 방식 유형
	private Integer discountValue; // 할인 값
	private Long maxDiscountAmount; // 최대 할인 금액
	private Long minOrderAmount = 0L; // 최소 주문 금액 (DB 기본값)
	private String burdenType; // 비용 부담 유형
	private BigDecimal brandBurdenRate = new BigDecimal("0"); // 브랜드 부담 비율 (DB 기본값)
	private String issueType; // 발급 방식 유형
	private String autoIssueType; // 자동 발급 유형
	private String gradeCode; // 회원 등급 코드
	private String promoCode; // 쿠폰 번호
	private Integer issueLimitCount; // 총 발급 수량
	private Integer issuedCount = 0; // 발급 수 (DB 기본값)
	private Integer perMemberLimit = 1; // 회원당 발급 수 (DB 기본값)
	private LocalDateTime issueStartAt; // 발급 시작일시
	private LocalDateTime issueEndAt; // 발급 종료일시
	private Integer validDays; // 사용 가능 일수
	private LocalDateTime validEndAt; // 사용 종료일시
	private String status = "ACTIVE"; // 상태 (DB 기본값)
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

	public String getBrandId() {
		return brandId;
	}

	public void setBrandId(String brandId) {
		this.brandId = brandId;
	}

	public String getCouponName() {
		return couponName;
	}

	public void setCouponName(String couponName) {
		this.couponName = couponName;
	}

	public String getCouponType() {
		return couponType;
	}

	public void setCouponType(String couponType) {
		this.couponType = couponType;
	}

	public String getDiscountType() {
		return discountType;
	}

	public void setDiscountType(String discountType) {
		this.discountType = discountType;
	}

	public Integer getDiscountValue() {
		return discountValue;
	}

	public void setDiscountValue(Integer discountValue) {
		this.discountValue = discountValue;
	}

	public Long getMaxDiscountAmount() {
		return maxDiscountAmount;
	}

	public void setMaxDiscountAmount(Long maxDiscountAmount) {
		this.maxDiscountAmount = maxDiscountAmount;
	}

	public Long getMinOrderAmount() {
		return minOrderAmount;
	}

	public void setMinOrderAmount(Long minOrderAmount) {
		this.minOrderAmount = minOrderAmount;
	}

	public String getBurdenType() {
		return burdenType;
	}

	public void setBurdenType(String burdenType) {
		this.burdenType = burdenType;
	}

	public BigDecimal getBrandBurdenRate() {
		return brandBurdenRate;
	}

	public void setBrandBurdenRate(BigDecimal brandBurdenRate) {
		this.brandBurdenRate = brandBurdenRate;
	}

	public String getIssueType() {
		return issueType;
	}

	public void setIssueType(String issueType) {
		this.issueType = issueType;
	}

	public String getAutoIssueType() {
		return autoIssueType;
	}

	public void setAutoIssueType(String autoIssueType) {
		this.autoIssueType = autoIssueType;
	}

	public String getGradeCode() {
		return gradeCode;
	}

	public void setGradeCode(String gradeCode) {
		this.gradeCode = gradeCode;
	}

	public String getPromoCode() {
		return promoCode;
	}

	public void setPromoCode(String promoCode) {
		this.promoCode = promoCode;
	}

	public Integer getIssueLimitCount() {
		return issueLimitCount;
	}

	public void setIssueLimitCount(Integer issueLimitCount) {
		this.issueLimitCount = issueLimitCount;
	}

	public Integer getIssuedCount() {
		return issuedCount;
	}

	public void setIssuedCount(Integer issuedCount) {
		this.issuedCount = issuedCount;
	}

	public Integer getPerMemberLimit() {
		return perMemberLimit;
	}

	public void setPerMemberLimit(Integer perMemberLimit) {
		this.perMemberLimit = perMemberLimit;
	}

	public LocalDateTime getIssueStartAt() {
		return issueStartAt;
	}

	public void setIssueStartAt(LocalDateTime issueStartAt) {
		this.issueStartAt = issueStartAt;
	}

	public LocalDateTime getIssueEndAt() {
		return issueEndAt;
	}

	public void setIssueEndAt(LocalDateTime issueEndAt) {
		this.issueEndAt = issueEndAt;
	}

	public Integer getValidDays() {
		return validDays;
	}

	public void setValidDays(Integer validDays) {
		this.validDays = validDays;
	}

	public LocalDateTime getValidEndAt() {
		return validEndAt;
	}

	public void setValidEndAt(LocalDateTime validEndAt) {
		this.validEndAt = validEndAt;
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
