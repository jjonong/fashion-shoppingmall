package com.fashionmall.payment.domain;

import java.time.LocalDateTime;

/** [결제 취소 상세] payment_cancel_item 테이블 한 행 */
public class PaymentCancelItem {

	private String orderNo; // 주문 번호
	private Integer paymentNo; // 결제 번호
	private Integer itemNo; // 주문 상세 번호
	private Integer quantity; // 수량
	private Long cancelAmount; // 취소 금액
	private Long pointRefundAmount = 0L; // 포인트 환원 금액 (DB 기본값)
	private Long shippingRefundAmount = 0L; // 배송비 환불 금액 (DB 기본값)
	private Long shippingDeductAmount = 0L; // 배송비 차감 금액 (DB 기본값)
	private Long couponDeductAmount = 0L; // 쿠폰 차감 금액 (DB 기본값)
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

	public Integer getItemNo() {
		return itemNo;
	}

	public void setItemNo(Integer itemNo) {
		this.itemNo = itemNo;
	}

	public Integer getQuantity() {
		return quantity;
	}

	public void setQuantity(Integer quantity) {
		this.quantity = quantity;
	}

	public Long getCancelAmount() {
		return cancelAmount;
	}

	public void setCancelAmount(Long cancelAmount) {
		this.cancelAmount = cancelAmount;
	}

	public Long getPointRefundAmount() {
		return pointRefundAmount;
	}

	public void setPointRefundAmount(Long pointRefundAmount) {
		this.pointRefundAmount = pointRefundAmount;
	}

	public Long getShippingRefundAmount() {
		return shippingRefundAmount;
	}

	public void setShippingRefundAmount(Long shippingRefundAmount) {
		this.shippingRefundAmount = shippingRefundAmount;
	}

	public Long getShippingDeductAmount() {
		return shippingDeductAmount;
	}

	public void setShippingDeductAmount(Long shippingDeductAmount) {
		this.shippingDeductAmount = shippingDeductAmount;
	}

	public Long getCouponDeductAmount() {
		return couponDeductAmount;
	}

	public void setCouponDeductAmount(Long couponDeductAmount) {
		this.couponDeductAmount = couponDeductAmount;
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
