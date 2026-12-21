package com.fashionmall.payment.domain;

import java.time.LocalDateTime;

/** [결제] payment 테이블 한 행 */
public class Payment {

	private String orderNo; // 주문 번호
	private Integer paymentNo; // 결제 번호
	private String txType = "PAY"; // 거래 유형 (DB 기본값)
	private String paymentType = "ORDER"; // 결제 유형 (DB 기본값)
	private Integer claimNo; // 반품·교환 신청 번호
	private Integer cancelRequestNo; // 취소 신청 번호
	private Integer origPaymentNo; // 원결제 번호
	private String payMethod; // 결제 수단
	private String easyPayProvider; // 간편결제 종류
	private String pgProvider; // PG사
	private String pgTxId; // PG 거래 번호
	private Long amount; // 거래 금액
	private Long cancelledAmount = 0L; // 누적 취소 금액 (DB 기본값)
	private String status = "WAITING"; // 상태 (DB 기본값)
	private String failReason; // 실패 사유
	private String cancelReasonType; // 취소 사유 유형
	private String cancelReason; // 취소 사유
	private String refundMethod; // 환불 방법
	private String bankCode; // 은행 코드
	private String accountNoEnc; // 환불 계좌번호(암호화)
	private String accountHolder; // 환불 계좌 예금주
	private LocalDateTime holderVerifiedAt; // 환불 계좌 예금주 확인일시
	private LocalDateTime completedAt; // 완료일시
	private LocalDateTime failedAt; // 실패일시
	private String createdBy; // 등록자
	private String updatedBy; // 수정자
	private LocalDateTime createdAt; // 등록일시
	private LocalDateTime updatedAt; // 수정일시

	public String getOrderNo() {
		return orderNo;
	}

	public void setOrderNo(String orderNo) {
		this.orderNo = orderNo;
	}

	public Integer getPaymentNo() {
		return paymentNo;
	}

	public void setPaymentNo(Integer paymentNo) {
		this.paymentNo = paymentNo;
	}

	public String getTxType() {
		return txType;
	}

	public void setTxType(String txType) {
		this.txType = txType;
	}

	public String getPaymentType() {
		return paymentType;
	}

	public void setPaymentType(String paymentType) {
		this.paymentType = paymentType;
	}

	public Integer getClaimNo() {
		return claimNo;
	}

	public void setClaimNo(Integer claimNo) {
		this.claimNo = claimNo;
	}

	public Integer getCancelRequestNo() {
		return cancelRequestNo;
	}

	public void setCancelRequestNo(Integer cancelRequestNo) {
		this.cancelRequestNo = cancelRequestNo;
	}

	public Integer getOrigPaymentNo() {
		return origPaymentNo;
	}

	public void setOrigPaymentNo(Integer origPaymentNo) {
		this.origPaymentNo = origPaymentNo;
	}

	public String getPayMethod() {
		return payMethod;
	}

	public void setPayMethod(String payMethod) {
		this.payMethod = payMethod;
	}

	public String getEasyPayProvider() {
		return easyPayProvider;
	}

	public void setEasyPayProvider(String easyPayProvider) {
		this.easyPayProvider = easyPayProvider;
	}

	public String getPgProvider() {
		return pgProvider;
	}

	public void setPgProvider(String pgProvider) {
		this.pgProvider = pgProvider;
	}

	public String getPgTxId() {
		return pgTxId;
	}

	public void setPgTxId(String pgTxId) {
		this.pgTxId = pgTxId;
	}

	public Long getAmount() {
		return amount;
	}

	public void setAmount(Long amount) {
		this.amount = amount;
	}

	public Long getCancelledAmount() {
		return cancelledAmount;
	}

	public void setCancelledAmount(Long cancelledAmount) {
		this.cancelledAmount = cancelledAmount;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
	}

	public String getFailReason() {
		return failReason;
	}

	public void setFailReason(String failReason) {
		this.failReason = failReason;
	}

	public String getCancelReasonType() {
		return cancelReasonType;
	}

	public void setCancelReasonType(String cancelReasonType) {
		this.cancelReasonType = cancelReasonType;
	}

	public String getCancelReason() {
		return cancelReason;
	}

	public void setCancelReason(String cancelReason) {
		this.cancelReason = cancelReason;
	}

	public String getRefundMethod() {
		return refundMethod;
	}

	public void setRefundMethod(String refundMethod) {
		this.refundMethod = refundMethod;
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

	public LocalDateTime getCompletedAt() {
		return completedAt;
	}

	public void setCompletedAt(LocalDateTime completedAt) {
		this.completedAt = completedAt;
	}

	public LocalDateTime getFailedAt() {
		return failedAt;
	}

	public void setFailedAt(LocalDateTime failedAt) {
		this.failedAt = failedAt;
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
