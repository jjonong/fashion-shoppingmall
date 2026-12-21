package com.fashionmall.payment.domain;

import java.time.LocalDateTime;

/** [결제 가상계좌 정보] payment_vaccount 테이블 한 행 */
public class PaymentVaccount {

	private String orderNo; // 주문 번호
	private Integer paymentNo; // 결제 번호
	private String bankCode; // 은행 코드
	private String vaccountNo; // 가상계좌 번호
	private LocalDateTime depositDueAt; // 입금 기한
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

	public String getBankCode() {
		return bankCode;
	}

	public void setBankCode(String bankCode) {
		this.bankCode = bankCode;
	}

	public String getVaccountNo() {
		return vaccountNo;
	}

	public void setVaccountNo(String vaccountNo) {
		this.vaccountNo = vaccountNo;
	}

	public LocalDateTime getDepositDueAt() {
		return depositDueAt;
	}

	public void setDepositDueAt(LocalDateTime depositDueAt) {
		this.depositDueAt = depositDueAt;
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
