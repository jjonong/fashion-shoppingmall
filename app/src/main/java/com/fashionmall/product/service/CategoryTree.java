package com.fashionmall.product.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.fashionmall.product.domain.ProductCategory;

/** 카테고리 트리(상위 코드 자기 참조): 경로·하위 카테고리 계산 */
public class CategoryTree {

	private final Map<String, ProductCategory> byCode = new LinkedHashMap<>();
	private final Map<String, List<ProductCategory>> children = new LinkedHashMap<>();

	/** @param categories 단계·정렬 순서로 정렬된 카테고리 */
	public CategoryTree(List<ProductCategory> categories) {
		for (ProductCategory c : categories) {
			byCode.put(c.getCategoryCode(), c);
			children.computeIfAbsent(parentKey(c.getParentCode()), k -> new ArrayList<>()).add(c);
		}
	}

	private static String parentKey(String parentCode) {
		return parentCode == null ? "" : parentCode;
	}

	public ProductCategory get(String code) {
		return code == null ? null : byCode.get(code);
	}

	public List<ProductCategory> roots() {
		return children.getOrDefault("", List.of());
	}

	public List<ProductCategory> children(String code) {
		return children.getOrDefault(parentKey(code), List.of());
	}

	/** 최상위 → 그 카테고리까지 경로 */
	public List<ProductCategory> path(String code) {
		List<ProductCategory> path = new ArrayList<>();
		for (ProductCategory c = get(code); c != null; c = get(c.getParentCode())) {
			path.add(c);
		}
		Collections.reverse(path);
		return path;
	}

	/** 그 카테고리 + 모든 하위 카테고리 코드 */
	public List<String> selfAndDescendants(String code) {
		List<String> codes = new ArrayList<>();
		if (get(code) != null) {
			codes.add(code);
			for (ProductCategory c : children(code)) {
				codes.addAll(selfAndDescendants(c.getCategoryCode()));
			}
		}
		return codes;
	}

	/** 최상위 카테고리 코드(품목: 의류·신발·가방·액세서리) */
	public String rootCode(String code) {
		List<ProductCategory> path = path(code);
		return path.isEmpty() ? null : path.get(0).getCategoryCode();
	}
}
