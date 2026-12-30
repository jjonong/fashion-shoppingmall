package com.fashionmall.member.domain;

import java.time.LocalDateTime;

/** [로그인 기록] member_login_history 테이블 한 행 */
public class MemberLoginHistory {

	private String memberId; // 회원 아이디
	private Integer loginNo; // 로그인 번호
	private String loginMethod; // 로그인 수단
	private String loginResultType; // 로그인 결과 유형
	private String loginChannel; // 로그인 경로
	private String ipAddress; // 접속 IP
	private String userAgent; // 접속 환경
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

	public Integer getLoginNo() {
		return loginNo;
	}

	public void setLoginNo(Integer loginNo) {
		this.loginNo = loginNo;
	}

	public String getLoginMethod() {
		return loginMethod;
	}

	public void setLoginMethod(String loginMethod) {
		this.loginMethod = loginMethod;
	}

	public String getLoginResultType() {
		return loginResultType;
	}

	public void setLoginResultType(String loginResultType) {
		this.loginResultType = loginResultType;
	}

	public String getLoginChannel() {
		return loginChannel;
	}

	public void setLoginChannel(String loginChannel) {
		this.loginChannel = loginChannel;
	}

	public String getIpAddress() {
		return ipAddress;
	}

	public void setIpAddress(String ipAddress) {
		this.ipAddress = ipAddress;
	}

	public String getUserAgent() {
		return userAgent;
	}

	public void setUserAgent(String userAgent) {
		this.userAgent = userAgent;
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
