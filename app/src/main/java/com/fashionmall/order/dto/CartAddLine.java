package com.fashionmall.order.dto;

/** 담을 옵션 한 줄 (상품 상세에서 고른 옵션마다) */
public record CartAddLine(String productCode, int optionNo, int quantity) {
}
