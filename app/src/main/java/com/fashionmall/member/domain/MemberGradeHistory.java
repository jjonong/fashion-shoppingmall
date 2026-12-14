package com.fashionmall.member.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** [회원 등급 이력] member_grade_history 테이블 한 행 */
public class MemberGradeHistory {

	private String memberId; // 회원 아이디
	private Integer historyNo; // 이력 번호
	private String prevGradeCode; // 이전 회원 등급 코드
	private String gradeCode; // 회원 등급 코드
	private String changeType; // 변경 유형
	private String reason; // 변경 사유
	private Long purchaseScore = 0L; // 회원 구매 금액 점수 (DB 기본값)
	private Long activityScore = 0L; // 회원 활동포인트 점수 (DB 기본값)
	private Long totalScore = 0L; // 회원 등급 점수 합계 (DB 기본값)
	private LocalDate scoreFrom; // 등급 점수 산정 시작일
	private LocalDate scoreTo; // 등급 점수 산정 종료일
	private LocalDateTime appliedAt; // 회원 등급 적용일시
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

	public String getPrevGradeCode() {
		return prevGradeCode;
	}

	public void setPrevGradeCode(String prevGradeCode) {
		this.prevGradeCode = prevGradeCode;
	}

	public String getGradeCode() {
		return gradeCode;
	}

	public void setGradeCode(String gradeCode) {
		this.gradeCode = gradeCode;
	}

	public String getChangeType() {
		return changeType;
	}

	public void setChangeType(String changeType) {
		this.changeType = changeType;
	}

	public String getReason() {
		return reason;
	}

	public void setReason(String reason) {
		this.reason = reason;
	}

	public Long getPurchaseScore() {
		return purchaseScore;
	}

	public void setPurchaseScore(Long purchaseScore) {
		this.purchaseScore = purchaseScore;
	}

	public Long getActivityScore() {
		return activityScore;
	}

	public void setActivityScore(Long activityScore) {
		this.activityScore = activityScore;
	}

	public Long getTotalScore() {
		return totalScore;
	}

	public void setTotalScore(Long totalScore) {
		this.totalScore = totalScore;
	}

	public LocalDate getScoreFrom() {
		return scoreFrom;
	}

	public void setScoreFrom(LocalDate scoreFrom) {
		this.scoreFrom = scoreFrom;
	}

	public LocalDate getScoreTo() {
		return scoreTo;
	}

	public void setScoreTo(LocalDate scoreTo) {
		this.scoreTo = scoreTo;
	}

	public LocalDateTime getAppliedAt() {
		return appliedAt;
	}

	public void setAppliedAt(LocalDateTime appliedAt) {
		this.appliedAt = appliedAt;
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
