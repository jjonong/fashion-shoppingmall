package com.fashionmall.member.dto;

import java.util.List;
import java.util.Set;

/**
 * 회원가입 요청 (가입 화면 4단계: 본인인증 → 약관 동의 → 정보 입력 → 취향 선택).
 *
 * @param identity 휴대폰 본인인증 결과
 * @param memberId 아이디
 * @param password 비밀번호(평문, 해시만 저장)
 * @param email 이메일
 * @param verifiedEmail 가입 화면에서 인증번호로 확인한 이메일 (email과 같은 주소여야 가입)
 * @param nickname 닉네임
 * @param joinChannel 가입 경로 PC_WEB/MOBILE_WEB/APP_IOS/APP_ANDROID
 * @param agreedTerms 동의한 약관 유형(SERVICE·PRIVACY·AGE_14 필수, MARKETING·SIZE_RECOMMEND 선택)
 * @param smsMarketing 문자 광고 수신 (마케팅 동의했을 때만)
 * @param emailMarketing 이메일 광고 수신
 * @param pushMarketing 앱 푸시 광고 수신
 * @param nightPushMarketing 야간(21~8시) 광고 푸시 수신 (앱 푸시를 받을 때만)
 * @param styleCodes 고른 스타일(최대 3개, 건너뛰면 빈 목록)
 * @param ipAddress 접속 IP (약관 동의 증명)
 */
public record JoinRequest(VerifiedIdentity identity, String memberId, String password, String email,
		VerifiedEmail verifiedEmail, String nickname, String joinChannel, Set<String> agreedTerms, boolean smsMarketing,
		boolean emailMarketing, boolean pushMarketing, boolean nightPushMarketing, List<String> styleCodes,
		String ipAddress) {
}
