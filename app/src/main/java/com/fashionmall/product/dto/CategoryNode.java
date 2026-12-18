package com.fashionmall.product.dto;

import java.util.List;

/**
 * 상품 목록 왼쪽 카테고리 메뉴의 한 칸 (하위 카테고리를 children에 담은 트리).
 *
 * @param code     카테고리 코드 ("전체"는 null)
 * @param label    카테고리 이름
 * @param url      누르면 갈 목록 주소 (다른 거르기 조건은 그대로)
 * @param on       지금 보고 있는 카테고리
 * @param open     처음부터 펼쳐 둘지 (지금 카테고리의 상위 경로)
 * @param children 하위 카테고리
 */
public record CategoryNode(String code, String label, String url, boolean on, boolean open,
		List<CategoryNode> children) {
}
