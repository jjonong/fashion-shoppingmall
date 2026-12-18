package com.fashionmall.member.web;

import java.io.Serializable;

/**
 * 로그인한 회원 (세션 속성 {@value #SESSION_KEY}). JSP가 ${sessionScope.loginMember.nickname}처럼 읽어서 getter를 둔다.
 * 닉네임·등급은 로그인할 때 값이라 회원 정보를 고치면 세션 값도 함께 바꾼다(회원 정보 화면 단계).
 */
public class LoginMember implements Serializable {

	public static final String SESSION_KEY = "loginMember";

	private static final long serialVersionUID = 1L;

	private final String memberId;
	private final String nickname;
	private final String gradeCode;

	public LoginMember(String memberId, String nickname, String gradeCode) {
		this.memberId = memberId;
		this.nickname = nickname;
		this.gradeCode = gradeCode;
	}

	public String getMemberId() {
		return memberId;
	}

	public String getNickname() {
		return nickname;
	}

	public String getGradeCode() {
		return gradeCode;
	}

}
