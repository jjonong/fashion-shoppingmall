package com.fashionmall.brand.repository;

import java.util.List;
import java.util.Optional;

import com.fashionmall.brand.domain.Brand;
import com.fashionmall.brand.domain.BrandShippingPolicy;
import com.fashionmall.brand.domain.Seller;

/** 입점사·브랜드·배송 정책 조회 */
public interface BrandRepository {

	Optional<Brand> findById(String brandId);

	/** 운영 중(ACTIVE) 브랜드, 찜 수 많은 순 */
	List<Brand> findActiveOrderByLike();

	Optional<Seller> findSeller(String sellerId);

	Optional<BrandShippingPolicy> findShippingPolicy(String brandId);
}
