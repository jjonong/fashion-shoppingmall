package com.fashionmall.brand.mapper;

import java.util.Collection;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.fashionmall.brand.dto.PartnerReviewView;

/** 브랜드 관리자 센터 리뷰 관리: 맡은 브랜드 상품의 게시 중인 리뷰와 답글 */
@Mapper
public interface PartnerReviewMapper {

	PartnerReviewView.Summary summary(@Param("brandIds") Collection<String> brandIds);

	int count(@Param("brandIds") Collection<String> brandIds, @Param("reply") String reply, @Param("rating") Integer rating, @Param("q") String q);

	/**
	 * @param reply N(미답변) / Y(답변함) / null(전체)
	 * @param q     상품 코드 앞자리 또는 상품 이름 (LIKE 특수 문자는 서비스가 이스케이프)
	 */
	List<PartnerReviewView.Row> find(@Param("brandIds") Collection<String> brandIds, @Param("reply") String reply,
			@Param("rating") Integer rating, @Param("q") String q, @Param("offset") int offset, @Param("limit") int limit);

	/** 게시 중인 리뷰 하나 (AI 답글 초안용, 브랜드·상품·옵션·별점·내용·사이즈 평가만). 맡은 브랜드가 아니면 null */
	PartnerReviewView.DraftRow findForDraft(@Param("brandIds") Collection<String> brandIds, @Param("orderNo") String orderNo, @Param("itemNo") int itemNo);

	List<PartnerReviewView.ImageRow> findImages(@Param("rows") List<PartnerReviewView.Row> rows);

	/** 게시 중인 리뷰를 잠그고 브랜드 아이디를 읽음 (숨김·삭제·없는 리뷰는 null) */
	String lockActiveBrand(@Param("orderNo") String orderNo, @Param("itemNo") int itemNo);

	int updateReply(@Param("orderNo") String orderNo, @Param("itemNo") int itemNo, @Param("content") String content, @Param("actor") String actor);

	void insertReply(@Param("orderNo") String orderNo, @Param("itemNo") int itemNo, @Param("content") String content, @Param("actor") String actor);

	int deleteReply(@Param("orderNo") String orderNo, @Param("itemNo") int itemNo);
}
