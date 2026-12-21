package com.fashionmall.member.domain;

import java.time.LocalDateTime;

/** [배송지] member_address 테이블 한 행 */
public class MemberAddress {

	private String memberId; // 회원 아이디
	private Integer addressNo; // 배송지 번호
	private String addressName; // 배송지 이름
	private String recipientName; // 배송지 받는 분 이름
	private String recipientPhoneEnc; // 배송지 받는 분 연락처(암호화)
	private String zipcode; // 배송지 우편번호
	private String address1; // 배송지 기본 주소
	private String address2; // 배송지 상세 주소
	private String isDefault = "N"; // 기본 배송지 여부 (DB 기본값)
	private String deliveryRequest; // 배송지 배송 요청사항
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

	public Integer getAddressNo() {
		return addressNo;
	}

	public void setAddressNo(Integer addressNo) {
		this.addressNo = addressNo;
	}

	public String getAddressName() {
		return addressName;
	}

	public void setAddressName(String addressName) {
		this.addressName = addressName;
	}

	public String getRecipientName() {
		return recipientName;
	}

	public void setRecipientName(String recipientName) {
		this.recipientName = recipientName;
	}

	public String getRecipientPhoneEnc() {
		return recipientPhoneEnc;
	}

	public void setRecipientPhoneEnc(String recipientPhoneEnc) {
		this.recipientPhoneEnc = recipientPhoneEnc;
	}

	public String getZipcode() {
		return zipcode;
	}

	public void setZipcode(String zipcode) {
		this.zipcode = zipcode;
	}

	public String getAddress1() {
		return address1;
	}

	public void setAddress1(String address1) {
		this.address1 = address1;
	}

	public String getAddress2() {
		return address2;
	}

	public void setAddress2(String address2) {
		this.address2 = address2;
	}

	public String getIsDefault() {
		return isDefault;
	}

	public void setIsDefault(String isDefault) {
		this.isDefault = isDefault;
	}

	public String getDeliveryRequest() {
		return deliveryRequest;
	}

	public void setDeliveryRequest(String deliveryRequest) {
		this.deliveryRequest = deliveryRequest;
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
