package com.fashionmall.product.dto;

/** 카테고리별 상품 수 (브랜드관 카테고리 칩) */
public record CategoryCount(String categoryCode, String categoryName, int productCount) {
}
