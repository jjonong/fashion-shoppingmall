package com.fashionmall.community.service;

/** 리뷰를 쓰거나 고칠 수 없을 때 (문장은 화면에 그대로) */
public class ReviewWriteException extends RuntimeException {
	private static final long serialVersionUID = 1L;

	public ReviewWriteException(String message) {
		super(message);
	}
}
