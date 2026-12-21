package com.fashionmall.order.dto;

import java.time.LocalDateTime;

import com.fashionmall.order.domain.OrderItem;

/**
 * 마이페이지 주문 상세 한 줄: 주문 상세 + 브랜드 이름(주문 당시 영문명·지금 한글명) + 취소 수량·환불액(완료된 결제 취소 상세 합계) +
 * 리뷰 상태 + 마지막 반품·교환 신청 + 배송 완료일시 (매퍼가 채움)
 */
public class MyItemRow extends OrderItem {

	private String brandNameEn;
	private String brandNameKo;
	private int cancelledQty;
	private long refundAmount;
	private String reviewStatus; // ACTIVE/HIDDEN/DELETED, 리뷰가 없으면 null
	private String claimType; // RETURN/EXCHANGE, 신청이 없으면 null
	private String claimStatus;
	private LocalDateTime deliveredAt;
	private int requestedCancelQty; // 브랜드 확인을 기다리는 취소 신청 수량
	private boolean shippedOut; // 송장이 붙은 일반 출고가 있음

	public String getBrandNameEn() { return brandNameEn; }
	public void setBrandNameEn(String brandNameEn) { this.brandNameEn = brandNameEn; }
	public String getBrandNameKo() { return brandNameKo; }
	public void setBrandNameKo(String brandNameKo) { this.brandNameKo = brandNameKo; }
	public int getCancelledQty() { return cancelledQty; }
	public void setCancelledQty(int cancelledQty) { this.cancelledQty = cancelledQty; }
	public long getRefundAmount() { return refundAmount; }
	public void setRefundAmount(long refundAmount) { this.refundAmount = refundAmount; }
	public String getReviewStatus() { return reviewStatus; }
	public void setReviewStatus(String reviewStatus) { this.reviewStatus = reviewStatus; }
	public String getClaimType() { return claimType; }
	public void setClaimType(String claimType) { this.claimType = claimType; }
	public String getClaimStatus() { return claimStatus; }
	public void setClaimStatus(String claimStatus) { this.claimStatus = claimStatus; }
	public int getRequestedCancelQty() { return requestedCancelQty; }
	public void setRequestedCancelQty(int requestedCancelQty) { this.requestedCancelQty = requestedCancelQty; }
	public boolean isShippedOut() { return shippedOut; }
	public void setShippedOut(boolean shippedOut) { this.shippedOut = shippedOut; }
	public LocalDateTime getDeliveredAt() { return deliveredAt; }
	public void setDeliveredAt(LocalDateTime deliveredAt) { this.deliveredAt = deliveredAt; }
}
