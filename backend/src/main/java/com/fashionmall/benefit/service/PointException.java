package com.fashionmall.benefit.service;

/** 포인트를 쓸 수 없음: 화면에 보일 문장 (트랜잭션은 롤백) */
public class PointException extends RuntimeException {

	public PointException(String message) {
		super(message);
	}
}
