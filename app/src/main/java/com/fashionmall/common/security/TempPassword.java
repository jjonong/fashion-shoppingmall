package com.fashionmall.common.security;

import java.security.SecureRandom;

/** 운영자가 발급하는 임시 비밀번호 (운영자·브랜드 관리자 계정). 이 비밀번호로 로그인하면 새 비밀번호를 정해야 끝난다 */
public final class TempPassword {

	/** 임시 비밀번호의 앞글자: 새 비밀번호는 이 글자로 시작할 수 없음 */
	public static final String PREFIX = "TMP-";
	private static final String CHARS = "ABCDEFGHJKMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789"; // 헷갈리는 0·O·1·l·I는 뺌
	private static final SecureRandom RANDOM = new SecureRandom();

	private TempPassword() {
	}

	public static String create() {
		StringBuilder sb = new StringBuilder(PREFIX);
		for (int i = 0; i < 12; i++) {
			sb.append(CHARS.charAt(RANDOM.nextInt(CHARS.length())));
		}
		return sb.toString();
	}

	public static boolean isTemp(String password) {
		return password != null && password.startsWith(PREFIX);
	}
}
