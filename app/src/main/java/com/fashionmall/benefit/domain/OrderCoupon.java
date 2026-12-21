package com.fashionmall.benefit.domain;

import java.time.LocalDateTime;

/** [주문 쿠폰 사용] order_coupon 테이블 한 행 */
public class OrderCoupon {

	private String orderNo; // 주문 번호
	private Integer useNo; // 사용 번호
	private String memberId; // 회원 아이디
	private Integer memberCouponNo; // 회원 쿠폰 번호
	private Long discountAmount; // 할인 금액
	private Long brandBurdenAmount = 0L; // 브랜드 부담 금액 (DB 기본값)
	private Integer cancelPaymentNo; // 취소 결제 번호
	private LocalDateTime restoredAt; // 복원일시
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

	public Integer getUseNo() {
		return useNo;
	}

	public void setUseNo(Integer useNo) {
		this.useNo = useNo;
	}

	public String getMemberId() {
		return memberId;
	}

	public void setMemberId(String memberId) {
		this.memberId = memberId;
	}

	public Integer getMemberCouponNo() {
		return memberCouponNo;
	}

	public void setMemberCouponNo(Integer memberCouponNo) {
		this.memberCouponNo = memberCouponNo;
	}

	public Long getDiscountAmount() {
		return discountAmount;
	}

	public void setDiscountAmount(Long discountAmount) {
		this.discountAmount = discountAmount;
	}

	public Long getBrandBurdenAmount() {
		return brandBurdenAmount;
	}

	public void setBrandBurdenAmount(Long brandBurdenAmount) {
		this.brandBurdenAmount = brandBurdenAmount;
	}

	public Integer getCancelPaymentNo() {
		return cancelPaymentNo;
	}

	public void setCancelPaymentNo(Integer cancelPaymentNo) {
		this.cancelPaymentNo = cancelPaymentNo;
	}

	public LocalDateTime getRestoredAt() {
		return restoredAt;
	}

	public void setRestoredAt(LocalDateTime restoredAt) {
		this.restoredAt = restoredAt;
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
