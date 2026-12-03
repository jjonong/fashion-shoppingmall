package com.fashionmall.community.domain;

import java.time.LocalDateTime;

/** [상품 리뷰] product_review 테이블 한 행 */
public class ProductReview {

	private String orderNo; // 주문 번호
	private Integer itemNo; // 주문 상세 번호
	private String memberId; // 회원 아이디
	private String productCode; // 상품 코드
	private Integer rating; // 별점
	private String content; // 리뷰 내용
	private String sizeFitType; // 사이즈 평가 유형
	private String widthFitType; // 발볼 평가 유형
	private Integer heightCm; // 회원 키(cm)
	private Integer weightKg; // 회원 몸무게(kg)
	private String topSize; // 회원 평소 상의 사이즈
	private String bottomSize; // 회원 평소 하의 사이즈
	private Integer shoeSizeMm; // 회원 평소 신발 사이즈(mm)
	private String isBodyPublic; // 체형 공개 여부
	private String isPhotoReview = "N"; // 포토 리뷰 여부 (DB 기본값)
	private Integer helpfulCount = 0; // 도움돼요 수 (DB 기본값)
	private String status = "ACTIVE"; // 상태 (DB 기본값)
	private String hideReason; // 숨김 사유
	private LocalDateTime hiddenAt; // 숨김일시
	private LocalDateTime deletedAt; // 삭제일시
	private String createdBy; // 등록자
	private String updatedBy; // 수정자
	private LocalDateTime createdAt; // 등록일시
	private LocalDateTime updatedAt; // 수정일시

	public String getOrderNo() {
		return orderNo;
	}

	public void setOrderNo(String orderNo) {
		this.orderNo = orderNo;
	}

	public Integer getItemNo() {
		return itemNo;
	}

	public void setItemNo(Integer itemNo) {
		this.itemNo = itemNo;
	}

	public String getMemberId() {
		return memberId;
	}

	public void setMemberId(String memberId) {
		this.memberId = memberId;
	}

	public String getProductCode() {
		return productCode;
	}

	public void setProductCode(String productCode) {
		this.productCode = productCode;
	}

	public Integer getRating() {
		return rating;
	}

	public void setRating(Integer rating) {
		this.rating = rating;
	}

	public String getContent() {
		return content;
	}

	public void setContent(String content) {
		this.content = content;
	}

	public String getSizeFitType() {
		return sizeFitType;
	}

	public void setSizeFitType(String sizeFitType) {
		this.sizeFitType = sizeFitType;
	}

	public String getWidthFitType() {
		return widthFitType;
	}

	public void setWidthFitType(String widthFitType) {
		this.widthFitType = widthFitType;
	}

	public Integer getHeightCm() {
		return heightCm;
	}

	public void setHeightCm(Integer heightCm) {
		this.heightCm = heightCm;
	}

	public Integer getWeightKg() {
		return weightKg;
	}

	public void setWeightKg(Integer weightKg) {
		this.weightKg = weightKg;
	}

	public String getTopSize() {
		return topSize;
	}

	public void setTopSize(String topSize) {
		this.topSize = topSize;
	}

	public String getBottomSize() {
		return bottomSize;
	}

	public void setBottomSize(String bottomSize) {
		this.bottomSize = bottomSize;
	}

	public Integer getShoeSizeMm() {
		return shoeSizeMm;
	}

	public void setShoeSizeMm(Integer shoeSizeMm) {
		this.shoeSizeMm = shoeSizeMm;
	}

	public String getIsBodyPublic() {
		return isBodyPublic;
	}

	public void setIsBodyPublic(String isBodyPublic) {
		this.isBodyPublic = isBodyPublic;
	}

	public String getIsPhotoReview() {
		return isPhotoReview;
	}

	public void setIsPhotoReview(String isPhotoReview) {
		this.isPhotoReview = isPhotoReview;
	}

	public Integer getHelpfulCount() {
		return helpfulCount;
	}

	public void setHelpfulCount(Integer helpfulCount) {
		this.helpfulCount = helpfulCount;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
	}

	public String getHideReason() {
		return hideReason;
	}

	public void setHideReason(String hideReason) {
		this.hideReason = hideReason;
	}

	public LocalDateTime getHiddenAt() {
		return hiddenAt;
	}

	public void setHiddenAt(LocalDateTime hiddenAt) {
		this.hiddenAt = hiddenAt;
	}

	public LocalDateTime getDeletedAt() {
		return deletedAt;
	}

	public void setDeletedAt(LocalDateTime deletedAt) {
		this.deletedAt = deletedAt;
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
