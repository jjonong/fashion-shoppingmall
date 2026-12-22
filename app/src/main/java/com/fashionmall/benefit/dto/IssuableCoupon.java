package com.fashionmall.benefit.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** 발급할 쿠폰(쿠폰 정의 + 적용 대상 + 발급 조건). 회원 쿠폰 번호는 0 */
public class IssuableCoupon extends UsableCoupon {

	private String brandNameEn;
	private String issueType; // DOWNLOAD/AUTO/CODE/ADMIN
	private String gradeCode; // 등급 쿠폰이면 받을 수 있는 등급
	private Integer issueLimitCount; // 선착순 총 발급 수량 (NULL이면 제한 없음)
	private int issuedCount;
	private int perMemberLimit;
	private LocalDateTime issueStartAt;
	private LocalDateTime issueEndAt;
	private Integer validDays;
	private LocalDateTime validEndAt;
	private String status;

	/** 오늘 받으면 끝나는 시각: 사용 가능 일수면 오늘 + 일수의 23:59:59, 아니면 사용 종료일시 */
	public LocalDateTime expiresAtIfIssued(LocalDate today) {
		return validDays != null ? today.plusDays(validDays).atTime(LocalTime.of(23, 59, 59)) : validEndAt;
	}

	public boolean soldOut() {
		return issueLimitCount != null && issuedCount >= issueLimitCount;
	}

	public String getBrandNameEn() { return brandNameEn; }
	public void setBrandNameEn(String brandNameEn) { this.brandNameEn = brandNameEn; }
	public String getIssueType() { return issueType; }
	public void setIssueType(String issueType) { this.issueType = issueType; }
	public String getGradeCode() { return gradeCode; }
	public void setGradeCode(String gradeCode) { this.gradeCode = gradeCode; }
	public Integer getIssueLimitCount() { return issueLimitCount; }
	public void setIssueLimitCount(Integer issueLimitCount) { this.issueLimitCount = issueLimitCount; }
	public int getIssuedCount() { return issuedCount; }
	public void setIssuedCount(int issuedCount) { this.issuedCount = issuedCount; }
	public int getPerMemberLimit() { return perMemberLimit; }
	public void setPerMemberLimit(int perMemberLimit) { this.perMemberLimit = perMemberLimit; }
	public LocalDateTime getIssueStartAt() { return issueStartAt; }
	public void setIssueStartAt(LocalDateTime issueStartAt) { this.issueStartAt = issueStartAt; }
	public LocalDateTime getIssueEndAt() { return issueEndAt; }
	public void setIssueEndAt(LocalDateTime issueEndAt) { this.issueEndAt = issueEndAt; }
	public Integer getValidDays() { return validDays; }
	public void setValidDays(Integer validDays) { this.validDays = validDays; }
	public LocalDateTime getValidEndAt() { return validEndAt; }
	public void setValidEndAt(LocalDateTime validEndAt) { this.validEndAt = validEndAt; }
	public String getStatus() { return status; }
	public void setStatus(String status) { this.status = status; }
}
