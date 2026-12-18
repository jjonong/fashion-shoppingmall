package com.fashionmall.member.web;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 연습용 휴대폰 인증번호 (세션 {@code joinSms}). 보낸 번호에만 쓸 수 있고, 3분이 지나거나 5번 틀리면 다시 받아야 한다.
 *
 * @param phone     인증번호를 보낸 휴대폰 번호 (숫자만)
 * @param code      인증번호 6자리
 * @param expiresAt 만료일시
 * @param failCount 틀린 횟수
 */
public record JoinSmsCode(String phone, String code, LocalDateTime expiresAt, int failCount) implements Serializable {

	static final String SESSION_KEY = "joinSms";
	static final int VALID_MINUTES = 3;
	static final int MAX_FAIL = 5;

	JoinSmsCode failed() {
		return new JoinSmsCode(phone, code, expiresAt, failCount + 1);
	}
}
