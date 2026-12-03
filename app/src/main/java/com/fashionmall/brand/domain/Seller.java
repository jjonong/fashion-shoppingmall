package com.fashionmall.brand.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** [입점사] seller 테이블 한 행 */
public class Seller {

	private String sellerId; // 입점사 아이디
	private String sellerName; // 입점사 이름
	private String ceoName; // 대표자 이름
	private String bizRegNo; // 사업자등록번호
	private String mailOrderNo; // 통신판매업 신고번호
	private String taxType; // 과세 유형
	private String bizZipcode; // 사업장 우편번호
	private String bizAddress1; // 사업장 기본 주소
	private String bizAddress2; // 사업장 상세 주소
	private String csPhone; // 고객센터 전화번호
	private String csEmail; // 고객센터 이메일
	private LocalDate contractStartDate; // 계약 시작일
	private String status = "ACTIVE"; // 상태 (DB 기본값)
	private LocalDateTime terminatedAt; // 계약 해지일시
	private String createdBy; // 등록자
	private String updatedBy; // 수정자
	private LocalDateTime createdAt; // 등록일시
	private LocalDateTime updatedAt; // 수정일시

	public String getSellerId() {
		return sellerId;
	}

	public void setSellerId(String sellerId) {
		this.sellerId = sellerId;
	}

	public String getSellerName() {
		return sellerName;
	}

	public void setSellerName(String sellerName) {
		this.sellerName = sellerName;
	}

	public String getCeoName() {
		return ceoName;
	}

	public void setCeoName(String ceoName) {
		this.ceoName = ceoName;
	}

	public String getBizRegNo() {
		return bizRegNo;
	}

	public void setBizRegNo(String bizRegNo) {
		this.bizRegNo = bizRegNo;
	}

	public String getMailOrderNo() {
		return mailOrderNo;
	}

	public void setMailOrderNo(String mailOrderNo) {
		this.mailOrderNo = mailOrderNo;
	}

	public String getTaxType() {
		return taxType;
	}

	public void setTaxType(String taxType) {
		this.taxType = taxType;
	}

	public String getBizZipcode() {
		return bizZipcode;
	}

	public void setBizZipcode(String bizZipcode) {
		this.bizZipcode = bizZipcode;
	}

	public String getBizAddress1() {
		return bizAddress1;
	}

	public void setBizAddress1(String bizAddress1) {
		this.bizAddress1 = bizAddress1;
	}

	public String getBizAddress2() {
		return bizAddress2;
	}

	public void setBizAddress2(String bizAddress2) {
		this.bizAddress2 = bizAddress2;
	}

	public String getCsPhone() {
		return csPhone;
	}

	public void setCsPhone(String csPhone) {
		this.csPhone = csPhone;
	}

	public String getCsEmail() {
		return csEmail;
	}

	public void setCsEmail(String csEmail) {
		this.csEmail = csEmail;
	}

	public LocalDate getContractStartDate() {
		return contractStartDate;
	}

	public void setContractStartDate(LocalDate contractStartDate) {
		this.contractStartDate = contractStartDate;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
	}

	public LocalDateTime getTerminatedAt() {
		return terminatedAt;
	}

	public void setTerminatedAt(LocalDateTime terminatedAt) {
		this.terminatedAt = terminatedAt;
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
