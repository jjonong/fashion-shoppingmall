package com.fashionmall.order.domain;

import java.time.LocalDateTime;

/** [주문 취소 신청] order_cancel_request 테이블 한 행 */
public class OrderCancelRequest {

	private String orderNo; // 주문 번호
	private Integer cancelRequestNo; // 취소 신청 번호
	private String brandId; // 브랜드 아이디
	private String requesterType; // 신청 주체 유형
	private String cancelReasonType; // 취소 사유 유형
	private String cancelReason; // 취소 사유
	private String isApprovalRequired; // 브랜드 승인 필요 여부
	private String status = "REQUESTED"; // 상태 (DB 기본값)
	private String rejectReason; // 거부 사유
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

	public Integer getCancelRequestNo() {
		return cancelRequestNo;
	}

	public void setCancelRequestNo(Integer cancelRequestNo) {
		this.cancelRequestNo = cancelRequestNo;
	}

	public String getBrandId() {
		return brandId;
	}

	public void setBrandId(String brandId) {
		this.brandId = brandId;
	}

	public String getRequesterType() {
		return requesterType;
	}

	public void setRequesterType(String requesterType) {
		this.requesterType = requesterType;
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

	public String getIsApprovalRequired() {
		return isApprovalRequired;
	}

	public void setIsApprovalRequired(String isApprovalRequired) {
		this.isApprovalRequired = isApprovalRequired;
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
