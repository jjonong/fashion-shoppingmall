package com.fashionmall.brand.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 상품 관리·등록·수정 화면 응답 */
public final class PartnerProductView {

	private PartnerProductView() {
	}

	/** 상품 관리 목록 */
	public record Page(List<Row> products, int total, int page, int pages, String inspect) {
	}

	public record Row(String productCode, String brandNameEn, String productName, String categoryName, String gender, long listPrice,
			long salePrice, String inspectStatus, String inspectText, LocalDateTime inspectApprovedAt, String status, LocalDateTime saleStartedAt,
			boolean visible, int totalStock, int likeCount, int reviewCount, boolean rejectedOnce, String imageUrl,
			List<String> sizes, List<StockColor> stock, List<History> history) {
	}

	/** 옵션 재고 표의 한 줄: 컬러 × 사이즈 칸 (그 사이즈 옵션이 없으면 null) */
	public record StockColor(String colorName, List<StockCell> cells) {
	}

	public record StockCell(int optionNo, int stockQty, boolean active) {
	}

	public record History(LocalDateTime at, String action, String actionText, String actorText, String reason) {
	}

	/** 등록·수정 폼의 기준 데이터 */
	public record FormRefs(List<BrandRef> brands, List<CategoryRef> categories, List<Code> colors, List<Code> materials,
			List<CareGroup> cares, List<Code> parts, List<Code> noticeTypes) {
	}

	/** 브랜드와 상품 정보 고시 기본값 (등록 때 복사) */
	public record BrandRef(String brandId, String brandNameEn, String asManagerName, String asPhone, String qualityWarranty) {
	}

	/** 말단 카테고리 (상위 이름까지) + 실측 항목(가장 가까운 카테고리에 지정된 것) */
	public record CategoryRef(String code, String path, String itemType, String defaultNoticeType, List<Code> measureItems) {
	}

	/**
	 * 새 상품에 제안할 값: 이 브랜드가 전에 올린 비슷한 상품에서. 없는 값은 null이나 빈 목록
	 *
	 * @param listPrice 비슷한 상품들의 가운데 값
	 * @param measures  같은 카테고리 상품의 실측만 (size = sizes의 위치)
	 */
	public record Past(Long listPrice, Long salePrice, List<String> sizes, List<PartnerProductForm.Measure> measures, String manufacturer,
			String importer, String madeIn) {
	}

	public record Code(String code, String name, String extra) {
	}

	public record CareGroup(String group, String name, List<Code> codes) {
	}

	/** 수정 화면: 폼 값 + 상품 상태. 기초 데이터의 가짜 이미지 주소는 미리 보기 주소(예시 사진)를 따로, 상세 본문은 예시 사진 주소로 바꿔 보냄. checks = 규칙으로 찾은 확인할 점 */
	public record Edit(String productCode, PartnerProductForm form, List<String> imagePreviews, String listImagePreview,
			String inspectStatus, String inspectText, LocalDateTime inspectApprovedAt, boolean saleStarted, boolean visible, int likeCount,
			int reviewCount, String updatedBy, LocalDateTime updatedAt, List<History> history, List<InspectCheck> checks) {
	}

	/** 저장 결과 */
	public record Saved(String productCode, String inspectStatus, String message) {
	}
}
