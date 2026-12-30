package com.fashionmall.member;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import com.fashionmall.member.dto.JoinRequest;
import com.fashionmall.member.dto.VerifiedEmail;
import com.fashionmall.member.dto.VerifiedIdentity;

/** 테스트용 가입 요청 (기초 데이터 회원과 겹치지 않는 값) */
final class MemberTestData {

	static final String PASSWORD = "fashion!2026";
	static final LocalDateTime EMAIL_VERIFIED_AT = LocalDateTime.of(2026, 12, 14, 10, 5);

	private MemberTestData() {
	}

	static VerifiedIdentity identity(String ci, LocalDate birthDate) {
		return new VerifiedIdentity("박새봄", "010-1234-9876", birthDate, "F", ci, LocalDateTime.of(2026, 12, 14, 10, 0));
	}

	static JoinRequest join(String memberId, String email, String nickname, String ci) {
		return new JoinRequest(identity(ci, LocalDate.of(1999, 3, 15)), memberId, PASSWORD, email,
				new VerifiedEmail(email, EMAIL_VERIFIED_AT), nickname, "PC_WEB",
				Set.of("SERVICE", "PRIVACY", "AGE_14", "MARKETING"), true, true, false, false,
				List.of("MINIMAL", "CASUAL"), "198.51.100.7");
	}

	static JoinRequest join() {
		return join("newbie01", "newbie01@example.com", "새봄옷장", "CI-NEWBIE01");
	}

}
