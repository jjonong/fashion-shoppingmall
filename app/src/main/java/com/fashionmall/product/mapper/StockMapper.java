package com.fashionmall.product.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.fashionmall.product.domain.ProductStockHistory;

/** 옵션 재고 차감·복원 + 상품 재고 이력 (resources/mapper/product/StockMapper.xml) */
@Mapper
public interface StockMapper {

	/** 차감: 재고가 수량 이상일 때만 (바뀐 행 0이면 품절). 이 문장이 옵션 재고 행을 잠가서 이력 번호가 겹치지 않음 */
	int deduct(@Param("productCode") String productCode, @Param("optionNo") int optionNo, @Param("qty") int qty,
			@Param("actor") String actor);

	int restore(@Param("productCode") String productCode, @Param("optionNo") int optionNo, @Param("qty") int qty,
			@Param("actor") String actor);

	int findStock(@Param("productCode") String productCode, @Param("optionNo") int optionNo);

	int nextHistoryNo(@Param("productCode") String productCode, @Param("optionNo") int optionNo);

	void insertHistory(ProductStockHistory history);
}
