package com.fashionmall.common.desk;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 쇼핑몰·브랜드 매출 목표 (resources/mapper/common/SalesGoalMapper.xml). ym은 YYYYMM */
@Mapper
public interface SalesGoalMapper {

	/** 쇼핑몰 목표 (없으면 null) */
	Long findMallGoal(@Param("ym") String ym);

	/** 하루 매출 (돈이 오간 날만) */
	record DaySales(LocalDate date, long amount) {
	}

	/** sumMallSales와 같은 기준을 날마다 */
	java.util.List<DaySales> findMallDaySales(@Param("from") LocalDate from, @Param("to") LocalDate to);

	/** from부터 to 전날까지의 결제 금액 − 환불 금액 */
	long sumMallSales(@Param("from") LocalDate from, @Param("to") LocalDate to);

	/** 브랜드마다 목표와 from부터 to 전날까지의 판매 금액 */
	List<SalesGoalView.BrandGoal> findBrandGoals(@Param("brands") Collection<String> brands, @Param("ym") String ym, @Param("from") LocalDate from,
			@Param("to") LocalDate to);

	List<SalesGoalView.Goal> findMallGoals(@Param("fromYm") String fromYm);

	List<SalesGoalView.Goal> findGoalsOfBrands(@Param("brands") Collection<String> brands, @Param("fromYm") String fromYm);

	int saveMall(@Param("ym") String ym, @Param("amount") long amount, @Param("actor") String actor);

	int deleteMall(@Param("ym") String ym);

	int saveBrand(@Param("brandId") String brandId, @Param("ym") String ym, @Param("amount") long amount, @Param("actor") String actor);

	int deleteBrand(@Param("brandId") String brandId, @Param("ym") String ym);
}
