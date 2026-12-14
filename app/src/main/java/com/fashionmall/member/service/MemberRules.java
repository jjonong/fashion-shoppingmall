package com.fashionmall.member.service;

import java.util.Set;
import java.util.regex.Pattern;

/**
 * 회원 입력 규칙. 아이디·닉네임은 DB CHECK와 같은 규칙이라 저장 때 DB가 한 번 더 막는다(erd.dbml member_account).
 */
public final class MemberRules {

	/** 아이디: 영문 소문자로 시작, 영문 소문자·숫자 4~20자 (DB CHECK REGEXP_LIKE와 같음) */
	public static final Pattern MEMBER_ID = Pattern.compile("^[a-z][a-z0-9]{3,19}$");

	/** 닉네임: 2~12자 한글·영문·숫자·_ (DB CHECK와 같음), deleted_로 시작할 수 없음(탈퇴 마스킹 값) */
	public static final Pattern NICKNAME = Pattern.compile("^[가-힣A-Za-z0-9_]{2,12}$");
	public static final String WITHDRAWN_NICKNAME_PREFIX = "deleted_";

	/** 이메일: 형식만 간단히(실제 주인 확인은 가입 뒤 이메일 인증), 컬럼 길이 100 */
	public static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
	public static final int EMAIL_MAX = 100;

	/** 비밀번호: 8~20자, 영문·숫자·특수문자 중 2종류 이상, 아이디를 포함할 수 없음 (앱 정책) */
	public static final int PASSWORD_MIN = 8;
	public static final int PASSWORD_MAX = 20;

	/** 가입 가능 나이: 만 14세 이상 */
	public static final int MIN_AGE = 14;

	/** 탈퇴 후 재가입 제한 일수 (약관) */
	public static final int REJOIN_BLOCK_DAYS = 30;

	/** 선호 스타일 최대 개수 */
	public static final int MAX_STYLES = 3;

	/** 로그인 잠금: 연속 실패 횟수와 잠금 시간(분) */
	public static final int LOGIN_FAIL_LIMIT = 5;
	public static final int LOGIN_LOCK_MINUTES = 30;

	/** 가입·로그인 경로 (공통 코드 CHANNEL) */
	public static final Set<String> CHANNELS = Set.of("PC_WEB", "MOBILE_WEB", "APP_IOS", "APP_ANDROID");

	private MemberRules() {
	}

	/** 비밀번호 규칙에 맞지 않으면 이유, 맞으면 null */
	public static String passwordProblem(String password, String memberId) {
		if (password == null || password.length() < PASSWORD_MIN || password.length() > PASSWORD_MAX) {
			return "비밀번호는 " + PASSWORD_MIN + "~" + PASSWORD_MAX + "자로 입력해 주세요.";
		}
		if (password.chars().anyMatch(c -> c <= ' ' || c > '~')) {
			return "비밀번호에는 공백·한글을 쓸 수 없습니다.";
		}
		int kinds = 0;
		kinds += password.chars().anyMatch(Character::isLetter) ? 1 : 0;
		kinds += password.chars().anyMatch(Character::isDigit) ? 1 : 0;
		kinds += password.chars().anyMatch(c -> !Character.isLetterOrDigit(c)) ? 1 : 0;
		if (kinds < 2) {
			return "비밀번호는 영문·숫자·특수문자 중 2종류 이상을 섞어 주세요.";
		}
		if (memberId != null && !memberId.isEmpty() && password.toLowerCase().contains(memberId.toLowerCase())) {
			return "비밀번호에 아이디를 넣을 수 없습니다.";
		}
		return null;
	}

}
