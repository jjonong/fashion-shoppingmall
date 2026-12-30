package com.fashionmall.visit;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 머문 시간 기록과 통계 (resources/mapper/visit/StayMapper.xml). 기간은 양 끝 날짜 포함 */
@Mapper
public interface StayMapper {

	/** 그날 그 화면 유형의 합계에 더함 (행이 없으면 만듦) */
	void addPage(@Param("date") LocalDate date, @Param("pageType") String pageType, @Param("views") int views, @Param("seconds") int seconds);

	/** 고객에게 보이는 상품만. 없는 코드면 아무것도 하지 않음 */
	void addProduct(@Param("date") LocalDate date, @Param("productCode") String productCode, @Param("views") int views, @Param("seconds") int seconds);

	/** 머문 시간이 긴 화면 유형부터 */
	List<StayView.PageRow> pages(@Param("from") LocalDate from, @Param("to") LocalDate to);

	/** 기간 안에 본 적 있는 판매 중 상품 @param brands null이면 모든 브랜드 */
	List<StayView.Row> products(@Param("brands") Collection<String> brands, @Param("from") LocalDate from, @Param("to") LocalDate to);

}
