package com.fashionmall.community.service;

/** 도움돼요를 누를 수 없을 때 (내가 쓴 리뷰 등). 문장은 화면에 그대로 보임 */
public class ReviewHelpfulException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public ReviewHelpfulException(String message) {
		super(message);
	}
}
