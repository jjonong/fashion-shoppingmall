package com.fashionmall.member.dto;

/** 로그인 결과. NOT_FOUND 말고는 로그인 기록의 로그인 결과 유형(공통 코드 LOGIN_RESULT_TYPE)과 같은 값 */
public enum LoginResultType {
	/** 성공 */
	SUCCESS,
	/** 비밀번호 틀림 (5번째면 잠김) */
	WRONG_PASSWORD,
	/** 잠김: 5회 연속 실패, 잠금 해제일시까지 */
	LOCKED,
	/** 휴면: 1년 미접속, 휴면 해제 절차로 안내 */
	DORMANT,
	/** 이용 정지: 정지 종료일시까지 */
	SUSPENDED,
	/** 없는 아이디·탈퇴 회원: 회원이 없어 로그인 기록을 남기지 않음. 화면은 비밀번호 틀림과 같은 문장(아이디가 있는지 알려 주지 않게) */
	NOT_FOUND;

	/** 로그인 기록에 남기는 결과인지 */
	public boolean recorded() {
		return this != NOT_FOUND;
	}
}
