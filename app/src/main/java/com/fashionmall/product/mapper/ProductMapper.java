package com.fashionmall.product.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.fashionmall.product.domain.Product;
import com.fashionmall.product.domain.ProductCategory;
import com.fashionmall.product.domain.ProductColor;
import com.fashionmall.product.domain.ProductDetail;
import com.fashionmall.product.domain.ProductImage;
import com.fashionmall.product.domain.ProductMaterial;
import com.fashionmall.product.domain.ProductCare;
import com.fashionmall.product.domain.ProductMeasureItem;
import com.fashionmall.product.domain.ProductNotice;
import com.fashionmall.product.domain.ProductSize;
import com.fashionmall.product.domain.ProductSizeMeasure;
import com.fashionmall.product.domain.ProductStat;
import com.fashionmall.product.domain.ProductStdCare;
import com.fashionmall.product.domain.ProductStdColor;
import com.fashionmall.product.domain.ProductStdMaterial;
import com.fashionmall.product.dto.OptionCell;
import com.fashionmall.product.dto.PriceBounds;
import com.fashionmall.product.dto.ProductCard;
import com.fashionmall.product.dto.ProductSearch;

/**
 * 상품 조회 (SQL은 resources/mapper/product/ProductMapper.xml).
 * 고객에게 보이는 상품 = 검수 승인 + 판매 시작일시가 지남 + 목록은 판매 중·브랜드 운영 중 (조건은 SQL에 둠).
 */
@Mapper
public interface ProductMapper {

	// ---- 기준 데이터

	/** 사용 중인 카테고리 (단계·정렬 순서) */
	List<ProductCategory> findCategories();

	List<ProductStdColor> findStdColors();

	List<ProductStdMaterial> findStdMaterials();

	List<ProductStdCare> findStdCares();

	// ---- 상품 목록

	int countProducts(@Param("c") ProductSearch cond, @Param("now") LocalDateTime now);

	/** 조건에 맞는 상품의 최저·최고 판매가 (가격 슬라이더 양 끝) */
	PriceBounds priceBounds(@Param("c") ProductSearch cond, @Param("now") LocalDateTime now);

	List<com.fashionmall.product.dto.CategoryCount> categoryCounts(@Param("c") ProductSearch cond, @Param("now") LocalDateTime now);

	List<ProductCard> searchProducts(@Param("c") ProductSearch cond, @Param("now") LocalDateTime now);

	// ---- 상품 상세

	/** 고객이 볼 수 있는 상품 (검수 승인·판매 중지 아님·판매 시작일시 지남, 판매 종료는 보여 주고 구매만 막음) */
	Product findVisibleProduct(@Param("productCode") String productCode, @Param("now") LocalDateTime now);

	ProductStat findStat(String productCode);

	List<ProductImage> findImages(String productCode);

	List<ProductColor> findColors(String productCode);

	List<ProductSize> findSizes(String productCode);

	/** 옵션(컬러 × 사이즈)과 판매 가능 재고 */
	List<OptionCell> findOptionCells(String productCode);

	ProductDetail findDetail(String productCode);

	/** 이 상품 실측값이 있는 실측 항목 (정렬 순서) */
	List<ProductMeasureItem> findMeasureItems(String productCode);

	List<ProductSizeMeasure> findSizeMeasures(String productCode);

	List<ProductMaterial> findMaterials(String productCode);

	List<ProductCare> findCares(String productCode);

	ProductNotice findNotice(String productCode);
}
