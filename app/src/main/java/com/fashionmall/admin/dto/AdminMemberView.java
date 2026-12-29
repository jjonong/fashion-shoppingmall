package com.fashionmall.admin.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import com.fashionmall.member.service.MemberGradeService;

/** 운영자 회원 관리 화면 응답과 조회 행. 이름·이메일·휴대폰·생년월일은 가린 값만, 원래 값은 {@link Unmasked}(사유·접속 기록) */
public final class AdminMemberView {

	private AdminMemberView() {
	}

	/** 매퍼 조회 행 (가리기 전이라 화면에 그대로 보내지 않음) */
	public record MemberRow(String memberId, String nickname, String memberName, String email, String gradeName, String status,
			LocalDateTime suspendedUntil, LocalDateTime joinedAt, LocalDateTime lastLoginAt) {
	}

	/** @param counts 상태마다 회원 수 (검색 조건은 그대로, ALL = 전체) */
	public record Page(List<MemberRow> rows, Map<String, Integer> counts, int total, int page, int pages, List<Grade> grades) {
	}

	/** 탈퇴 회원 한 줄. @param opinion 탈퇴할 때 쓴 의견 (1년 뒤 지워짐) */
	public record Withdrawal(String memberId, LocalDateTime withdrawnAt, LocalDateTime joinedAt, String reasonName, String opinion) {
	}

	public record WithdrawReason(String code, String name, int count) {
	}

	public record WithdrawalPage(List<Withdrawal> rows, List<WithdrawReason> reasons, int total, int page, int pages) {
	}

	/** 회원 등급 기준표 한 줄. @param members 지금 이 등급인 회원 수 (탈퇴 제외) */
	public record GradeRow(String gradeCode, String gradeName, int gradeLevel, long minScore, BigDecimal pointRate, String slogan, int members,
			String updatedBy, LocalDateTime updatedAt) {
	}

	public record GradeBenefit(String gradeCode, String benefitName, String title, String description) {
	}

	public record GradePage(List<GradeRow> grades, List<GradeBenefit> benefits) {
	}

	public record GradeBody(Long minScore, BigDecimal pointRate, String slogan) {
	}

	public record Grade(String gradeCode, String gradeName) {
	}

	/** @param birthYear 태어난 해만 */
	public record Detail(MemberRow member, String phone, int birthYear, String gender, String joinChannel, String gradeCode,
			LocalDateTime withdrawnAt, LocalDateTime lockedUntil, Summary summary, MemberGradeService.Status score, List<Grade> grades,
			List<StatusHistory> statuses, List<GradeHistory> gradeHistories, List<Login> logins, List<Order> orders) {
	}

	/** @param paidAmount 결제한 금액에서 환불한 금액을 뺀 합계 */
	public record Summary(int orderCount, long paidAmount, long point, int coupons, int reviews, int sessions) {
	}

	public record StatusHistory(String prevStatus, String status, LocalDateTime suspendedUntil, String actorType, String reason, String createdBy,
			LocalDateTime createdAt) {
	}

	public record GradeHistory(String prevGradeName, String gradeName, String changeType, String reason, long totalScore, String createdBy,
			LocalDateTime appliedAt) {
	}

	public record Login(String loginMethod, String result, String channel, String ipAddress, LocalDateTime createdAt) {
	}

	public record Order(String orderNo, String status, long payAmount, int itemCount, String productName, LocalDateTime orderedAt) {
	}

	/** 가림 해제한 개인정보 */
	public record Unmasked(String name, String email, String phone, LocalDate birthDate, List<Address> addresses) {
	}

	public record Address(String recipientName, String phone, String zipcode, String address1, String address2, boolean main) {
	}
}
