package com.fashionmall.delivery.domain;

import java.time.LocalDateTime;

/** [반품·교환 회수 정보] delivery_claim_pickup 테이블 한 행 */
public class DeliveryClaimPickup {

	private String orderNo; // 주문 번호
	private Integer claimNo; // 반품·교환 신청 번호
	private String pickupMethod = "PICKUP"; // 회수 방법 (DB 기본값)
	private String pickupName; // 회수지 보내는 분 이름
	private String pickupPhoneEnc; // 회수지 보내는 분 연락처(암호화)
	private String pickupZipcode; // 회수지 우편번호
	private String pickupAddress1; // 회수지 기본 주소
	private String pickupAddress2; // 회수지 상세 주소
	private String carrierCode; // 택배사 코드
	private String invoiceNo; // 송장 번호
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

	public String getPickupMethod() {
		return pickupMethod;
	}

	public void setPickupMethod(String pickupMethod) {
		this.pickupMethod = pickupMethod;
	}

	public String getPickupName() {
		return pickupName;
	}

	public void setPickupName(String pickupName) {
		this.pickupName = pickupName;
	}

	public String getPickupPhoneEnc() {
		return pickupPhoneEnc;
	}

	public void setPickupPhoneEnc(String pickupPhoneEnc) {
		this.pickupPhoneEnc = pickupPhoneEnc;
	}

	public String getPickupZipcode() {
		return pickupZipcode;
	}

	public void setPickupZipcode(String pickupZipcode) {
		this.pickupZipcode = pickupZipcode;
	}

	public String getPickupAddress1() {
		return pickupAddress1;
	}

	public void setPickupAddress1(String pickupAddress1) {
		this.pickupAddress1 = pickupAddress1;
	}

	public String getPickupAddress2() {
		return pickupAddress2;
	}

	public void setPickupAddress2(String pickupAddress2) {
		this.pickupAddress2 = pickupAddress2;
	}

	public String getCarrierCode() {
		return carrierCode;
	}

	public void setCarrierCode(String carrierCode) {
		this.carrierCode = carrierCode;
	}

	public String getInvoiceNo() {
		return invoiceNo;
	}

	public void setInvoiceNo(String invoiceNo) {
		this.invoiceNo = invoiceNo;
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
