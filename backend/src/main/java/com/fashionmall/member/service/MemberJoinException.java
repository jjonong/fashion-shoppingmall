package com.fashionmall.member.service;

/** 가입할 수 없음. field는 화면에서 문장을 보여 줄 칸(memberId·email·nickname·password·identity·terms·marketing·style·joinChannel) */
public class MemberJoinException extends RuntimeException {

	private final String field;

	public MemberJoinException(String field, String message) {
		super(message);
		this.field = field;
	}

	public String getField() {
		return field;
	}

}
