package com.fashionmall.community.repository;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Repository;

import com.fashionmall.common.seed.SeedStore;
import com.fashionmall.community.domain.ProductReview;
import com.fashionmall.community.domain.ProductReviewImage;
import com.fashionmall.community.domain.ProductReviewReply;
import com.fashionmall.order.domain.OrderItem;

/** 리뷰 조회: 기초 데이터 구현 */
@Repository
public class SeedReviewRepository implements ReviewRepository {

	private final SeedStore seed;

	public SeedReviewRepository(SeedStore seed) {
		this.seed = seed;
	}

	private static String key(String orderNo, Integer itemNo) {
		return orderNo + "-" + itemNo;
	}

	/** 그 상품 리뷰의 키(주문 번호-주문 상세 번호) */
	private Set<String> reviewKeys(String productCode) {
		return seed.rows("product_review", ProductReview.class).stream().filter(r -> r.getProductCode().equals(productCode))
				.map(r -> key(r.getOrderNo(), r.getItemNo())).collect(Collectors.toSet());
	}

	@Override
	public List<ProductReview> findActiveByProduct(String productCode) {
		return seed.rows("product_review", ProductReview.class).stream()
				.filter(r -> r.getProductCode().equals(productCode) && "ACTIVE".equals(r.getStatus()))
				.sorted(Comparator.comparing(ProductReview::getCreatedAt).reversed()).toList();
	}

	@Override
	public List<ProductReviewImage> findImagesByProduct(String productCode) {
		Set<String> keys = reviewKeys(productCode);
		return seed.rows("product_review_image", ProductReviewImage.class).stream().filter(i -> keys.contains(key(i.getOrderNo(), i.getItemNo())))
				.sorted(Comparator.comparing(ProductReviewImage::getSortOrder)).toList();
	}

	@Override
	public List<ProductReviewReply> findRepliesByProduct(String productCode) {
		Set<String> keys = reviewKeys(productCode);
		return seed.rows("product_review_reply", ProductReviewReply.class).stream().filter(r -> keys.contains(key(r.getOrderNo(), r.getItemNo()))).toList();
	}

	@Override
	public List<OrderItem> findReviewedItems(String productCode) {
		Set<String> keys = reviewKeys(productCode);
		return seed.rows("order_item", OrderItem.class).stream().filter(i -> keys.contains(key(i.getOrderNo(), i.getItemNo()))).toList();
	}
}
