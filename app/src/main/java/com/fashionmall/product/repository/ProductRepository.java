package com.fashionmall.product.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import com.fashionmall.product.domain.Product;
import com.fashionmall.product.domain.ProductCare;
import com.fashionmall.product.domain.ProductColor;
import com.fashionmall.product.domain.ProductDetail;
import com.fashionmall.product.domain.ProductImage;
import com.fashionmall.product.domain.ProductMaterial;
import com.fashionmall.product.domain.ProductNotice;
import com.fashionmall.product.domain.ProductOption;
import com.fashionmall.product.domain.ProductOptionStock;
import com.fashionmall.product.domain.ProductSize;
import com.fashionmall.product.domain.ProductSizeMeasure;
import com.fashionmall.product.domain.ProductStat;
import com.fashionmall.product.dto.ProductSearch;

/**
 * 상품 기본·실측·정보 고시·재고 조회.
 * 노출 조건(고객 화면): 검수 승인 + 판매중 + 판매 시작일시가 지남.
 */
public interface ProductRepository {

	/** 고객에게 보이는 상품 전체 */
	List<Product> findVisible(LocalDateTime now);

	/** 상품 목록 검색 (정렬·쪽 나눔 적용) */
	List<Product> search(ProductSearch cond, LocalDateTime now);

	int count(ProductSearch cond, LocalDateTime now);

	Optional<Product> findByCode(String productCode);

	/** 상품 집계(찜 수·리뷰 수·별점·사이즈 평가), 없으면 빈 집계 */
	ProductStat findStat(String productCode);

	List<ProductColor> findColors(String productCode);

	List<ProductSize> findSizes(String productCode);

	List<ProductOption> findOptions(String productCode);

	List<ProductOptionStock> findStocks(String productCode);

	List<ProductImage> findImages(String productCode);

	Optional<ProductDetail> findDetail(String productCode);

	List<ProductSizeMeasure> findSizeMeasures(String productCode);

	List<ProductMaterial> findMaterials(String productCode);

	List<ProductCare> findCares(String productCode);

	Optional<ProductNotice> findNotice(String productCode);
}
