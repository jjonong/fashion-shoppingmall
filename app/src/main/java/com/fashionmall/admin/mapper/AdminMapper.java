package com.fashionmall.admin.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.fashionmall.admin.domain.AdminAccessLog;
import com.fashionmall.admin.domain.AdminLogin;
import com.fashionmall.admin.domain.AdminRole;
import com.fashionmall.admin.domain.AdminRoleHistory;
import com.fashionmall.admin.domain.AdminUser;
import com.fashionmall.admin.dto.AdminView;

/** 운영자 계정·권한·접속 기록과 상품 검수 조회 (resources/mapper/admin/AdminMapper.xml) */
@Mapper
public interface AdminMapper {

	// 계정·로그인
	AdminUser findUser(String adminId);

	AdminRole findRole(String roleCode);

	List<String> findPermissions(String roleCode);

	AdminLogin lockLogin(String adminId);

	void updateLogin(AdminLogin login);

	void insertAccessLog(AdminAccessLog log);

	/** 계정·권한을 바꾸는 처리를 한 번에 하나씩 (최고관리자 역할 행을 잠금) */
	String lockAccounts();

	void insertUser(AdminUser user);

	void insertLogin(@Param("adminId") String adminId, @Param("actor") String actor);

	void updateUser(AdminUser user);

	void insertHistory(AdminRoleHistory history);

	List<AdminView.Account> findAccounts();

	List<AdminView.History> findHistories(@Param("limit") int limit);

	void insertRole(AdminRole role);

	List<AdminRole> findRoles();

	List<String> findActiveIds(String roleCode);

	void deletePermission(@Param("roleCode") String roleCode, @Param("permission") String permission);

	void insertPermission(@Param("roleCode") String roleCode, @Param("permission") String permission, @Param("actor") String actor);

	// 접속 기록 (type·adminId는 null이면 전체)
	int countLogs(@Param("adminId") String adminId, @Param("type") String type);

	List<AdminView.LogRow> findLogs(@Param("adminId") String adminId, @Param("type") String type, @Param("limit") int limit,
			@Param("offset") int offset);

	// 대시보드
	long countPendingProducts();

	long countOldCancelRequests(LocalDateTime before);

	long countPaidOrders(@Param("from") LocalDateTime from);

	/** from부터 to까지 날마다 1행 (없는 날은 0) */
	List<AdminView.DayStat> findDayStats(@Param("from") java.time.LocalDate from, @Param("to") java.time.LocalDate to);

	long countJoinedMembers();

	long countSettlements(String status);

	long countMembers(String status);

	long countLockedAdmins();

	// 오늘의 현황
	record Desk(long paymentWaiting, long cancelRequested, long returnRequested, long exchangeRequested, long unanswered, long todayReviews,
			long restockWaiting) {
	}

	Desk findDesk(@Param("today") LocalDateTime today);

	List<AdminView.Recent> recentOrders(@Param("limit") int limit);

	List<AdminView.Recent> recentQuestions(@Param("limit") int limit);

	List<AdminView.Recent> recentReviews(@Param("limit") int limit);

	List<AdminView.Terms> findTerms(@Param("now") LocalDateTime now);

	// 포인트 내역
	record PointSum(int total, long plus, long minus) {
	}

	PointSum sumPoints(@Param("type") String type, @Param("memberId") String memberId, @Param("from") LocalDateTime from);

	List<AdminView.PointRow> findPoints(@Param("type") String type, @Param("memberId") String memberId, @Param("from") LocalDateTime from,
			@Param("limit") int limit, @Param("offset") int offset);

	List<AdminView.PointCode> findPointTypes();

	List<AdminView.InspectLog> findInspectLogs(@Param("limit") int limit);

	// 상품 검수
	int countInspect(@Param("status") String status, @Param("q") String q);

	List<AdminView.InspectRow> findInspect(@Param("status") String status, @Param("q") String q, @Param("limit") int limit,
			@Param("offset") int offset);

	AdminView.InspectRow findInspectRow(String productCode);
}
