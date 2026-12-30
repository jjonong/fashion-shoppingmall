package com.fashionmall.visit;

import java.time.LocalDate;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface VisitMapper {

	/** 그날 첫 화면이면 1행을 넣고, 아니면 페이지뷰 수 +1 */
	void count(@Param("date") LocalDate date, @Param("visitorKey") String visitorKey, @Param("channel") String channel);

}
