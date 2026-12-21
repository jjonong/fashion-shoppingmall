package com.fashionmall.order.service;

/** 주문서·주문·결제를 진행할 수 없음: 화면에 보일 문장 (트랜잭션은 롤백) */
public class OrderException extends RuntimeException {

	public OrderException(String message) {
		super(message);
	}
}
