package com.fashionmall.product.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 검색: 검색 기록·최근 검색어·인기 검색어·연관 검색어 */
@Mapper
public interface SearchMapper {

	int insertLog(@Param("visitorKey") String visitorKey, @Param("memberId") String memberId, @Param("keyword") String keyword,
			@Param("resultCount") int resultCount, @Param("inputType") String inputType, @Param("channel") String channel,
			@Param("actor") String actor, @Param("now") LocalDateTime now);

	List<String> findRelated(@Param("keyword") String keyword, @Param("minCount") int minCount, @Param("limit") int limit);

	List<String> findPopular(@Param("since") LocalDateTime since, @Param("limit") int limit);

	List<String> findRecent(@Param("memberId") String memberId, @Param("visitorKey") String visitorKey, @Param("limit") int limit);

	int deleteRecent(@Param("memberId") String memberId, @Param("visitorKey") String visitorKey, @Param("keyword") String keyword);

	int deleteOld(@Param("before") LocalDateTime before);

	int upsertRelated(@Param("since") LocalDateTime since, @Param("now") LocalDateTime now, @Param("gapMinutes") int gapMinutes);

	int zeroStaleRelated(@Param("since") LocalDateTime since, @Param("now") LocalDateTime now, @Param("gapMinutes") int gapMinutes);

	int deleteStaleRelated(@Param("since") LocalDateTime since, @Param("now") LocalDateTime now, @Param("gapMinutes") int gapMinutes);

}
