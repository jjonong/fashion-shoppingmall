package com.fashionmall.brand.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.fashionmall.brand.domain.Brand;
import com.fashionmall.brand.domain.BrandShippingPolicy;
import com.fashionmall.brand.domain.Seller;

/** 브랜드·입점사·배송 정책 조회 (상품 상세의 판매자 정보·배송) */
@Mapper
public interface BrandMapper {

	Brand findBrand(String brandId);

	Seller findSeller(String sellerId);

	BrandShippingPolicy findShippingPolicy(String brandId);

	void insertLike(@Param("memberId") String memberId, @Param("brandId") String brandId);

	int deleteLike(@Param("memberId") String memberId, @Param("brandId") String brandId);

	void addLikeCount(@Param("brandId") String brandId, @Param("delta") int delta);

	boolean existsLike(@Param("memberId") String memberId, @Param("brandId") String brandId);

	java.util.List<Brand> findActiveBrands(@Param("type") String type);

	java.util.List<String> findLikedBrandIds(@Param("memberId") String memberId);

}
