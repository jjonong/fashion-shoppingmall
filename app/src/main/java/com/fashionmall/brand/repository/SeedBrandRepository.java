package com.fashionmall.brand.repository;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Repository;

import com.fashionmall.brand.domain.Brand;
import com.fashionmall.brand.domain.BrandShippingPolicy;
import com.fashionmall.brand.domain.Seller;
import com.fashionmall.common.seed.SeedStore;

/** 브랜드 조회: 기초 데이터 구현 */
@Repository
public class SeedBrandRepository implements BrandRepository {

	private final SeedStore seed;

	public SeedBrandRepository(SeedStore seed) {
		this.seed = seed;
	}

	@Override
	public Optional<Brand> findById(String brandId) {
		return seed.rows("brand", Brand.class).stream().filter(b -> b.getBrandId().equals(brandId)).findFirst();
	}

	@Override
	public List<Brand> findActiveOrderByLike() {
		return seed.rows("brand", Brand.class).stream().filter(b -> "ACTIVE".equals(b.getStatus()))
				.sorted(Comparator.comparing(Brand::getLikeCount).reversed().thenComparing(Brand::getBrandNameEn)).toList();
	}

	@Override
	public Optional<Seller> findSeller(String sellerId) {
		return seed.rows("seller", Seller.class).stream().filter(s -> s.getSellerId().equals(sellerId)).findFirst();
	}

	@Override
	public Optional<BrandShippingPolicy> findShippingPolicy(String brandId) {
		return seed.rows("brand_shipping_policy", BrandShippingPolicy.class).stream().filter(p -> p.getBrandId().equals(brandId)).findFirst();
	}
}
