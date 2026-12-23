package com.fashionmall.admin.domain;

import java.time.LocalDateTime;

/** [운영자] admin_user 테이블 한 행 */
public class AdminUser {

	private String adminId; // 운영자 아이디
	private String passwordHash; // 비밀번호(해시)
	private String adminName; // 운영자 이름
	private String email; // 이메일
	private String roleCode; // 운영자 역할 코드
	private String otpSecretEnc; // 2차 인증 비밀키(암호화)
	private String status = "ACTIVE"; // 상태 (DB 기본값)
	private LocalDateTime retiredAt; // 퇴사일시
	private LocalDateTime passwordChangedAt; // 비밀번호 변경일시
	private String createdBy; // 등록자
	private String updatedBy; // 수정자
	private LocalDateTime createdAt; // 등록일시
	private LocalDateTime updatedAt; // 수정일시

	public String getAdminId() {
		return adminId;
	}

	public void setAdminId(String adminId) {
		this.adminId = adminId;
	}

	public String getPasswordHash() {
		return passwordHash;
	}

	public void setPasswordHash(String passwordHash) {
		this.passwordHash = passwordHash;
	}

	public String getAdminName() {
		return adminName;
	}

	public void setAdminName(String adminName) {
		this.adminName = adminName;
	}

	public String getEmail() {
		return email;
	}

	public void setEmail(String email) {
		this.email = email;
	}

	public String getRoleCode() {
		return roleCode;
	}

	public void setRoleCode(String roleCode) {
		this.roleCode = roleCode;
	}

	public String getOtpSecretEnc() {
		return otpSecretEnc;
	}

	public void setOtpSecretEnc(String otpSecretEnc) {
		this.otpSecretEnc = otpSecretEnc;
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
