package com.fashionmall.member.service;

/** 회원 정보를 고칠 수 없음 (화면에 보일 문장, 400) */
public class MemberInfoException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public MemberInfoException(String message) {
		super(message);
	}
}
