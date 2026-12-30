package com.fashionmall.product.domain;

import java.time.LocalDateTime;

/** [상품 재고 이력] product_stock_history 테이블 한 행 */
public class ProductStockHistory {

	private String productCode; // 상품 코드
	private Integer optionNo; // 옵션 번호
	private Integer historyNo; // 이력 번호
	private String changeType; // 변경 유형
	private Integer changeQty; // 변경 수량
	private Integer afterStockQty; // 변경 후 재고 수량
	private String orderNo; // 주문 번호
	private Integer itemNo; // 주문 상세 번호
	private Integer claimNo; // 반품·교환 신청 번호
	private Integer cancelPaymentNo; // 취소 결제 번호
	private String actorType; // 처리 주체 유형
	private String reason; // 변경 사유
	private String createdBy; // 등록자
	private String updatedBy; // 수정자
	private LocalDateTime createdAt; // 등록일시
	private LocalDateTime updatedAt; // 수정일시

	public String getProductCode() {
		return productCode;
	}

	public void setProductCode(String productCode) {
		this.productCode = productCode;
	}

	public Integer getOptionNo() {
		return optionNo;
	}

	public void setOptionNo(Integer optionNo) {
		this.optionNo = optionNo;
	}

	public Integer getHistoryNo() {
		return historyNo;
	}

	public void setHistoryNo(Integer historyNo) {
		this.historyNo = historyNo;
	}

	public String getChangeType() {
		return changeType;
	}

	public void setChangeType(String changeType) {
		this.changeType = changeType;
	}

	public Integer getChangeQty() {
		return changeQty;
	}

	public void setChangeQty(Integer changeQty) {
		this.changeQty = changeQty;
	}

	public Integer getAfterStockQty() {
		return afterStockQty;
	}

	public void setAfterStockQty(Integer afterStockQty) {
		this.afterStockQty = afterStockQty;
	}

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

	public Integer getClaimNo() {
		return claimNo;
	}

	public void setClaimNo(Integer claimNo) {
		this.claimNo = claimNo;
	}

	public Integer getCancelPaymentNo() {
		return cancelPaymentNo;
	}

	public void setCancelPaymentNo(Integer cancelPaymentNo) {
		this.cancelPaymentNo = cancelPaymentNo;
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
