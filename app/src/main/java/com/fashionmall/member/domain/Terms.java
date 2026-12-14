package com.fashionmall.member.domain;

import java.time.LocalDateTime;

/** [약관] terms 테이블 한 행 */
public class Terms {

	private String termsType; // 약관 유형
	private Integer version; // 약관 버전
	private String termsName; // 약관 이름
	private String agreePointType; // 동의 시점 유형
	private String isRequired; // 필수 여부
	private String termsContent; // 약관 본문
	private LocalDateTime announcedAt; // 공지일시
	private LocalDateTime effectiveAt; // 시행일시
	private String createdBy; // 등록자
	private String updatedBy; // 수정자
	private LocalDateTime createdAt; // 등록일시
	private LocalDateTime updatedAt; // 수정일시

	public String getTermsType() {
		return termsType;
	}

	public void setTermsType(String termsType) {
		this.termsType = termsType;
	}

	public Integer getVersion() {
		return version;
	}

	public void setVersion(Integer version) {
		this.version = version;
	}

	public String getTermsName() {
		return termsName;
	}

	public void setTermsName(String termsName) {
		this.termsName = termsName;
	}

	public String getAgreePointType() {
		return agreePointType;
	}

	public void setAgreePointType(String agreePointType) {
		this.agreePointType = agreePointType;
	}

	public String getIsRequired() {
		return isRequired;
	}

	public void setIsRequired(String isRequired) {
		this.isRequired = isRequired;
	}

	public String getTermsContent() {
		return termsContent;
	}

	public void setTermsContent(String termsContent) {
		this.termsContent = termsContent;
	}

	public LocalDateTime getAnnouncedAt() {
		return announcedAt;
	}

	public void setAnnouncedAt(LocalDateTime announcedAt) {
		this.announcedAt = announcedAt;
	}

	public LocalDateTime getEffectiveAt() {
		return effectiveAt;
	}

	public void setEffectiveAt(LocalDateTime effectiveAt) {
		this.effectiveAt = effectiveAt;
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
