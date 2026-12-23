package com.fashionmall.common.security;

import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * 계정이나 주문이 없을 때도 비밀번호를 한 번 비교함.
 * 비교(bcrypt)는 일부러 느린 계산이라, 없는 아이디에서 건너뛰면 응답이 눈에 띄게 빨라 아이디가 있는지 알 수 있음.
 */
@Component
public class DecoyPassword {

	private final PasswordEncoder encoder;
	private final String hash;

	public DecoyPassword(PasswordEncoder encoder) {
		this.encoder = encoder;
		this.hash = encoder.encode(UUID.randomUUID().toString()); // 실제 비밀번호와 같은 설정(비용)으로
	}

	/** 결과는 쓰지 않음 (늘 틀린 비밀번호) */
	public void compare(String password) {
		encoder.matches(password, hash);
	}

}
