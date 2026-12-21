package com.fashionmall.delivery.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** [출고] delivery_shipment 테이블 한 행 */
public class DeliveryShipment {

	private String orderNo; // 주문 번호
	private Integer shipmentNo; // 출고 번호
	private String brandId; // 브랜드 아이디
	private Integer claimNo; // 반품·교환 신청 번호
	private String status = "READY"; // 상태 (DB 기본값)
	private String carrierCode; // 택배사 코드
	private String invoiceNo; // 송장 번호
	private LocalDate plannedShipDate; // 발송 예정일
	private LocalDateTime invoicedAt; // 송장 입력일시
	private LocalDateTime shippedAt; // 배송 시작일시
	private LocalDateTime deliveredAt; // 배송 완료일시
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

	public Integer getShipmentNo() {
		return shipmentNo;
	}

	public void setShipmentNo(Integer shipmentNo) {
		this.shipmentNo = shipmentNo;
	}

	public String getBrandId() {
		return brandId;
	}

	public void setBrandId(String brandId) {
		this.brandId = brandId;
	}

	public Integer getClaimNo() {
		return claimNo;
	}

	public void setClaimNo(Integer claimNo) {
		this.claimNo = claimNo;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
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

	public LocalDate getPlannedShipDate() {
		return plannedShipDate;
	}

	public void setPlannedShipDate(LocalDate plannedShipDate) {
		this.plannedShipDate = plannedShipDate;
	}

	public LocalDateTime getInvoicedAt() {
		return invoicedAt;
	}

	public void setInvoicedAt(LocalDateTime invoicedAt) {
		this.invoicedAt = invoicedAt;
	}

	public LocalDateTime getShippedAt() {
		return shippedAt;
	}

	public void setShippedAt(LocalDateTime shippedAt) {
		this.shippedAt = shippedAt;
	}

	public LocalDateTime getDeliveredAt() {
		return deliveredAt;
	}

	public void setDeliveredAt(LocalDateTime deliveredAt) {
		this.deliveredAt = deliveredAt;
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
