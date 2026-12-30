package com.fashionmall.common.desk;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 대시보드 그림 (resources/mapper/common/DeskChartMapper.xml). brands가 null이면 모든 브랜드 */
@Mapper
public interface DeskChartMapper {

	/** from부터 to 전날까지 결제한 주문 */
	List<DeskCharts.Hour> findHours(@Param("brands") Collection<String> brands, @Param("from") LocalDate from, @Param("to") LocalDate to);

	List<DeskCharts.TopRow> findTops(@Param("brands") Collection<String> brands, @Param("from") LocalDate from, @Param("limit") int limit);

	/** 2단계 카테고리별 판매, 많이 팔린 금액 순 */
	List<DeskCharts.Cat> findCats(@Param("brands") Collection<String> brands, @Param("from") LocalDate from);

	/** 입점사·주문 상품 상태별 판매 금액과 예상 수수료 (모든 브랜드) */
	List<DeskCharts.Flow> findFlows(@Param("from") LocalDate from);

	/** 재고가 low개 이하이거나 30일 안에 다 팔릴 옵션, 먼저 떨어질 순 */
	List<DeskCharts.StockRow> findStocks(@Param("brands") Collection<String> brands, @Param("from") LocalDate from, @Param("low") int low,
			@Param("limit") int limit);
}
