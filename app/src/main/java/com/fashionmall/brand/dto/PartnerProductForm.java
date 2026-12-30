package com.fashionmall.brand.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 상품 등록·수정 요청 (브랜드 관리자 센터). 등록과 수정이 같은 모양이고 수정에서는 브랜드를 바꾸지 않는다.
 * 컬러·사이즈는 배열 순서가 표시 순서, 옵션·이미지·실측은 컬러·사이즈를 배열 위치(0부터)로 가리킨다.
 *
 * @param saleStartedAt 판매 시작일시 "yyyy-MM-ddTHH:mm" (비우면 지금)
 * @param status 판매 상태 (수정에서만, 등록은 판매중)
 * @param cares 세탁 분류 → 표준 세탁 기호 코드
 * @param stockReason 수정에서 기존 옵션 재고를 바꾸면 필수 (재고 조정 사유)
 * @param labels 라벨 사진 주소 (소재·제조국의 근거. 검수에만 쓰고 고객에게는 보이지 않음)
 */
public record PartnerProductForm(String brandId, String categoryCode, String productName, String styleNo, String gender,
		Long listPrice, Long salePrice, String saleStartedAt, Boolean exclusive, String status,
		List<Image> images, String listImageUrl, String detailHtml,
		List<Color> colors, List<Size> sizes, List<Option> options,
		List<Material> materials, Map<String, String> cares, List<Measure> measures, Notice notice, String stockReason,
		List<String> labels) {

	/** @param color 이 컬러를 고르면 보이는 이미지 (컬러 배열 위치, null이면 공통) */
	public record Image(String url, Integer color) {
	}

	/** @param colorNo 이미 있는 컬러면 번호, 새 컬러면 null */
	public record Color(Integer colorNo, String name, String colorCode) {
	}

	public record Size(Integer sizeNo, String label) {
	}

	/**
	 * @param optionNo 이미 있는 옵션이면 번호
	 * @param stock 저장할 재고 수량
	 * @param baseStock 수정 화면을 열 때의 재고 수량 (그 사이 주문으로 줄어든 만큼은 그대로 두고 바꾼 만큼만 더하고 뺌)
	 */
	public record Option(Integer optionNo, Integer color, Integer size, Long extraPrice, Integer stock, Integer baseStock, Boolean active) {
	}

	public record Material(String part, String materialCode, BigDecimal ratio) {
	}

	public record Measure(Integer size, String item, BigDecimal value) {
	}

	public record Notice(String noticeType, String itemKind, String materialText, String colorText, String sizeText, String weightText,
			String manufacturerName, String importerName, String madeIn, String careText, String manufacturedYm, String specText,
			Boolean warrantyCard, String qualityWarranty, String asManagerName, String asPhone) {
	}
}
