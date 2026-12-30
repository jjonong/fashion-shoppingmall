package com.fashionmall.brand.mapper;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.fashionmall.brand.domain.Brand;
import com.fashionmall.brand.dto.PartnerProductRows.MeasureRef;
import com.fashionmall.brand.dto.PartnerProductRows.OptionRow;
import com.fashionmall.brand.dto.PartnerProductRows.PastRow;
import com.fashionmall.brand.dto.PartnerProductRows.ProductRow;
import com.fashionmall.product.domain.Product;
import com.fashionmall.product.domain.ProductCare;
import com.fashionmall.product.domain.ProductCategory;
import com.fashionmall.product.domain.ProductColor;
import com.fashionmall.product.domain.ProductImage;
import com.fashionmall.product.domain.ProductLabelImage;
import com.fashionmall.product.domain.ProductInspectHistory;
import com.fashionmall.product.domain.ProductMaterial;
import com.fashionmall.product.domain.ProductNotice;
import com.fashionmall.product.domain.ProductOption;
import com.fashionmall.product.domain.ProductSize;
import com.fashionmall.product.domain.ProductSizeMeasure;
import com.fashionmall.product.domain.ProductStat;
import com.fashionmall.product.domain.ProductStdCare;
import com.fashionmall.product.domain.ProductStdColor;
import com.fashionmall.product.domain.ProductStdMaterial;

/** 브랜드 관리자 센터 상품 관리·등록·수정 (resources/mapper/brand/PartnerProductMapper.xml). 조회는 맡은 브랜드 안에서만 */
@Mapper
public interface PartnerProductMapper {

	// 목록
	int countProducts(@Param("brandIds") Collection<String> brandIds, @Param("inspect") String inspect, @Param("q") String q);

	List<ProductRow> findProducts(@Param("brandIds") Collection<String> brandIds, @Param("inspect") String inspect, @Param("q") String q,
			@Param("limit") int limit, @Param("offset") int offset);

	/** 검수 승인된 이 브랜드 상품, 최근 것부터 100개 */
	List<PastRow> findPast(String brandId);

	List<OptionRow> findOptions(@Param("codes") Collection<String> codes);

	List<ProductInspectHistory> findHistories(@Param("codes") Collection<String> codes);

	// 기준 데이터
	List<ProductCategory> findCategories();

	List<MeasureRef> findCategoryMeasures();

	List<ProductStdColor> findStdColors();

	List<ProductStdMaterial> findStdMaterials();

	List<ProductStdCare> findStdCares();

	List<Brand> findBrands(@Param("brandIds") Collection<String> brandIds);

	// 상품 한 개
	Product findProduct(String productCode);

	Product lockProduct(String productCode);

	ProductStat findStat(String productCode);

	String findDetailHtml(String productCode);

	List<ProductColor> findColors(String productCode);

	List<ProductSize> findSizes(String productCode);

	List<ProductImage> findImages(String productCode);

	List<ProductMaterial> findMaterials(String productCode);

	List<ProductCare> findCares(String productCode);

	List<ProductSizeMeasure> findMeasures(String productCode);

	ProductNotice findNotice(String productCode);

	// 저장
	String nextProductCode();

	void insertProduct(Product product);

	void updateProduct(Product product);

	int updateStatus(@Param("productCode") String productCode, @Param("status") String status, @Param("actor") String actor);

	void updateInspect(@Param("productCode") String productCode, @Param("inspectStatus") String inspectStatus, @Param("actor") String actor);

	void upsertDetail(@Param("productCode") String productCode, @Param("html") String html, @Param("actor") String actor);

	void insertStat(@Param("productCode") String productCode, @Param("actor") String actor);

	void insertColor(ProductColor color);

	void updateColor(ProductColor color);

	void insertSize(ProductSize size);

	void updateSize(ProductSize size);

	/** 사이즈 이름을 서로 바꿀 때 UNIQUE에 걸리지 않게 잠시 임시 이름으로 */
	void tempSizeLabels(@Param("productCode") String productCode);

	void insertOption(ProductOption option);

	void updateOption(@Param("productCode") String productCode, @Param("optionNo") int optionNo, @Param("extraPrice") long extraPrice,
			@Param("status") String status, @Param("actor") String actor);

	void insertStock(@Param("productCode") String productCode, @Param("optionNo") int optionNo, @Param("qty") int qty,
			@Param("actor") String actor);

	/** 재고 더하고 빼기: 결과가 0 이상일 때만 (바뀐 행 0이면 그 사이 주문으로 모자람) */
	int adjustStock(@Param("productCode") String productCode, @Param("optionNo") int optionNo, @Param("delta") int delta,
			@Param("actor") String actor);

	void deleteImages(String productCode);

	void insertImage(ProductImage image);

	List<String> findLabels(String productCode);

	void deleteLabels(String productCode);

	void insertLabel(ProductLabelImage image);

	void deleteMaterials(String productCode);

	void insertMaterial(ProductMaterial material);

	void deleteCares(String productCode);

	void insertCare(ProductCare care);

	void deleteMeasures(String productCode);

	void insertMeasure(@Param("productCode") String productCode, @Param("sizeNo") int sizeNo, @Param("item") String item,
			@Param("value") BigDecimal value, @Param("actor") String actor);

	void deleteNotice(String productCode);

	void insertNotice(ProductNotice notice);

	int nextInspectNo(String productCode);

	void insertInspect(ProductInspectHistory history);

	/** 올린 사진: 갤러리 주소(순서대로)와 목록 이미지 */
	List<String> findImageUrls(String productCode);

	String findListImageUrl(String productCode);
}
