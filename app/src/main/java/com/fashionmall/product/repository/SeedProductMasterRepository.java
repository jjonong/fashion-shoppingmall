package com.fashionmall.product.repository;

import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Repository;

import com.fashionmall.common.seed.SeedStore;
import com.fashionmall.product.domain.ProductCategory;
import com.fashionmall.product.domain.ProductMeasureItem;
import com.fashionmall.product.domain.ProductStdCare;
import com.fashionmall.product.domain.ProductStdColor;
import com.fashionmall.product.domain.ProductStdMaterial;

/** 상품 기준 데이터: 기초 데이터 구현 */
@Repository
public class SeedProductMasterRepository implements ProductMasterRepository {

	private final SeedStore seed;

	public SeedProductMasterRepository(SeedStore seed) {
		this.seed = seed;
	}

	@Override
	public List<ProductCategory> findCategories() {
		return seed.rows("product_category", ProductCategory.class).stream().filter(c -> "Y".equals(c.getIsActive()))
				.sorted(Comparator.comparing(ProductCategory::getDepth).thenComparing(ProductCategory::getSortOrder)).toList();
	}

	@Override
	public List<ProductStdColor> findStdColors() {
		return seed.rows("product_std_color", ProductStdColor.class).stream().filter(c -> "Y".equals(c.getIsActive()))
				.sorted(Comparator.comparing(ProductStdColor::getSortOrder)).toList();
	}

	@Override
	public List<ProductStdMaterial> findStdMaterials() {
		return seed.rows("product_std_material", ProductStdMaterial.class).stream().filter(c -> "Y".equals(c.getIsActive()))
				.sorted(Comparator.comparing(ProductStdMaterial::getSortOrder)).toList();
	}

	@Override
	public List<ProductStdCare> findStdCares() {
		return seed.rows("product_std_care", ProductStdCare.class).stream().filter(c -> "Y".equals(c.getIsActive()))
				.sorted(Comparator.comparing(ProductStdCare::getSortOrder)).toList();
	}

	@Override
	public List<ProductMeasureItem> findMeasureItems() {
		return seed.rows("product_measure_item", ProductMeasureItem.class).stream().filter(c -> "Y".equals(c.getIsActive()))
				.sorted(Comparator.comparing(ProductMeasureItem::getSortOrder)).toList();
	}
}
