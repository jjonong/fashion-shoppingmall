package com.fashionmall.member.domain;

import java.time.LocalDateTime;

/** [회원 약관 동의] member_terms_agreement 테이블 한 행 */
public class MemberTermsAgreement {

	private String memberId; // 회원 아이디
	private Integer agreementNo; // 동의 번호
	private String termsType; // 약관 유형
	private Integer version; // 약관 버전
	private String isAgreed; // 동의 여부
	private String ipAddress; // 접속 IP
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

	public Integer getAgreementNo() {
		return agreementNo;
	}

	public void setAgreementNo(Integer agreementNo) {
		this.agreementNo = agreementNo;
	}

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

	public String getIsAgreed() {
		return isAgreed;
	}

	public void setIsAgreed(String isAgreed) {
		this.isAgreed = isAgreed;
	}

	public String getIpAddress() {
		return ipAddress;
	}

	public void setIpAddress(String ipAddress) {
		this.ipAddress = ipAddress;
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
