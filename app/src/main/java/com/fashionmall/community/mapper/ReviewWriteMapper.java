package com.fashionmall.community.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.fashionmall.community.domain.ProductReview;
import com.fashionmall.community.domain.ProductReviewImage;
import com.fashionmall.community.dto.ReviewRows;

/** 리뷰 쓰기·고치기·지우기 + 내 리뷰 (게시 상태와 상관없이 본인 것) */
@Mapper
public interface ReviewWriteMapper {

	ReviewRows.Target findTarget(@Param("orderNo") String orderNo, @Param("itemNo") int itemNo);

	/** 회원의 구매 확정 상품 중 리뷰를 아직 안 쓴 줄 (기한은 서비스가 거름) */
	List<ReviewRows.Target> findUnreviewed(String memberId);

	/** 회원이 쓴 리뷰 (삭제 제외, 최근 순) */
	List<ProductReview> findMine(String memberId);

	List<ReviewRows.Target> findTargetsOfMine(String memberId);

	List<ProductReviewImage> findImagesOfMine(String memberId);

	List<ProductReviewImage> findImages(@Param("orderNo") String orderNo, @Param("itemNo") int itemNo);

	ProductReview findReview(@Param("orderNo") String orderNo, @Param("itemNo") int itemNo);

	ProductReview lockReview(@Param("orderNo") String orderNo, @Param("itemNo") int itemNo);

	/** 리뷰가 이미 있으면 PK 충돌(DuplicateKeyException) */
	void insertReview(ProductReview r);

	void updateReview(ProductReview r);

	void markDeleted(@Param("orderNo") String orderNo, @Param("itemNo") int itemNo, @Param("now") java.time.LocalDateTime now,
			@Param("actor") String actor);

	void insertImage(ProductReviewImage i);

	void deleteImage(@Param("orderNo") String orderNo, @Param("itemNo") int itemNo, @Param("imageNo") int imageNo);

	void updateImageOrder(@Param("orderNo") String orderNo, @Param("itemNo") int itemNo, @Param("imageNo") int imageNo,
			@Param("sortOrder") int sortOrder, @Param("actor") String actor);

	/** 상품 집계 리뷰 수·별점 합계·평균·사이즈 평가 수 ± (원본인 리뷰와 같은 트랜잭션) */
	void addStat(@Param("productCode") String productCode, @Param("count") int count, @Param("rating") int rating,
			@Param("small") int small, @Param("trueSize") int trueSize, @Param("large") int large, @Param("actor") String actor);

	ReviewRows.ImageOwner findImageOwner(String imageUrl);
}
