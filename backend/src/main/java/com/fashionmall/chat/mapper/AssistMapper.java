package com.fashionmall.chat.mapper;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 운영 비서가 쓰는 집계. 칸 이름(한글)이 화면 표의 머리글이 된다. 모두 개수·합계이고 회원·주문을 알 수 있는 값은 넣지 않는다.
 * 기간은 from 0시부터 to 끝까지.
 */
@Mapper
public interface AssistMapper {

	List<LinkedHashMap<String, Object>> visits(@Param("from") LocalDate from, @Param("to") LocalDate to, @Param("byDay") boolean byDay);

	/** @param group BRAND / CATEGORY / PRODUCT / DAY, brand = 브랜드 이름 일부 (null이면 전체) */
	List<LinkedHashMap<String, Object>> sales(@Param("from") LocalDate from, @Param("to") LocalDate to, @Param("group") String group,
			@Param("brand") String brand, @Param("byQuantity") boolean byQuantity, @Param("limit") int limit);

	/** 기간 전체의 주문 수·판매 수량·판매 금액 (sales와 같은 기준) */
	LinkedHashMap<String, Object> salesTotal(@Param("from") LocalDate from, @Param("to") LocalDate to, @Param("brand") String brand);

	/** @param type RETURN / EXCHANGE, group = BRAND / PRODUCT / REASON. 철회한 신청은 뺌 */
	List<LinkedHashMap<String, Object>> claims(@Param("from") LocalDate from, @Param("to") LocalDate to, @Param("type") String type,
			@Param("group") String group, @Param("brand") String brand, @Param("limit") int limit);

	/** 결제 뒤 주문 취소 신청 (철회한 신청은 뺌) */
	List<LinkedHashMap<String, Object>> cancels(@Param("from") LocalDate from, @Param("to") LocalDate to, @Param("group") String group,
			@Param("brand") String brand, @Param("limit") int limit);

	List<LinkedHashMap<String, Object>> lowStocks(@Param("max") int max, @Param("brand") String brand, @Param("limit") int limit);

	List<LinkedHashMap<String, Object>> keywords(@Param("from") LocalDate from, @Param("to") LocalDate to, @Param("noResult") boolean noResult,
			@Param("limit") int limit);

	List<LinkedHashMap<String, Object>> feedback(@Param("from") LocalDate from, @Param("to") LocalDate to, @Param("limit") int limit);

	List<LinkedHashMap<String, Object>> reviews(@Param("from") LocalDate from, @Param("to") LocalDate to, @Param("maxRating") int maxRating,
			@Param("brand") String brand, @Param("limit") int limit);

	List<LinkedHashMap<String, Object>> settlements(String ym);
}
