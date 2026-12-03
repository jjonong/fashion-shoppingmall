package com.fashionmall.order.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** [주문 상세] order_item 테이블 한 행 */
public class OrderItem {

	private String orderNo; // 주문 번호
	private Integer itemNo; // 주문 상세 번호
	private String brandId; // 브랜드 아이디
	private String productCode; // 상품 코드
	private Integer optionNo; // 옵션 번호
	private String productName; // 상품 이름
	private String brandColorName; // 브랜드 색상 이름
	private String sizeLabel; // 사이즈
	private Long listPrice; // 정가
	private Long salePrice; // 판매가
	private Long extraPrice = 0L; // 추가 금액 (DB 기본값)
	private Integer quantity; // 수량
	private Long discountAmount = 0L; // 할인 금액 (DB 기본값)
	private Long pointAmount = 0L; // 포인트 사용 금액 (DB 기본값)
	private Integer earnPoint = 0; // 적립 예정 포인트 (DB 기본값)
	private BigDecimal commissionRate; // 수수료율
	private String status = "ORDERED"; // 상태 (DB 기본값)
	private LocalDateTime confirmedAt; // 구매확정일시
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

	public Integer getOptionNo() {
		return optionNo;
	}

	public void setOptionNo(Integer optionNo) {
		this.optionNo = optionNo;
	}

	public String getProductName() {
		return productName;
	}

	public void setProductName(String productName) {
		this.productName = productName;
	}

	public String getBrandColorName() {
		return brandColorName;
	}

	public void setBrandColorName(String brandColorName) {
		this.brandColorName = brandColorName;
	}

	public String getSizeLabel() {
		return sizeLabel;
	}

	public void setSizeLabel(String sizeLabel) {
		this.sizeLabel = sizeLabel;
	}

	public Long getListPrice() {
		return listPrice;
	}

	public void setListPrice(Long listPrice) {
		this.listPrice = listPrice;
	}

	public Long getSalePrice() {
		return salePrice;
	}

	public void setSalePrice(Long salePrice) {
		this.salePrice = salePrice;
	}

	public Long getExtraPrice() {
		return extraPrice;
	}

	public void setExtraPrice(Long extraPrice) {
		this.extraPrice = extraPrice;
	}

	public Integer getQuantity() {
		return quantity;
	}

	public void setQuantity(Integer quantity) {
		this.quantity = quantity;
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

	public Integer getEarnPoint() {
		return earnPoint;
	}

	public void setEarnPoint(Integer earnPoint) {
		this.earnPoint = earnPoint;
	}

	public BigDecimal getCommissionRate() {
		return commissionRate;
	}

	public void setCommissionRate(BigDecimal commissionRate) {
		this.commissionRate = commissionRate;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
	}

	public LocalDateTime getConfirmedAt() {
		return confirmedAt;
	}

	public void setConfirmedAt(LocalDateTime confirmedAt) {
		this.confirmedAt = confirmedAt;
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
