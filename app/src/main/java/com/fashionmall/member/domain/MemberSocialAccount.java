package com.fashionmall.member.domain;

import java.time.LocalDateTime;

/** [소셜 로그인 계정] member_social_account 테이블 한 행 */
public class MemberSocialAccount {

	private String memberId; // 회원 아이디
	private String provider; // 소셜 제공자
	private String providerUserId; // 소셜 제공자 회원 식별값
	private String providerEmail; // 소셜 계정 이메일
	private String refreshTokenEnc; // 소셜 연동 해제용 토큰(암호화)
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

	public String getProvider() {
		return provider;
	}

	public void setProvider(String provider) {
		this.provider = provider;
	}

	public String getProviderUserId() {
		return providerUserId;
	}

	public void setProviderUserId(String providerUserId) {
		this.providerUserId = providerUserId;
	}

	public String getProviderEmail() {
		return providerEmail;
	}

	public void setProviderEmail(String providerEmail) {
		this.providerEmail = providerEmail;
	}

	public String getRefreshTokenEnc() {
		return refreshTokenEnc;
	}

	public void setRefreshTokenEnc(String refreshTokenEnc) {
		this.refreshTokenEnc = refreshTokenEnc;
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
