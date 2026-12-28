package com.fashionmall.brand.mapper;

import java.util.Collection;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.fashionmall.brand.dto.PartnerQuestionView;

/** 브랜드 관리자 센터: 맡은 브랜드 상품의 게시 중인 문의와 답변 */
@Mapper
public interface PartnerQuestionMapper {

	PartnerQuestionView.Summary summary(@Param("brandIds") Collection<String> brandIds);

	int count(@Param("brandIds") Collection<String> brandIds, @Param("reply") String reply, @Param("type") String type, @Param("q") String q);

	/** @param reply N(미답변) / Y(답변함) / null(전체: 미답변 먼저) */
	List<PartnerQuestionView.Row> find(@Param("brandIds") Collection<String> brandIds, @Param("reply") String reply, @Param("type") String type,
			@Param("q") String q, @Param("offset") int offset, @Param("limit") int limit);

	/** 게시 중인 문의 하나 (AI 답변 초안용). 맡은 브랜드가 아니면 null */
	PartnerQuestionView.Row findOne(@Param("brandIds") Collection<String> brandIds, @Param("productCode") String productCode,
			@Param("questionNo") int questionNo);

	/** 이 상품의 공개 문의에 단 최근 답변 */
	List<PartnerQuestionView.Row> findPublicAnswers(@Param("productCode") String productCode, @Param("limit") int limit);

	/** 게시 중인 문의를 잠그고 브랜드 아이디를 읽음 (숨김·삭제·없는 문의는 null) */
	String lockActiveBrand(@Param("productCode") String productCode, @Param("questionNo") int questionNo);

	int updateAnswer(@Param("productCode") String productCode, @Param("questionNo") int questionNo, @Param("content") String content,
			@Param("actor") String actor);

	void insertAnswer(@Param("productCode") String productCode, @Param("questionNo") int questionNo, @Param("content") String content,
			@Param("actor") String actor);

	int deleteAnswer(@Param("productCode") String productCode, @Param("questionNo") int questionNo);
}
