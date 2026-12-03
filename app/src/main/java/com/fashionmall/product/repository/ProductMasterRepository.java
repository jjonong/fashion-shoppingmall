package com.fashionmall.product.repository;

import java.util.List;

import com.fashionmall.product.domain.ProductCategory;
import com.fashionmall.product.domain.ProductMeasureItem;
import com.fashionmall.product.domain.ProductStdCare;
import com.fashionmall.product.domain.ProductStdColor;
import com.fashionmall.product.domain.ProductStdMaterial;

/** 상품 기준 데이터(카테고리·표준 색상·표준 소재·표준 세탁 기호·실측 항목), 사용 중인 것만 정렬 순서로 */
public interface ProductMasterRepository {

	List<ProductCategory> findCategories();

	List<ProductStdColor> findStdColors();

	List<ProductStdMaterial> findStdMaterials();

	List<ProductStdCare> findStdCares();

	List<ProductMeasureItem> findMeasureItems();
}
