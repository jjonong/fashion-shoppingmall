package com.fashionmall.member.domain;

import java.time.LocalDateTime;

/** [회원 탈퇴 정보] member_withdrawal 테이블 한 행 */
public class MemberWithdrawal {

	private String memberId; // 회원 아이디
	private String withdrawReasonType; // 탈퇴 사유 유형
	private String withdrawFreeText; // 탈퇴 시 직접 쓴 의견
	private String ciHash; // 회원 중복 가입 확인값(CI)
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

	public String getWithdrawReasonType() {
		return withdrawReasonType;
	}

	public void setWithdrawReasonType(String withdrawReasonType) {
		this.withdrawReasonType = withdrawReasonType;
	}

	public String getWithdrawFreeText() {
		return withdrawFreeText;
	}

	public void setWithdrawFreeText(String withdrawFreeText) {
		this.withdrawFreeText = withdrawFreeText;
	}

	public String getCiHash() {
		return ciHash;
	}

	public void setCiHash(String ciHash) {
		this.ciHash = ciHash;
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
