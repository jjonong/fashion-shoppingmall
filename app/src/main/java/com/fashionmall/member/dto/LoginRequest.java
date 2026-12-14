package com.fashionmall.member.dto;

/**
 * 아이디·비밀번호 로그인 요청.
 *
 * @param memberId 아이디
 * @param password 비밀번호
 * @param loginChannel 로그인 경로 PC_WEB/MOBILE_WEB/APP_IOS/APP_ANDROID
 * @param ipAddress 접속 IP (로그인 기록)
 * @param userAgent 접속 환경(User-Agent)
 */
public record LoginRequest(String memberId, String password, String loginChannel, String ipAddress,
		String userAgent) {
}
