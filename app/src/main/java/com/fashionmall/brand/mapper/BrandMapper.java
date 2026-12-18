package com.fashionmall.brand.mapper;

import org.apache.ibatis.annotations.Mapper;

import com.fashionmall.brand.domain.Brand;
import com.fashionmall.brand.domain.BrandShippingPolicy;
import com.fashionmall.brand.domain.Seller;

/** 브랜드·입점사·배송 정책 조회 (상품 상세의 판매자 정보·배송) */
@Mapper
public interface BrandMapper {

	Brand findBrand(String brandId);

	Seller findSeller(String sellerId);

	BrandShippingPolicy findShippingPolicy(String brandId);
}
