package com.fashionmall.benefit.domain;

import java.time.LocalDateTime;

/** [주문 상세 쿠폰 배분] order_item_coupon 테이블 한 행 */
public class OrderItemCoupon {

	private String orderNo; // 주문 번호
	private Integer itemNo; // 주문 상세 번호
	private Integer useNo; // 사용 번호
	private Long discountAmount; // 할인 금액
	private Long brandBurdenAmount = 0L; // 브랜드 부담 금액 (DB 기본값)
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

	public Integer getItemNo() {
		return itemNo;
	}

	public void setItemNo(Integer itemNo) {
		this.itemNo = itemNo;
	}

	public Integer getUseNo() {
		return useNo;
	}

	public void setUseNo(Integer useNo) {
		this.useNo = useNo;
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
