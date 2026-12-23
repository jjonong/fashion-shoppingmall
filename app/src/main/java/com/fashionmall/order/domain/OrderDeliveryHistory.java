package com.fashionmall.order.domain;

import java.time.LocalDateTime;

/** [주문 배송지 변경 이력] order_delivery_history 테이블 한 행 */
public class OrderDeliveryHistory {

	private String orderNo; // 주문 번호
	private Integer historyNo; // 이력 번호
	private String recipientName; // 배송지 받는 분 이름
	private String recipientPhoneEnc; // 배송지 받는 분 연락처(암호화)
	private String zipcode; // 배송지 우편번호
	private String address1; // 배송지 기본 주소
	private String address2; // 배송지 상세 주소
	private String deliveryRequest; // 배송지 배송 요청사항
	private String actorType; // 처리 주체 유형
	private String reason; // 변경 사유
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

	public Integer getHistoryNo() {
		return historyNo;
	}

	public void setHistoryNo(Integer historyNo) {
		this.historyNo = historyNo;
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

	public String getDeliveryRequest() {
		return deliveryRequest;
	}

	public void setDeliveryRequest(String deliveryRequest) {
		this.deliveryRequest = deliveryRequest;
	}

	public String getActorType() {
		return actorType;
	}

	public void setActorType(String actorType) {
		this.actorType = actorType;
	}

	public String getReason() {
		return reason;
	}

	public void setReason(String reason) {
		this.reason = reason;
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
