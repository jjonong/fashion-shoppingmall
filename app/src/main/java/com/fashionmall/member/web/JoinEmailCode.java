package com.fashionmall.member.web;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 연습용 이메일 인증번호 (세션 {@code joinEmailCode}). 인증번호를 받은 주소가 그대로일 때만 쓸 수 있고, 10분이 지나거나 5번 틀리면 다시 받아야 한다.
 * (메일 발송 서버가 없어 인증번호를 화면에 보여 준다: 휴대폰 인증번호와 같은 방식)
 *
 * @param email     인증번호를 받은 이메일
 * @param code      인증번호 6자리
 * @param expiresAt 만료일시
 * @param failCount 틀린 횟수
 */
public record JoinEmailCode(String email, String code, LocalDateTime expiresAt, int failCount) implements Serializable {

	static final String SESSION_KEY = "joinEmailCode";
	static final int VALID_MINUTES = 10;
	static final int MAX_FAIL = 5;

	JoinEmailCode failed() {
		return new JoinEmailCode(email, code, expiresAt, failCount + 1);
	}
}
