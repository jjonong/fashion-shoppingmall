package com.fashionmall.community.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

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
}
