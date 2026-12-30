package com.fashionmall.admin.mapper;

import java.time.LocalDate;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.fashionmall.admin.dto.AdminStatView;

/** 운영자 통계 (resources/mapper/admin/AdminStatMapper.xml). 기간은 양 끝 날짜 포함 */
@Mapper
public interface AdminStatMapper {

	/** from부터 to까지 날마다 1행 (없는 날은 0) */
	List<AdminStatView.SalesDay> salesDays(@Param("from") LocalDate from, @Param("to") LocalDate to);

	List<AdminStatView.SalesMonth> salesMonths(@Param("from") LocalDate from, @Param("to") LocalDate to);

	List<AdminStatView.Channel> channels(@Param("from") LocalDate from, @Param("to") LocalDate to);

	LocalDate firstVisit();

	/** @param group PRODUCT / BRAND / CATEGORY(대분류) */
	List<AdminStatView.Rank> ranks(@Param("group") String group, @Param("from") LocalDate from, @Param("to") LocalDate to,
			@Param("byAmount") boolean byAmount, @Param("limit") int limit);

	/** 2단계·3단계 카테고리별 판매, 금액이 큰 순. prev = 견줄 기간의 첫날 (from 전날까지) */
	List<AdminStatView.Cat> cats(@Param("prev") LocalDate prev, @Param("from") LocalDate from, @Param("to") LocalDate to);

	List<AdminStatView.Interest> carts(@Param("limit") int limit);

	List<AdminStatView.Interest> likes(@Param("limit") int limit);

	/** 두 사람 이상 검색한 말만 (검색창에 적은 개인정보가 섞일 수 있어서) */
	List<AdminStatView.Keyword> keywords(@Param("from") LocalDate from, @Param("to") LocalDate to, @Param("noResult") boolean noResult,
			@Param("limit") int limit);
}
