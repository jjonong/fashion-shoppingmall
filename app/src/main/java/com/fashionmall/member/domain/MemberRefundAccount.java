package com.fashionmall.member.domain;

import java.time.LocalDateTime;

/** [회원 환불 계좌] member_refund_account 테이블 한 행 */
public class MemberRefundAccount {

	private String memberId; // 회원 아이디
	private String bankCode; // 은행 코드
	private String accountNoEnc; // 환불 계좌번호(암호화)
	private String accountHolder; // 환불 계좌 예금주
	private LocalDateTime holderVerifiedAt; // 환불 계좌 예금주 확인일시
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

	public String getBankCode() {
		return bankCode;
	}

	public void setBankCode(String bankCode) {
		this.bankCode = bankCode;
	}

	public String getAccountNoEnc() {
		return accountNoEnc;
	}

	public void setAccountNoEnc(String accountNoEnc) {
		this.accountNoEnc = accountNoEnc;
	}

	public String getAccountHolder() {
		return accountHolder;
	}

	public void setAccountHolder(String accountHolder) {
		this.accountHolder = accountHolder;
	}

	public LocalDateTime getHolderVerifiedAt() {
		return holderVerifiedAt;
	}

	public void setHolderVerifiedAt(LocalDateTime holderVerifiedAt) {
		this.holderVerifiedAt = holderVerifiedAt;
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
