package com.fashionmall.product.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 상품 찜과 상품 집계의 찜 수 (SQL은 resources/mapper/product/ProductLikeMapper.xml) */
@Mapper
public interface ProductLikeMapper {

	boolean existsLike(@Param("memberId") String memberId, @Param("productCode") String productCode);

	/** 이미 찜했으면 PK 충돌(DuplicateKeyException) */
	void insertLike(@Param("memberId") String memberId, @Param("productCode") String productCode,
			@Param("likedPrice") long likedPrice);

	/** 지운 행 수 (0이면 찜하지 않았던 것) */
	int deleteLike(@Param("memberId") String memberId, @Param("productCode") String productCode);

	/** 찜 수 ±1 (원본인 찜 행과 같은 트랜잭션) */
	void addLikeCount(@Param("productCode") String productCode, @Param("delta") int delta,
			@Param("memberId") String memberId);

	int findLikeCount(String productCode);
}
