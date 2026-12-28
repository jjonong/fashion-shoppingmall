package com.fashionmall.admin.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.fashionmall.admin.dto.AdminQuestionView;

/** 운영자 상품 문의 관리 (resources/mapper/admin/AdminQuestionMapper.xml). 작성자가 지운 문의는 나오지 않음 */
@Mapper
public interface AdminQuestionMapper {

	int count(@Param("status") String status, @Param("type") String type, @Param("q") String q);

	List<AdminQuestionView.Row> find(@Param("status") String status, @Param("type") String type, @Param("q") String q, @Param("limit") int limit,
			@Param("offset") int offset);

	int hide(@Param("productCode") String productCode, @Param("questionNo") int questionNo, @Param("reason") String reason,
			@Param("now") LocalDateTime now, @Param("actor") String actor);

	int show(@Param("productCode") String productCode, @Param("questionNo") int questionNo, @Param("actor") String actor);
}
