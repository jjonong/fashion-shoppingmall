package com.fashionmall.community.service;

/** 본인 주문의 상품·리뷰가 아님 (없는 것처럼 404) */
public class ReviewNotFoundException extends RuntimeException {
	private static final long serialVersionUID = 1L;

	public ReviewNotFoundException() {
		super("리뷰를 찾을 수 없습니다.");
	}
}
