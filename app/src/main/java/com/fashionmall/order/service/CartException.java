package com.fashionmall.order.service;

/** 장바구니에 담거나 고칠 수 없음: 화면에 보일 문장 (트랜잭션은 롤백) */
public class CartException extends RuntimeException {

	public CartException(String message) {
		super(message);
	}
}
