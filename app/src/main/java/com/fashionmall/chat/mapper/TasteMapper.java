package com.fashionmall.chat.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.fashionmall.member.domain.Style;

/** 찜과 구매로 세는 추천 자료. 회원을 알 수 있는 값은 돌려주지 않고, 여러 명이 찾은 상품만 */
@Mapper
public interface TasteMapper {

	/** @param people 찜하거나 산 회원 수 */
	record Wanted(String productCode, long people) {
	}

	record Trend(String name, long people) {
	}

	/** 고른 스타일이 하나라도 겹치는 회원들이 찾은 상품. 스타일이 많이 겹치는 회원일수록, 그 취향에서 유독 많이 찾을수록 앞 */
	List<Wanted> findByTaste(@Param("styles") List<String> styles, @Param("memberId") String memberId, @Param("min") int min, @Param("limit") int limit);

	/** @param by CATEGORY / BRAND / COLOR */
	List<Trend> findTrends(@Param("styles") List<String> styles, @Param("memberId") String memberId, @Param("by") String by, @Param("min") int min);

	/** 이 상품을 찾은 회원들이 함께 찾은 상품 */
	List<Wanted> findTogether(@Param("productCode") String productCode, @Param("min") int min, @Param("limit") int limit);

	List<Style> findMemberStyles(String memberId);
}
