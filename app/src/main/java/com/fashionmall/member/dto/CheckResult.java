package com.fashionmall.member.dto;

/**
 * 아이디·이메일·닉네임 중복 확인 결과.
 *
 * @param available 쓸 수 있으면 true
 * @param message 화면에 보여 줄 문장
 */
public record CheckResult(boolean available, String message) {

	public static CheckResult ok(String message) {
		return new CheckResult(true, message);
	}

	public static CheckResult no(String message) {
		return new CheckResult(false, message);
	}

}
