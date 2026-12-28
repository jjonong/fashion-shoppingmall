package com.fashionmall.community.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.fashionmall.community.domain.ProductQuestion;
import com.fashionmall.community.dto.QuestionView;

/** 상품 문의 (resources/mapper/community/QuestionMapper.xml): 상품 상세 목록과 회원 본인의 쓰기·고치기·지우기 */
@Mapper
public interface QuestionMapper {

	int count(@Param("productCode") String productCode, @Param("type") String type);

	List<QuestionView.Row> find(@Param("productCode") String productCode, @Param("type") String type, @Param("limit") int limit,
			@Param("offset") int offset);

	int countMine(@Param("memberId") String memberId);

	List<QuestionView.Row> findMine(@Param("memberId") String memberId, @Param("limit") int limit, @Param("offset") int offset);

	/** 문의 번호를 매기는 동안 같은 상품의 다른 문의를 기다리게 함 */
	String lockProduct(@Param("productCode") String productCode);

	int nextNo(@Param("productCode") String productCode);

	void insert(ProductQuestion q);

	ProductQuestion lock(@Param("productCode") String productCode, @Param("questionNo") int questionNo);

	boolean hasAnswer(@Param("productCode") String productCode, @Param("questionNo") int questionNo);

	int update(ProductQuestion q);

	int markDeleted(@Param("productCode") String productCode, @Param("questionNo") int questionNo, @Param("memberId") String memberId,
			@Param("now") LocalDateTime now);
}
