package com.fashionmall.community.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.fashionmall.community.domain.ProductReview;
import com.fashionmall.community.domain.ProductReviewImage;
import com.fashionmall.community.domain.ProductReviewReply;
import com.fashionmall.community.dto.ReviewSection;
import com.fashionmall.community.dto.ReviewView;
import com.fashionmall.member.domain.MemberBody;

/**
 * 상품 리뷰 조회. 게시 상태(ACTIVE) 리뷰만.
 * 포토 리뷰 = 포토 리뷰 여부 Y, 나와 비슷한 체형 = 보는 회원 체형 기준 키·몸무게 ±range + 체형을 공개한 리뷰.
 */
@Mapper
public interface ReviewMapper {

	/**
	 * @param me 보는 회원의 체형 (null이면 비슷한 체형 거르기 없음)
	 */
	List<ReviewView> findReviews(@Param("productCode") String productCode, @Param("photo") boolean photo,
			@Param("similar") boolean similar, @Param("me") MemberBody me, @Param("range") int range);

	/** 조건별 리뷰 수: total·photoCount·similarCount·bothCount만 채움 */
	ReviewSection countReviews(@Param("productCode") String productCode, @Param("me") MemberBody me,
			@Param("range") int range);

	List<ProductReviewImage> findImages(String productCode);

	List<ProductReviewReply> findReplies(String productCode);

	// ---------------------------------------------------------------- 도움돼요

	/** 상품의 게시 리뷰 키(주문 번호·주문 상세 번호)와 작성 회원 */
	List<ProductReview> findReviewKeys(String productCode);

	/** 이 회원이 도움돼요를 누른 이 상품의 리뷰 키 */
	List<ProductReview> findHelpfulKeys(@Param("productCode") String productCode, @Param("memberId") String memberId);

	/** 이미 눌렀으면 PK 충돌(DuplicateKeyException) */
	void insertHelpful(@Param("orderNo") String orderNo, @Param("itemNo") int itemNo, @Param("memberId") String memberId);

	/** 지운 행 수 (0이면 누르지 않았던 것) */
	int deleteHelpful(@Param("orderNo") String orderNo, @Param("itemNo") int itemNo, @Param("memberId") String memberId);

	/** 리뷰의 도움돼요 수 ±1 (원본인 도움돼요 행과 같은 트랜잭션) */
	void addHelpfulCount(@Param("orderNo") String orderNo, @Param("itemNo") int itemNo, @Param("delta") int delta);

	int findHelpfulCount(@Param("orderNo") String orderNo, @Param("itemNo") int itemNo);
}
