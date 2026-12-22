package com.fashionmall.common.crypto;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * 개인정보 암호화 (설계 규칙: 개인정보).
 * <ul>
 * <li>{@code _enc} 컬럼: AES-256-GCM. 같은 값도 매번 다른 암호문(무작위 IV 12바이트를 앞에 붙여 Base64). 실제 값이 필요할 때 복호화.</li>
 * <li>{@code _hash} 검색값: HMAC-SHA256(서버 비밀 키) 16진수 64자. 휴대폰 번호·CI처럼 경우의 수가 적은 값을 같은 값끼리 찾을 때.</li>
 * </ul>
 * 키는 application-local.properties(git 제외)의 app.crypto.aes-key·hmac-key (Base64 32바이트).
 * <p>
 * <b>키 버전</b> (보안 기준서 7.2·7.3: 암호문에 키 버전을 함께 저장해 키를 바꿀 수 있게): 새 암호문은 {@code v{버전}:Base64}이고
 * 버전 글자를 GCM 추가 인증 데이터로 묶어 접두사만 바꿔 다른 키로 풀게 할 수 없다.
 * 지금 쓰는 버전은 {@code app.crypto.aes-key-version}(기본 1), 버전별 키는 {@code app.crypto.aes-keys.{버전}}(1번은 없으면 app.crypto.aes-key).
 * 키를 바꿀 때: 새 버전 키를 추가하고 aes-key-version을 올림 → 새로 쓰는 값은 새 키, 옛 값은 옛 키로 계속 읽힘 → 배치로 옛 값을 다시 암호화한 뒤 옛 키를 뺌.
 * 접두사가 없는 값(키 버전을 넣기 전 암호문)은 1번 키로 읽는다.
 * HMAC 검색값은 버전이 없다: HMAC 키를 바꾸면 모든 검색값을 원문에서 다시 계산해야 함(원문은 _enc를 풀어서).
 */
@Component
public class PersonalDataCrypto {

	private static final int IV_BYTES = 12;
	private static final int TAG_BITS = 128;
	private static final Pattern VERSIONED = Pattern.compile("^v([0-9]{1,3}):(.+)$");

	private final Map<Integer, SecretKeySpec> aesKeys = new ConcurrentHashMap<>();
	private final int currentVersion;
	private final Environment env;
	private final SecretKeySpec hmacKey;
	private final SecureRandom random = new SecureRandom();

	public PersonalDataCrypto(Environment env, @Value("${app.crypto.aes-key-version:1}") int currentVersion,
			@Value("${app.crypto.hmac-key}") String hmacKey) {
		this.env = env;
		this.currentVersion = currentVersion;
		this.hmacKey = new SecretKeySpec(key32(hmacKey, "app.crypto.hmac-key"), "HmacSHA256");
		aesKey(currentVersion); // 지금 버전 키가 없으면 켤 때 바로 알림
	}

	private SecretKeySpec aesKey(int version) {
		return aesKeys.computeIfAbsent(version, v -> {
			String name = "app.crypto.aes-keys." + v;
			String base64 = env.getProperty(name);
			if (base64 == null && v == 1) {
				name = "app.crypto.aes-key";
				base64 = env.getProperty(name);
			}
			if (base64 == null) {
				throw new IllegalStateException("암호키 " + name + "가 없습니다.");
			}
			return new SecretKeySpec(key32(base64, name), "AES");
		});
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
			String prefix = "v" + currentVersion + ":";
			cipher.init(Cipher.ENCRYPT_MODE, aesKey(currentVersion), new GCMParameterSpec(TAG_BITS, iv));
			cipher.updateAAD(prefix.getBytes(StandardCharsets.US_ASCII));
			byte[] body = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
			return prefix + Base64.getEncoder().encodeToString(ByteBuffer.allocate(iv.length + body.length).put(iv).put(body).array());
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
			Matcher m = VERSIONED.matcher(encrypted);
			int version = m.matches() ? Integer.parseInt(m.group(1)) : 1;
			byte[] all = Base64.getDecoder().decode(m.matches() ? m.group(2) : encrypted);
			Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
			cipher.init(Cipher.DECRYPT_MODE, aesKey(version), new GCMParameterSpec(TAG_BITS, all, 0, IV_BYTES));
			if (m.matches()) {
				cipher.updateAAD(("v" + version + ":").getBytes(StandardCharsets.US_ASCII));
			}
			return new String(cipher.doFinal(all, IV_BYTES, all.length - IV_BYTES), StandardCharsets.UTF_8);
		} catch (GeneralSecurityException | IllegalArgumentException | IllegalStateException e) {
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
