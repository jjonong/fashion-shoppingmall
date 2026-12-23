package com.fashionmall.common.security;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * OTP 앱(Google Authenticator 등)의 시간 기반 일회용 비밀번호 (RFC 6238: HMAC-SHA1, 30초, 6자리).
 * 비밀키는 앱이 읽는 Base32 글자로 다룬다.
 */
public final class Totp {

	private static final int STEP_SECONDS = 30;
	private static final String BASE32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
	private static final SecureRandom RANDOM = new SecureRandom();

	private Totp() {
	}

	/** 새 비밀키 (20바이트 = Base32 32글자) */
	public static String newSecret() {
		byte[] b = new byte[20];
		RANDOM.nextBytes(b);
		StringBuilder sb = new StringBuilder();
		int buffer = 0, bits = 0;
		for (byte x : b) {
			buffer = (buffer << 8) | (x & 0xff);
			bits += 8;
			while (bits >= 5) {
				bits -= 5;
				sb.append(BASE32.charAt((buffer >> bits) & 31));
			}
		}
		return sb.toString();
	}

	/** 지금 시각의 번호 */
	public static String code(String secret, Instant at) {
		return codeAt(secret, step(at));
	}

	/** 맞은 번호의 시간 칸, 틀리면 -1. 휴대폰 시계가 조금 어긋날 수 있어 앞뒤 한 칸(30초)까지 */
	public static long match(String secret, String code, Instant at) {
		if (code == null || !code.matches("\\d{6}")) {
			return -1;
		}
		long now = step(at);
		long found = -1;
		for (long s = now - 1; s <= now + 1; s++) {
			if (MessageDigest.isEqual(codeAt(secret, s).getBytes(StandardCharsets.US_ASCII), code.getBytes(StandardCharsets.US_ASCII))) {
				found = s;
			}
		}
		return found;
	}

	private static long step(Instant at) {
		return at.getEpochSecond() / STEP_SECONDS;
	}

	private static String codeAt(String secret, long step) {
		try {
			Mac mac = Mac.getInstance("HmacSHA1");
			mac.init(new SecretKeySpec(decode(secret), "HmacSHA1"));
			byte[] h = mac.doFinal(ByteBuffer.allocate(8).putLong(step).array());
			int o = h[h.length - 1] & 0xf;
			return String.format("%06d", (ByteBuffer.wrap(h, o, 4).getInt() & 0x7fffffff) % 1_000_000);
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException(e);
		}
	}

	private static byte[] decode(String s) {
		ByteBuffer out = ByteBuffer.allocate(s.length() * 5 / 8);
		int buffer = 0, bits = 0;
		for (char c : s.toCharArray()) {
			buffer = (buffer << 5) | BASE32.indexOf(c);
			bits += 5;
			if (bits >= 8) {
				bits -= 8;
				out.put((byte) (buffer >> bits));
			}
		}
		return out.array();
	}
}
