package com.fashionmall.delivery.domain;

import java.time.LocalDateTime;

/** [반품·교환 신청 상세] delivery_claim_item 테이블 한 행 */
public class DeliveryClaimItem {

	private String orderNo; // 주문 번호
	private Integer claimNo; // 반품·교환 신청 번호
	private Integer itemNo; // 주문 상세 번호
	private String brandId; // 브랜드 아이디
	private String productCode; // 상품 코드
	private Integer exchangeOptionNo; // 교환 옵션 번호
	private Integer quantity; // 수량
	private Integer acceptedQuantity; // 승인 수량
	private Integer restockQty; // 재입고 수량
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

	public Integer getItemNo() {
		return itemNo;
	}

	public void setItemNo(Integer itemNo) {
		this.itemNo = itemNo;
	}

	public String getBrandId() {
		return brandId;
	}

	public void setBrandId(String brandId) {
		this.brandId = brandId;
	}

	public String getProductCode() {
		return productCode;
	}

	public void setProductCode(String productCode) {
		this.productCode = productCode;
	}

	public Integer getExchangeOptionNo() {
		return exchangeOptionNo;
	}

	public void setExchangeOptionNo(Integer exchangeOptionNo) {
		this.exchangeOptionNo = exchangeOptionNo;
	}

	public Integer getQuantity() {
		return quantity;
	}

	public void setQuantity(Integer quantity) {
		this.quantity = quantity;
	}

	public Integer getAcceptedQuantity() {
		return acceptedQuantity;
	}

	public void setAcceptedQuantity(Integer acceptedQuantity) {
		this.acceptedQuantity = acceptedQuantity;
	}

	public Integer getRestockQty() {
		return restockQty;
	}

	public void setRestockQty(Integer restockQty) {
		this.restockQty = restockQty;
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
