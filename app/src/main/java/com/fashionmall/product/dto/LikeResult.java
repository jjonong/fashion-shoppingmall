package com.fashionmall.product.dto;

/**
 * 찜하기·찜 해제 결과.
 *
 * @param liked     지금 찜한 상태
 * @param likeCount 상품의 찜 수
 */
public record LikeResult(boolean liked, int likeCount) {
}
