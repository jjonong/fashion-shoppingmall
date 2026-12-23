package com.fashionmall.delivery.domain;

import java.time.LocalDateTime;

/** [반품·교환 신청] delivery_claim 테이블 한 행 */
public class DeliveryClaim {

	private String orderNo; // 주문 번호
	private Integer claimNo; // 반품·교환 신청 번호
	private String brandId; // 브랜드 아이디
	private String claimType; // 신청 유형
	private String claimReasonType; // 신청 사유 유형
	private String claimReason; // 신청 사유
	private String faultType; // 귀책 유형
	private Long claimShippingFee = 0L; // 반품·교환 배송비 (DB 기본값)
	private String feePayMethod; // 배송비 결제 방식
	private String status = "REQUESTED"; // 상태 (DB 기본값)
	private String rejectReason; // 거부 사유
	private LocalDateTime approvedAt; // 승인일시
	private LocalDateTime collectedAt; // 회수 완료일시
	private LocalDateTime closedAt; // 종료일시
	private String bankCode; // 은행 코드
	private String accountNoEnc; // 환불 계좌번호(암호화)
	private String accountHolder; // 환불 계좌 예금주
	private LocalDateTime holderVerifiedAt; // 환불 계좌 예금주 확인일시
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

	public Integer getClaimNo() {
		return claimNo;
	}

	public void setClaimNo(Integer claimNo) {
		this.claimNo = claimNo;
	}

	public String getBrandId() {
		return brandId;
	}

	public void setBrandId(String brandId) {
		this.brandId = brandId;
	}

	public String getClaimType() {
		return claimType;
	}

	public void setClaimType(String claimType) {
		this.claimType = claimType;
	}

	public String getClaimReasonType() {
		return claimReasonType;
	}

	public void setClaimReasonType(String claimReasonType) {
		this.claimReasonType = claimReasonType;
	}

	public String getClaimReason() {
		return claimReason;
	}

	public void setClaimReason(String claimReason) {
		this.claimReason = claimReason;
	}

	public String getFaultType() {
		return faultType;
	}

	public void setFaultType(String faultType) {
		this.faultType = faultType;
	}

	public Long getClaimShippingFee() {
		return claimShippingFee;
	}

	public void setClaimShippingFee(Long claimShippingFee) {
		this.claimShippingFee = claimShippingFee;
	}

	public String getFeePayMethod() {
		return feePayMethod;
	}

	public void setFeePayMethod(String feePayMethod) {
		this.feePayMethod = feePayMethod;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
	}

	public String getRejectReason() {
		return rejectReason;
	}

	public void setRejectReason(String rejectReason) {
		this.rejectReason = rejectReason;
	}

	public LocalDateTime getApprovedAt() {
		return approvedAt;
	}

	public void setApprovedAt(LocalDateTime approvedAt) {
		this.approvedAt = approvedAt;
	}

	public LocalDateTime getCollectedAt() {
		return collectedAt;
	}

	public void setCollectedAt(LocalDateTime collectedAt) {
		this.collectedAt = collectedAt;
	}

	public LocalDateTime getClosedAt() {
		return closedAt;
	}

	public void setClosedAt(LocalDateTime closedAt) {
		this.closedAt = closedAt;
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
