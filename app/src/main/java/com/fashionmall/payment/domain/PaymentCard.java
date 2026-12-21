package com.fashionmall.payment.domain;

import java.time.LocalDateTime;

/** [결제 카드 정보] payment_card 테이블 한 행 */
public class PaymentCard {

	private String orderNo; // 주문 번호
	private Integer paymentNo; // 결제 번호
	private String cardCompanyCode; // 카드사 코드
	private String cardNoMasked; // 카드 번호(마스킹)
	private Integer installmentMonths = 0; // 할부 개월 수 (DB 기본값)
	private String approvalNo; // 카드 승인번호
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

	public String getCardCompanyCode() {
		return cardCompanyCode;
	}

	public void setCardCompanyCode(String cardCompanyCode) {
		this.cardCompanyCode = cardCompanyCode;
	}

	public String getCardNoMasked() {
		return cardNoMasked;
	}

	public void setCardNoMasked(String cardNoMasked) {
		this.cardNoMasked = cardNoMasked;
	}

	public Integer getInstallmentMonths() {
		return installmentMonths;
	}

	public void setInstallmentMonths(Integer installmentMonths) {
		this.installmentMonths = installmentMonths;
	}

	public String getApprovalNo() {
		return approvalNo;
	}

	public void setApprovalNo(String approvalNo) {
		this.approvalNo = approvalNo;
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
