package com.fashionmall.member.dto;

import java.time.LocalDateTime;

/**
 * 로그인 결과.
 *
 * @param type 결과
 * @param memberId 회원 아이디 (성공·휴면·정지일 때)
 * @param nickname 닉네임 (성공일 때)
 * @param gradeCode 회원 등급 코드 (성공일 때)
 * @param lockedUntil 잠금 해제일시 (잠겼을 때)
 * @param suspendedUntil 정지 종료일시 (정지일 때)
 * @param remainingAttempts 잠기기 전까지 남은 시도 횟수 (비밀번호 틀림일 때)
 */
public record LoginResult(LoginResultType type, String memberId, String nickname, String gradeCode,
		LocalDateTime lockedUntil, LocalDateTime suspendedUntil, int remainingAttempts) {

	public boolean success() {
		return type == LoginResultType.SUCCESS;
	}

}
