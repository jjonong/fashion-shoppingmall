package com.fashionmall.member.domain;

import java.time.LocalDateTime;

/** [회원 체형] member_body 테이블 한 행 */
public class MemberBody {

	private String memberId; // 회원 아이디
	private Integer heightCm; // 회원 키(cm)
	private Integer weightKg; // 회원 몸무게(kg)
	private String topSize; // 회원 평소 상의 사이즈
	private String bottomSize; // 회원 평소 하의 사이즈
	private Integer shoeSizeMm; // 회원 평소 신발 사이즈(mm)
	private String isReviewPublic = "Y"; // 체형 리뷰 공개 기본 여부 (DB 기본값)
	private String createdBy; // 등록자
	private String updatedBy; // 수정자
	private LocalDateTime createdAt; // 등록일시
	private LocalDateTime updatedAt; // 수정일시

	public String getMemberId() {
		return memberId;
	}

	public void setMemberId(String memberId) {
		this.memberId = memberId;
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

	public String getIsReviewPublic() {
		return isReviewPublic;
	}

	public void setIsReviewPublic(String isReviewPublic) {
		this.isReviewPublic = isReviewPublic;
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
