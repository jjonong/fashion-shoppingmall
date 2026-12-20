package com.fashionmall.community.dto;

/**
 * 도움돼요 누름·취소 결과.
 *
 * @param helpful      지금 누른 상태
 * @param helpfulCount 리뷰의 도움돼요 수
 */
public record HelpfulResult(boolean helpful, int helpfulCount) {
}
