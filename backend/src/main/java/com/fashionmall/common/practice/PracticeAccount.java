package com.fashionmall.common.practice;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 실습용 공용 계정: 같은 아이디·비밀번호로 쇼핑몰(회원)·브랜드 관리자 센터(대표 관리자)·운영자 페이지(실습 역할)에 로그인.
 * 비밀번호는 설정 {@code fashionmall.practice.password}(내 PC는 저장소의 값, 공개 서버는 그 서버의 비밀 값 파일)이고, 비어 있거나 연습용 기능이 꺼진 서버에서는 없는 것과 같다.
 * <p>
 * 여러 사람이 함께 쓰므로 비밀번호 변경·탈퇴·정지처럼 다른 사람이 못 들어오게 되는 처리는 막고, 운영자 로그인의 OTP는 건너뛴다.
 */
@Component
public class PracticeAccount {

	/** 운영자 역할: 업무 처리는 모두 할 수 있고 운영자 계정 관리·개인정보 가림 해제·다운로드는 못 함 */
	public static final String ROLE = "PRACTICE";
	public static final String BLOCKED = "여러 사람이 함께 쓰는 실습용 계정이라 할 수 없는 처리입니다.";

	private final String id;
	private final String password;
	private final String sellerId;
	private final boolean enabled;

	public PracticeAccount(@Value("${fashionmall.practice.id:practice}") String id, @Value("${fashionmall.practice.password:}") String password,
			@Value("${fashionmall.practice.seller-id:noon-company}") String sellerId, @Value("${fashionmall.demo.enabled:false}") boolean demo) {
		this.id = id.strip();
		this.password = password.strip();
		this.sellerId = sellerId.strip();
		this.enabled = demo && !this.id.isEmpty() && !this.password.isEmpty();
	}

	public boolean enabled() {
		return enabled;
	}

	/** 이 아이디가 실습용 계정인지 (꺼져 있으면 늘 false) */
	public boolean is(String userId) {
		return enabled && userId != null && id.equalsIgnoreCase(userId.strip());
	}

	/** 운영자 로그인에서 OTP를 건너뛸 계정인지: 역할이 실습일 때만 (다른 역할로 바꾸면 OTP가 다시 필요) */
	public boolean skipsOtp(String adminId, String roleCode) {
		return is(adminId) && ROLE.equals(roleCode);
	}

	public String id() {
		return id;
	}

	public String password() {
		return password;
	}

	public String sellerId() {
		return sellerId;
	}
}
