package com.fashionmall.benefit.domain;

import java.time.LocalDateTime;

/** [포인트 내역] member_point_history 테이블 한 행 */
public class MemberPointHistory {

	private String memberId; // 회원 아이디
	private Integer historyNo; // 이력 번호
	private String changeType; // 변경 유형
	private Integer changePoint; // 변경 포인트
	private Integer afterPointBalance; // 변경 후 포인트 잔액
	private Integer remainingPoint; // 남은 포인트
	private LocalDateTime expiresAt; // 만료일시
	private String orderNo; // 주문 번호
	private Integer itemNo; // 주문 상세 번호
	private String reason; // 변경 사유
	private String createdBy; // 등록자
	private String updatedBy; // 수정자
	private LocalDateTime createdAt; // 등록일시
	private LocalDateTime updatedAt; // 수정일시

	public String getMemberId() {
		return memberId;
	}

	public void setMemberId(String memberId) {
		this.memberId = memberId;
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

	public Integer getChangePoint() {
		return changePoint;
	}

	public void setChangePoint(Integer changePoint) {
		this.changePoint = changePoint;
	}

	public Integer getAfterPointBalance() {
		return afterPointBalance;
	}

	public void setAfterPointBalance(Integer afterPointBalance) {
		this.afterPointBalance = afterPointBalance;
	}

	public Integer getRemainingPoint() {
		return remainingPoint;
	}

	public void setRemainingPoint(Integer remainingPoint) {
		this.remainingPoint = remainingPoint;
	}

	public LocalDateTime getExpiresAt() {
		return expiresAt;
	}

	public void setExpiresAt(LocalDateTime expiresAt) {
		this.expiresAt = expiresAt;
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
