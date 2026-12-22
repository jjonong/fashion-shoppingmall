package com.fashionmall.benefit.service;

/** 쿠폰 받기·재입고 알림·브랜드 찜을 할 수 없음: 화면에 보일 문장 (트랜잭션은 롤백) */
public class BenefitException extends RuntimeException {

	public BenefitException(String message) {
		super(message);
	}
}
