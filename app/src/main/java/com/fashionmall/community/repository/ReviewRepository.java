package com.fashionmall.community.repository;

import java.util.List;

import com.fashionmall.community.domain.ProductReview;
import com.fashionmall.community.domain.ProductReviewImage;
import com.fashionmall.community.domain.ProductReviewReply;
import com.fashionmall.order.domain.OrderItem;

/** 상품 리뷰 조회 (상품 상세의 리뷰 영역) */
public interface ReviewRepository {

	/** 게시 상태(ACTIVE) 리뷰, 최신순 */
	List<ProductReview> findActiveByProduct(String productCode);

	/** 그 상품 리뷰들의 사진 */
	List<ProductReviewImage> findImagesByProduct(String productCode);

	/** 그 상품 리뷰들의 브랜드 답글 */
	List<ProductReviewReply> findRepliesByProduct(String productCode);

	/** 리뷰를 쓴 주문 상세(구매 옵션 이름 스냅샷: 브랜드 색상 이름·사이즈) */
	List<OrderItem> findReviewedItems(String productCode);
}
