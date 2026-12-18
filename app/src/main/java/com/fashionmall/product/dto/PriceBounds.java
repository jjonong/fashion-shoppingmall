package com.fashionmall.product.dto;

/**
 * 상품 목록 가격 슬라이더의 양 끝: 가격을 뺀 지금 조건에 맞는 상품의 최저·최고 판매가 (1만 원 단위로 내림·올림).
 * 맞는 상품이 없으면 둘 다 null.
 */
public record PriceBounds(Long min, Long max) {
}
