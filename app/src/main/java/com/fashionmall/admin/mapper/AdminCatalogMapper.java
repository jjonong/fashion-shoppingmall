package com.fashionmall.admin.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.fashionmall.admin.dto.AdminCatalogView;

/** 운영자 상품 목록·카테고리·재고 (resources/mapper/admin/AdminCatalogMapper.xml) */
@Mapper
public interface AdminCatalogMapper {

	record StateCount(String state, int count) {
	}

	List<StateCount> countGoods(@Param("q") String q, @Param("brand") String brand, @Param("category") String category);

	List<AdminCatalogView.Goods> findGoods(@Param("q") String q, @Param("brand") String brand, @Param("category") String category,
			@Param("state") String state, @Param("limit") int limit, @Param("offset") int offset);

	/** 옵션 재고: SOLD_OUT(0) / LOW(low 이하) / OK */
	List<StateCount> countStocks(@Param("q") String q, @Param("brand") String brand, @Param("low") int low);

	List<AdminCatalogView.Stock> findStocks(@Param("q") String q, @Param("brand") String brand, @Param("state") String state, @Param("low") int low,
			@Param("limit") int limit, @Param("offset") int offset);

	List<AdminCatalogView.StockHistory> findStockHistories(@Param("productCode") String productCode, @Param("optionNo") int optionNo,
			@Param("limit") int limit);

	/** WAITING(기다리는 회원이 있음) / NOTIFIED(보낸 알림만 있음) */
	List<StateCount> countRestocks(@Param("q") String q);

	List<AdminCatalogView.Restock> findRestocks(@Param("q") String q, @Param("state") String state, @Param("limit") int limit,
			@Param("offset") int offset);

	List<AdminCatalogView.Code> findBrands();

	List<AdminCatalogView.Code> findCodes(String groupCode);

	List<AdminCatalogView.Category> findCategories();

	/** 사용 중인 카테고리. 이름은 1단부터의 경로 ('의류 > 상의 > 니트') */
	List<AdminCatalogView.Code> findCategoryPaths();

	/** 카테고리 고치기를 한 번에 하나씩 (대분류 행들을 잠금) */
	List<String> lockCategories();

	void insertCategory(@Param("c") AdminCatalogView.Category c, @Param("actor") String actor);

	void updateCategory(@Param("c") AdminCatalogView.Category c, @Param("actor") String actor);
}
