package com.fashionmall.member.dto;

/**
 * 자동 로그인으로 로그인을 이어 간 결과.
 *
 * @param type SUCCESS(이어 감) / NOT_FOUND(모르는 토큰: 쿠키는 그대로 둠, 다른 요청이 방금 바꾼 토큰일 수 있음)
 *        / ENDED(만료·폐기·탈퇴·휴면·정지: 쿠키를 지움)
 * @param memberId 회원 아이디 (성공일 때)
 * @param nickname 닉네임 (성공일 때)
 * @param gradeCode 회원 등급 코드 (성공일 때)
 * @param newToken 새 리프레시 토큰 (쿠키를 바꿔 줌, 방금 다른 요청이 바꾼 토큰으로 온 경우는 null)
 */
public record AutoLoginResult(Type type, String memberId, String nickname, String gradeCode, String newToken) {

	public enum Type {
		SUCCESS, NOT_FOUND, ENDED
	}

	public static AutoLoginResult of(Type type) {
		return new AutoLoginResult(type, null, null, null, null);
	}

}
