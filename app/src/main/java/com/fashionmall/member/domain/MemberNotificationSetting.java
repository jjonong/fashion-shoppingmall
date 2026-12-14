package com.fashionmall.member.domain;

import java.time.LocalDateTime;

/** [회원 알림 설정] member_notification_setting 테이블 한 행 */
public class MemberNotificationSetting {

	private String memberId; // 회원 아이디
	private String isSmsMarketing = "N"; // 문자 광고 수신 여부 (DB 기본값)
	private String isEmailMarketing = "N"; // 이메일 광고 수신 여부 (DB 기본값)
	private String isPushMarketing = "N"; // 앱 푸시 광고 수신 여부 (DB 기본값)
	private String isNightPushMarketing = "N"; // 야간 광고 푸시 수신 여부 (DB 기본값)
	private LocalDateTime marketingAgreedAt; // 마케팅 수신 동의일시
	private LocalDateTime marketingNoticeSentAt; // 수신 동의 확인 안내일시
	private String isLikeAlert = "Y"; // 찜 알림 수신 여부 (DB 기본값)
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

	public String getIsSmsMarketing() {
		return isSmsMarketing;
	}

	public void setIsSmsMarketing(String isSmsMarketing) {
		this.isSmsMarketing = isSmsMarketing;
	}

	public String getIsEmailMarketing() {
		return isEmailMarketing;
	}

	public void setIsEmailMarketing(String isEmailMarketing) {
		this.isEmailMarketing = isEmailMarketing;
	}

	public String getIsPushMarketing() {
		return isPushMarketing;
	}

	public void setIsPushMarketing(String isPushMarketing) {
		this.isPushMarketing = isPushMarketing;
	}

	public String getIsNightPushMarketing() {
		return isNightPushMarketing;
	}

	public void setIsNightPushMarketing(String isNightPushMarketing) {
		this.isNightPushMarketing = isNightPushMarketing;
	}

	public LocalDateTime getMarketingAgreedAt() {
		return marketingAgreedAt;
	}

	public void setMarketingAgreedAt(LocalDateTime marketingAgreedAt) {
		this.marketingAgreedAt = marketingAgreedAt;
	}

	public LocalDateTime getMarketingNoticeSentAt() {
		return marketingNoticeSentAt;
	}

	public void setMarketingNoticeSentAt(LocalDateTime marketingNoticeSentAt) {
		this.marketingNoticeSentAt = marketingNoticeSentAt;
	}

	public String getIsLikeAlert() {
		return isLikeAlert;
	}

	public void setIsLikeAlert(String isLikeAlert) {
		this.isLikeAlert = isLikeAlert;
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
