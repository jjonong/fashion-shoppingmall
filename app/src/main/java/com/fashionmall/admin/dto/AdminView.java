package com.fashionmall.admin.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import com.fashionmall.brand.dto.PartnerProductView;

/** 운영자 페이지 화면 응답과 조회 행 */
public final class AdminView {

	private AdminView() {
	}

	/** 처리할 일 한 칸: 이 권한이 있는 운영자에게만 보냄 */
	public record Todo(String code, String label, long count) {
	}

	public record Dashboard(List<Todo> todos, Stats stats, List<InspectLog> inspects, List<LogRow> myLogs) {
	}

	/** 그래프: 최근 30일(오늘이 마지막, 없는 날은 0) + 총 회원 수(탈퇴 제외) */
	public record Stats(List<DayStat> days, long memberTotal) {
	}

	/** 하루 숫자: 방문자·페이지뷰·가입자·결제 완료 주문 */
	public record DayStat(java.time.LocalDate date, long visitors, long pageViews, long joins, long paidOrders) {
	}

	public record InspectLog(LocalDateTime at, String productCode, String productName, String brandNameEn, String actionType, String actor,
			String reason) {
	}

	// ===== 상품 검수 =====

	public record InspectRow(String productCode, String productName, String brandNameEn, String sellerName, String categoryName,
			long listPrice, long salePrice, String inspectStatus, String status, LocalDateTime saleStartedAt, LocalDateTime requestedAt,
			int rejectCount, String brandStatus) {
	}

	public record InspectItem(InspectRow row, String inspectText, String imageUrl) {
	}

	public record InspectPage(List<InspectItem> rows, int total, int page, int pages, String status) {
	}

	/** @param names 코드 → 이름 ("MATERIAL:WOOL" → 울) */
	public record InspectDetail(InspectRow row, String categoryPath, PartnerProductView.Edit product, Map<String, String> names) {
	}

	// ===== 운영자 계정 =====

	public record Account(String adminId, String adminName, String email, String roleCode, String roleName, String status,
			LocalDateTime retiredAt, boolean otpRegistered, LocalDateTime lastLoginAt, LocalDateTime lockedAt, LocalDate createdOn) {
	}

	public record History(String adminId, int historyNo, String actionType, String prevRoleName, String roleName, String reason,
			String createdBy, LocalDateTime createdAt) {
	}

	public record AccountPage(List<Account> accounts, List<History> histories, List<Role> roles, List<Permission> permissions) {
	}

	/** @param count 이 역할의 활동 중인 운영자 수 */
	public record Role(String roleCode, String roleName, String description, int count, List<String> permissions) {
	}

	public record Permission(String code, String name) {
	}

	/** 임시 비밀번호는 이 응답에서 한 번만 (DB에는 해시만) */
	public record Issued(String adminId, String tempPassword, String message) {
	}

	// ===== 접속 기록 =====

	public record LogRow(String adminId, String adminName, int logNo, String accessType, String memberId, String orderNo, String accessDetail,
			String ipAddress, LocalDateTime createdAt) {
	}

	public record LogPage(List<LogRow> rows, int total, int page, int pages) {
	}
}
