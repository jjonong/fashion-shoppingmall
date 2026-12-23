package com.fashionmall.chat.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import com.fashionmall.product.domain.ProductCategory;
import com.fashionmall.product.domain.ProductStdColor;
import com.fashionmall.product.domain.ProductStdMaterial;

/**
 * 상품을 찾을 때 쓸 수 있는 값: 카테고리(코드 → 경로 이름)·표준 색상·표준 소재(코드 → 이름), 정렬 순서대로
 */
public record ChatCatalog(Map<String, String> categories, Map<String, String> colors, Map<String, String> materials) {

	static ChatCatalog of(List<ProductCategory> categories, List<ProductStdColor> colors, List<ProductStdMaterial> materials) {
		Map<String, String> paths = new LinkedHashMap<>();
		for (ProductCategory c : categories) { // 상위 단계가 먼저 오도록 정렬되어 있음
			String parent = c.getParentCode() == null ? null : paths.get(c.getParentCode());
			paths.put(c.getCategoryCode(), (parent == null ? "" : parent + " > ") + c.getCategoryName());
		}
		return new ChatCatalog(paths,
				colors.stream().collect(Collectors.toMap(ProductStdColor::getColorCode, ProductStdColor::getColorName, (a, b) -> a, LinkedHashMap::new)),
				materials.stream().collect(Collectors.toMap(ProductStdMaterial::getMaterialCode, ProductStdMaterial::getMaterialName, (a, b) -> a, LinkedHashMap::new)));
	}

	Set<String> categoryCodes() {
		return categories.keySet();
	}

	/** 안내문에 넣을 목록: 이름=코드 */
	static String lines(Map<String, String> m, String separator) {
		return m.entrySet().stream().map(e -> e.getValue() + "=" + e.getKey()).collect(Collectors.joining(separator));
	}
}
