package com.fashionmall.brand.domain;

import java.time.LocalDateTime;

/** [브랜드 관리자] brand_user 테이블 한 행 */
public class BrandUser {

	private String brandUserId; // 브랜드 관리자 아이디
	private String sellerId; // 입점사 아이디
	private String passwordHash; // 비밀번호(해시)
	private String brandUserName; // 브랜드 관리자 이름
	private String email; // 이메일
	private String brandUserPhoneEnc; // 브랜드 관리자 휴대폰 번호(암호화)
	private String brandUserPhoneHash; // 브랜드 관리자 휴대폰 번호 검색값
	private String roleType = "STAFF"; // 권한 유형 (DB 기본값)
	private String status = "ACTIVE"; // 상태 (DB 기본값)
	private LocalDateTime retiredAt; // 퇴사일시
	private LocalDateTime passwordChangedAt; // 비밀번호 변경일시
	private String createdBy; // 등록자
	private String updatedBy; // 수정자
	private LocalDateTime createdAt; // 등록일시
	private LocalDateTime updatedAt; // 수정일시

	public String getBrandUserId() {
		return brandUserId;
	}

	public void setBrandUserId(String brandUserId) {
		this.brandUserId = brandUserId;
	}

	public String getSellerId() {
		return sellerId;
	}

	public void setSellerId(String sellerId) {
		this.sellerId = sellerId;
	}

	public String getPasswordHash() {
		return passwordHash;
	}

	public void setPasswordHash(String passwordHash) {
		this.passwordHash = passwordHash;
	}

	public String getBrandUserName() {
		return brandUserName;
	}

	public void setBrandUserName(String brandUserName) {
		this.brandUserName = brandUserName;
	}

	public String getEmail() {
		return email;
	}

	public void setEmail(String email) {
		this.email = email;
	}

	public String getBrandUserPhoneEnc() {
		return brandUserPhoneEnc;
	}

	public void setBrandUserPhoneEnc(String brandUserPhoneEnc) {
		this.brandUserPhoneEnc = brandUserPhoneEnc;
	}

	public String getBrandUserPhoneHash() {
		return brandUserPhoneHash;
	}

	public void setBrandUserPhoneHash(String brandUserPhoneHash) {
		this.brandUserPhoneHash = brandUserPhoneHash;
	}

	public String getRoleType() {
		return roleType;
	}

	public void setRoleType(String roleType) {
		this.roleType = roleType;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
	}

	public LocalDateTime getRetiredAt() {
		return retiredAt;
	}

	public void setRetiredAt(LocalDateTime retiredAt) {
		this.retiredAt = retiredAt;
	}

	public LocalDateTime getPasswordChangedAt() {
		return passwordChangedAt;
	}

	public void setPasswordChangedAt(LocalDateTime passwordChangedAt) {
		this.passwordChangedAt = passwordChangedAt;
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
