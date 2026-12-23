package com.fashionmall.member.web;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 연습용 휴대폰 인증번호 (세션 {@code joinSms}). 인증번호를 받은 사람 정보(이름·생년월일·성별·통신사·번호)가 그대로일 때만 쓸 수 있고, 3분이 지나거나 5번 틀리면 다시 받아야 한다.
 *
 * @param target    인증번호를 받은 사람 정보 (통신사|이름|생년월일|성별|휴대폰 숫자)
 * @param code      인증번호 6자리
 * @param expiresAt 만료일시
 * @param failCount 틀린 횟수
 */
public record JoinSmsCode(String target, String code, LocalDateTime expiresAt, int failCount) implements Serializable {

	static final String SESSION_KEY = "joinSms";
	public static final int VALID_MINUTES = 3;
	public static final int MAX_FAIL = 5;

	JoinSmsCode failed() {
		return new JoinSmsCode(target, code, expiresAt, failCount + 1);
	}
}
