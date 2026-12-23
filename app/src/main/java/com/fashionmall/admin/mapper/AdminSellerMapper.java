package com.fashionmall.admin.mapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.fashionmall.admin.dto.AdminSellerView;

/** 운영자 입점사 관리·정산 목록 (resources/mapper/admin/AdminSellerMapper.xml) */
@Mapper
public interface AdminSellerMapper {

	List<AdminSellerView.SellerRow> findSellers(@Param("q") String q, @Param("status") String status, @Param("today") LocalDate today);

	AdminSellerView.Seller findSeller(String sellerId);

	List<AdminSellerView.Brand> findBrands(String sellerId);

	List<AdminSellerView.User> findUsers(String sellerId);

	List<AdminSellerView.History> findHistories(String sellerId);

	// 상태 변경

	String lockBrand(@Param("sellerId") String sellerId, @Param("brandId") String brandId);

	/** 끝나지 않은(배송·구매 확정 전, 결제 대기 포함) 주문 상품 + 진행 중인 반품·교환 수. brandId가 null이면 입점사 전체 */
	int countUnfinished(@Param("sellerId") String sellerId, @Param("brandId") String brandId);

	void updateSellerStatus(@Param("sellerId") String sellerId, @Param("status") String status, @Param("terminatedAt") LocalDateTime terminatedAt,
			@Param("actor") String actor);

	void insertSellerHistory(@Param("sellerId") String sellerId, @Param("prevStatus") String prevStatus, @Param("status") String status,
			@Param("reason") String reason, @Param("actor") String actor);

	void updateBrandStatus(@Param("brandId") String brandId, @Param("status") String status, @Param("closedAt") LocalDateTime closedAt,
			@Param("actor") String actor);

	void insertBrandHistory(@Param("brandId") String brandId, @Param("prevStatus") String prevStatus, @Param("status") String status,
			@Param("actorType") String actorType, @Param("reason") String reason, @Param("actor") String actor);

	/** 마지막 상태 이력이 이 사유의 자동 처리인 일시 중지 브랜드 */
	List<String> findPausedBy(@Param("sellerId") String sellerId, @Param("reason") String reason);

	/** 계약 해지: 브랜드 관리자를 모두 퇴사로, 비밀번호·휴대폰 파기 */
	void retireUsers(@Param("sellerId") String sellerId, @Param("now") LocalDateTime now, @Param("actor") String actor);

	/** 계약 해지: 아직 지급하지 않은 정산서 */
	List<String> findUnpaidMonths(String sellerId);

	void saveCommission(@Param("sellerId") String sellerId, @Param("from") LocalDate from, @Param("rate") BigDecimal rate,
			@Param("reason") String reason, @Param("actor") String actor);

	// 정산

	List<String> findMonths();

	AdminSellerView.SheetSum sumSheets(@Param("ym") String ym, @Param("status") String status, @Param("sellerId") String sellerId);

	List<AdminSellerView.SheetRow> findSheets(@Param("ym") String ym, @Param("status") String status, @Param("sellerId") String sellerId,
			@Param("limit") int limit, @Param("offset") int offset);

	AdminSellerView.LastChange findSheetChange(@Param("sellerId") String sellerId, @Param("ym") String ym);
}
