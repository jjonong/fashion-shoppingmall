package com.fashionmall.brand.dto;

import java.time.LocalDateTime;

/** 상품 관리 화면 조회 행 (PartnerProductMapper resultType: 열 순서 = 필드 순서) */
public final class PartnerProductRows {

	private PartnerProductRows() {
	}

	public record ProductRow(String productCode, String brandId, String brandNameEn, String productName, String categoryName, String gender,
			Long listPrice, Long salePrice, String inspectStatus, LocalDateTime inspectApprovedAt, String status, LocalDateTime saleStartedAt,
			Integer totalStock, Integer likeCount, Integer reviewCount, Integer rejectCount) {
	}

	public record OptionRow(String productCode, Integer optionNo, Integer colorNo, String brandColorName, Integer sizeNo, String sizeLabel,
			Long extraPrice, String status, Integer stockQty) {
	}

	/** 브랜드가 전에 올린 상품 (새 상품의 값을 제안할 때) */
	public record PastRow(String productCode, String categoryCode, Long listPrice, Long salePrice) {
	}

	public record MeasureRef(String categoryCode, String measureItemCode, String measureItemName, Integer sortOrder) {
	}
}
