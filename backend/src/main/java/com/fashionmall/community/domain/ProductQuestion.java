package com.fashionmall.community.domain;

import java.time.LocalDateTime;

/** [상품 문의] product_question 테이블 한 행 */
public class ProductQuestion {

	private String productCode; // 상품 코드
	private Integer questionNo; // 문의 번호
	private String memberId; // 회원 아이디
	private String questionType; // 상품 문의 유형
	private String questionContent; // 문의 내용
	private String isSecret = "N"; // 비밀글 여부 (DB 기본값)
	private String status = "ACTIVE"; // 상태 (DB 기본값)
	private String hideReason; // 숨김 사유
	private LocalDateTime hiddenAt; // 숨김일시
	private LocalDateTime deletedAt; // 삭제일시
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

	public Integer getQuestionNo() {
		return questionNo;
	}

	public void setQuestionNo(Integer questionNo) {
		this.questionNo = questionNo;
	}

	public String getMemberId() {
		return memberId;
	}

	public void setMemberId(String memberId) {
		this.memberId = memberId;
	}

	public String getQuestionType() {
		return questionType;
	}

	public void setQuestionType(String questionType) {
		this.questionType = questionType;
	}

	public String getQuestionContent() {
		return questionContent;
	}

	public void setQuestionContent(String questionContent) {
		this.questionContent = questionContent;
	}

	public String getIsSecret() {
		return isSecret;
	}

	public void setIsSecret(String isSecret) {
		this.isSecret = isSecret;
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
