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

	/** 오늘의 현황 상자. code = ORDER/CLAIM/PRODUCT/FEEDBACK, 권한이 있는 상자만 */
	public record Card(String code, List<Todo> items) {
	}

	/** 최근 목록 한 줄. id는 주문 번호 또는 상품 코드 */
	public record Recent(String id, String title, String note, LocalDateTime at) {
	}

	/** 최근 주문·문의·후기 5개씩 (권한이 없으면 null) */
	public record Recents(List<Recent> orders, List<Recent> questions, List<Recent> reviews) {
	}

	/** 약관 버전 하나. @param now 지금 적용 중인 버전 */
	public record Terms(String termsType, int version, String termsName, String pointName, boolean required, String content,
			LocalDateTime announcedAt, LocalDateTime effectiveAt, boolean now) {
	}

	/** 포인트 내역 한 줄 (모든 회원). @param memberId 회원 조회 권한이 없으면 가린 값 */
	public record PointRow(LocalDateTime at, String memberId, String changeName, int changePoint, int afterBalance, String reason, String orderNo,
			String actor) {
	}

	public record PointCode(String code, String name) {
	}

	/** @param plus 조건에 맞는 적립 합계, minus = 차감 합계 */
	public record PointPage(List<PointRow> rows, List<PointCode> types, long plus, long minus, int total, int page, int pages) {
	}

	/** @param goal 이번 달 매출 목표 (주문 관리 권한이 없으면 null) */
	public record Dashboard(List<Card> cards, Recents recents, List<Todo> todos, Stats stats,
			com.fashionmall.common.desk.DeskCharts charts, com.fashionmall.common.desk.SalesGoalView goal, List<InspectLog> inspects, List<LogRow> myLogs) {
	}

	/**
	 * 그래프: 최근 30일(오늘이 마지막, 없는 날은 0) + 총 회원 수(탈퇴 제외)
	 * @param sales 같은 날들의 매출 (주문 관리 권한이 없으면 null)
	 */
	public record Stats(List<DayStat> days, long memberTotal, List<Long> sales) {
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

	/** @param checks 확인할 점의 개수 (검수 대기만, 아니면 null) @param aiSeen AI가 본 결과도 센 것인지 */
	public record InspectItem(InspectRow row, String inspectText, String imageUrl, Integer checks, boolean aiSeen) {
	}

	public record InspectPage(List<InspectItem> rows, int total, int page, int pages, String status) {
	}

	/** @param names 코드 → 이름 ("MATERIAL:WOOL" → 울) @param ai 사진을 AI로 확인할 수 있는지 */
	public record InspectDetail(InspectRow row, String categoryPath, PartnerProductView.Edit product, Map<String, String> names, boolean ai) {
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
