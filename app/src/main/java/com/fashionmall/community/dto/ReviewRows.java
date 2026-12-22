package com.fashionmall.community.dto;

import java.time.LocalDateTime;

/** 리뷰 쓰기 조회 줄 (resources/mapper/community/ReviewWriteMapper.xml) */
public final class ReviewRows {

	private ReviewRows() {
	}

	/** 리뷰를 쓸 주문 상세 한 줄: 주문·상품 스냅샷 + 품목 유형(사이즈·발볼 질문) + 배송 완료일시 + 리뷰 상태(없으면 null) */
	public static class Target {
		private String orderNo;
		private int itemNo;
		private String memberId;
		private String orderStatus;
		private String brandId;
		private String brandNameEn;
		private String productCode;
		private String productName;
		private String brandColorName;
		private String sizeLabel;
		private int quantity;
		private long listPrice;
		private long salePrice;
		private long extraPrice;
		private String status;
		private LocalDateTime confirmedAt;
		private LocalDateTime deliveredAt;
		private String itemType;
		private String reviewStatus;

		public String getOrderNo() { return orderNo; }
		public void setOrderNo(String orderNo) { this.orderNo = orderNo; }
		public int getItemNo() { return itemNo; }
		public void setItemNo(int itemNo) { this.itemNo = itemNo; }
		public String getMemberId() { return memberId; }
		public void setMemberId(String memberId) { this.memberId = memberId; }
		public String getOrderStatus() { return orderStatus; }
		public void setOrderStatus(String orderStatus) { this.orderStatus = orderStatus; }
		public String getBrandId() { return brandId; }
		public void setBrandId(String brandId) { this.brandId = brandId; }
		public String getBrandNameEn() { return brandNameEn; }
		public void setBrandNameEn(String brandNameEn) { this.brandNameEn = brandNameEn; }
		public String getProductCode() { return productCode; }
		public void setProductCode(String productCode) { this.productCode = productCode; }
		public String getProductName() { return productName; }
		public void setProductName(String productName) { this.productName = productName; }
		public String getBrandColorName() { return brandColorName; }
		public void setBrandColorName(String brandColorName) { this.brandColorName = brandColorName; }
		public String getSizeLabel() { return sizeLabel; }
		public void setSizeLabel(String sizeLabel) { this.sizeLabel = sizeLabel; }
		public int getQuantity() { return quantity; }
		public void setQuantity(int quantity) { this.quantity = quantity; }
		public long getListPrice() { return listPrice; }
		public void setListPrice(long listPrice) { this.listPrice = listPrice; }
		public long getSalePrice() { return salePrice; }
		public void setSalePrice(long salePrice) { this.salePrice = salePrice; }
		public long getExtraPrice() { return extraPrice; }
		public void setExtraPrice(long extraPrice) { this.extraPrice = extraPrice; }
		public String getStatus() { return status; }
		public void setStatus(String status) { this.status = status; }
		public LocalDateTime getConfirmedAt() { return confirmedAt; }
		public void setConfirmedAt(LocalDateTime confirmedAt) { this.confirmedAt = confirmedAt; }
		public LocalDateTime getDeliveredAt() { return deliveredAt; }
		public void setDeliveredAt(LocalDateTime deliveredAt) { this.deliveredAt = deliveredAt; }
		public String getItemType() { return itemType; }
		public void setItemType(String itemType) { this.itemType = itemType; }
		public String getReviewStatus() { return reviewStatus; }
		public void setReviewStatus(String reviewStatus) { this.reviewStatus = reviewStatus; }

		/** 리뷰 작성 기한의 시작: 배송 완료일시 (출고 기록이 없으면 구매확정일시) */
		public LocalDateTime deliveredOrConfirmed() {
			return deliveredAt != null ? deliveredAt : confirmedAt;
		}
	}

	/** 사진 주소로 찾은 리뷰의 상태와 작성 회원 (사진 보기 권한) */
	public record ImageOwner(String memberId, String status) {
	}
}
