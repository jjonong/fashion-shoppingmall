package com.fashionmall.common.crypto;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 개인정보 암호화 (설계 규칙: 개인정보).
 * <ul>
 * <li>{@code _enc} 컬럼: AES-256-GCM. 같은 값도 매번 다른 암호문(무작위 IV 12바이트를 앞에 붙여 Base64). 실제 값이 필요할 때 복호화.</li>
 * <li>{@code _hash} 검색값: HMAC-SHA256(서버 비밀 키) 16진수 64자. 휴대폰 번호·CI처럼 경우의 수가 적은 값을 같은 값끼리 찾을 때.</li>
 * </ul>
 * 키는 application-local.properties(git 제외)의 app.crypto.aes-key·hmac-key (Base64 32바이트).
 */
@Component
public class PersonalDataCrypto {

	private static final int IV_BYTES = 12;
	private static final int TAG_BITS = 128;

	private final SecretKeySpec aesKey;
	private final SecretKeySpec hmacKey;
	private final SecureRandom random = new SecureRandom();

	public PersonalDataCrypto(@Value("${app.crypto.aes-key}") String aesKey,
			@Value("${app.crypto.hmac-key}") String hmacKey) {
		this.aesKey = new SecretKeySpec(key32(aesKey, "app.crypto.aes-key"), "AES");
		this.hmacKey = new SecretKeySpec(key32(hmacKey, "app.crypto.hmac-key"), "HmacSHA256");
	}

	private static byte[] key32(String base64, String name) {
		byte[] key = Base64.getDecoder().decode(base64);
		if (key.length != 32) {
			throw new IllegalStateException(name + "는 Base64로 쓴 32바이트여야 합니다: " + key.length + "바이트");
		}
		return key;
	}

	/** 암호화 ({@code _enc} 컬럼에 저장할 값) */
	public String encrypt(String plain) {
		if (plain == null) {
			return null;
		}
		try {
			byte[] iv = new byte[IV_BYTES];
			random.nextBytes(iv);
			Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
			cipher.init(Cipher.ENCRYPT_MODE, aesKey, new GCMParameterSpec(TAG_BITS, iv));
			byte[] body = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
			return Base64.getEncoder().encodeToString(ByteBuffer.allocate(iv.length + body.length).put(iv).put(body).array());
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException("암호화 실패", e);
		}
	}

	/** 복호화 */
	public String decrypt(String encrypted) {
		if (encrypted == null) {
			return null;
		}
		try {
			byte[] all = Base64.getDecoder().decode(encrypted);
			Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
			cipher.init(Cipher.DECRYPT_MODE, aesKey, new GCMParameterSpec(TAG_BITS, all, 0, IV_BYTES));
			return new String(cipher.doFinal(all, IV_BYTES, all.length - IV_BYTES), StandardCharsets.UTF_8);
		} catch (GeneralSecurityException | IllegalArgumentException e) {
			throw new IllegalStateException("복호화 실패(키가 다르거나 값이 손상됨)", e);
		}
	}

	/** 검색값 ({@code _hash} 컬럼에 저장·비교할 값) */
	public String hmac(String plain) {
		if (plain == null) {
			return null;
		}
		try {
			Mac mac = Mac.getInstance("HmacSHA256");
			mac.init(hmacKey);
			return HexFormat.of().formatHex(mac.doFinal(plain.getBytes(StandardCharsets.UTF_8)));
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException("HMAC 계산 실패", e);
		}
	}

}
