package com.fashionmall.admin.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.fashionmall.admin.dto.AdminReviewView;

/** 운영자 리뷰 관리 (resources/mapper/admin/AdminReviewMapper.xml). 작성자가 지운 리뷰는 나오지 않음 */
@Mapper
public interface AdminReviewMapper {

	int count(@Param("status") String status, @Param("rating") Integer rating, @Param("photo") boolean photo, @Param("q") String q);

	List<AdminReviewView.Row> find(@Param("status") String status, @Param("rating") Integer rating, @Param("photo") boolean photo,
			@Param("q") String q, @Param("limit") int limit, @Param("offset") int offset);

	/** 게시 → 숨김 (바뀐 행 수) */
	int hide(@Param("orderNo") String orderNo, @Param("itemNo") int itemNo, @Param("reason") String reason, @Param("now") LocalDateTime now,
			@Param("actor") String actor);

	/** 숨김 → 게시 (바뀐 행 수) */
	int show(@Param("orderNo") String orderNo, @Param("itemNo") int itemNo, @Param("actor") String actor);
}
