package com.fashionmall.order.domain;

import java.time.LocalDateTime;

/** [주문] orders 테이블 한 행 */
public class Orders {

	private String orderNo; // 주문 번호
	private String orderSheetKey; // 주문서 키
	private String memberId; // 회원 아이디
	private String guestPasswordHash; // 비회원 주문 비밀번호(해시)
	private String orderType = "NORMAL"; // 주문 유형 (DB 기본값)
	private String orderChannel; // 주문 경로
	private String ordererName; // 주문자 이름
	private String ordererPhoneEnc; // 주문자 휴대폰 번호(암호화)
	private String ordererPhoneHash; // 주문자 휴대폰 번호 검색값
	private String ordererEmail; // 주문자 이메일
	private LocalDateTime ordererVerifiedAt; // 주문자 인증일시
	private Long productAmount; // 상품 금액
	private Long discountAmount = 0L; // 할인 금액 (DB 기본값)
	private Long pointAmount = 0L; // 포인트 사용 금액 (DB 기본값)
	private Long shippingFee = 0L; // 배송비 (DB 기본값)
	private Long payAmount; // 결제 금액
	private String status = "PAYMENT_WAITING"; // 상태 (DB 기본값)
	private LocalDateTime paidAt; // 결제일시
	private LocalDateTime cancelledAt; // 취소일시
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

	public String getOrderSheetKey() {
		return orderSheetKey;
	}

	public void setOrderSheetKey(String orderSheetKey) {
		this.orderSheetKey = orderSheetKey;
	}

	public String getMemberId() {
		return memberId;
	}

	public void setMemberId(String memberId) {
		this.memberId = memberId;
	}

	public String getGuestPasswordHash() {
		return guestPasswordHash;
	}

	public void setGuestPasswordHash(String guestPasswordHash) {
		this.guestPasswordHash = guestPasswordHash;
	}

	public String getOrderType() {
		return orderType;
	}

	public void setOrderType(String orderType) {
		this.orderType = orderType;
	}

	public String getOrderChannel() {
		return orderChannel;
	}

	public void setOrderChannel(String orderChannel) {
		this.orderChannel = orderChannel;
	}

	public String getOrdererName() {
		return ordererName;
	}

	public void setOrdererName(String ordererName) {
		this.ordererName = ordererName;
	}

	public String getOrdererPhoneEnc() {
		return ordererPhoneEnc;
	}

	public void setOrdererPhoneEnc(String ordererPhoneEnc) {
		this.ordererPhoneEnc = ordererPhoneEnc;
	}

	public String getOrdererPhoneHash() {
		return ordererPhoneHash;
	}

	public void setOrdererPhoneHash(String ordererPhoneHash) {
		this.ordererPhoneHash = ordererPhoneHash;
	}

	public String getOrdererEmail() {
		return ordererEmail;
	}

	public void setOrdererEmail(String ordererEmail) {
		this.ordererEmail = ordererEmail;
	}

	public LocalDateTime getOrdererVerifiedAt() {
		return ordererVerifiedAt;
	}

	public void setOrdererVerifiedAt(LocalDateTime ordererVerifiedAt) {
		this.ordererVerifiedAt = ordererVerifiedAt;
	}

	public Long getProductAmount() {
		return productAmount;
	}

	public void setProductAmount(Long productAmount) {
		this.productAmount = productAmount;
	}

	public Long getDiscountAmount() {
		return discountAmount;
	}

	public void setDiscountAmount(Long discountAmount) {
		this.discountAmount = discountAmount;
	}

	public Long getPointAmount() {
		return pointAmount;
	}

	public void setPointAmount(Long pointAmount) {
		this.pointAmount = pointAmount;
	}

	public Long getShippingFee() {
		return shippingFee;
	}

	public void setShippingFee(Long shippingFee) {
		this.shippingFee = shippingFee;
	}

	public Long getPayAmount() {
		return payAmount;
	}

	public void setPayAmount(Long payAmount) {
		this.payAmount = payAmount;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
	}

	public LocalDateTime getPaidAt() {
		return paidAt;
	}

	public void setPaidAt(LocalDateTime paidAt) {
		this.paidAt = paidAt;
	}

	public LocalDateTime getCancelledAt() {
		return cancelledAt;
	}

	public void setCancelledAt(LocalDateTime cancelledAt) {
		this.cancelledAt = cancelledAt;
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
