package com.fashionmall.member.domain;

import java.time.LocalDateTime;

/** [회원 로그인 상태] member_login 테이블 한 행 */
public class MemberLogin {

	private String memberId; // 회원 아이디
	private LocalDateTime lastLoginAt; // 마지막 로그인일시
	private Integer loginFailCount = 0; // 연속 로그인 실패 횟수 (DB 기본값)
	private LocalDateTime lockedUntil; // 로그인 잠금 해제일시
	private LocalDateTime dormantNoticeSentAt; // 회원 휴면 예정 안내일시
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

	public LocalDateTime getLastLoginAt() {
		return lastLoginAt;
	}

	public void setLastLoginAt(LocalDateTime lastLoginAt) {
		this.lastLoginAt = lastLoginAt;
	}

	public Integer getLoginFailCount() {
		return loginFailCount;
	}

	public void setLoginFailCount(Integer loginFailCount) {
		this.loginFailCount = loginFailCount;
	}

	public LocalDateTime getLockedUntil() {
		return lockedUntil;
	}

	public void setLockedUntil(LocalDateTime lockedUntil) {
		this.lockedUntil = lockedUntil;
	}

	public LocalDateTime getDormantNoticeSentAt() {
		return dormantNoticeSentAt;
	}

	public void setDormantNoticeSentAt(LocalDateTime dormantNoticeSentAt) {
		this.dormantNoticeSentAt = dormantNoticeSentAt;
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
