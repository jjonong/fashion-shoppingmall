package com.fashionmall.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import com.fashionmall.common.crypto.PersonalDataCrypto;

/** 개인정보 암호화 키 버전 (DB 없이) */
class PersonalDataCryptoTest {

	private static final String KEY1 = "AQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQE=";
	private static final String KEY2 = "AwMDAwMDAwMDAwMDAwMDAwMDAwMDAwMDAwMDAwMDAwM=";
	private static final String HMAC = "AgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgI=";

	private static PersonalDataCrypto crypto(int version) {
		MockEnvironment env = new MockEnvironment().withProperty("app.crypto.aes-key", KEY1).withProperty("app.crypto.aes-keys.2", KEY2);
		return new PersonalDataCrypto(env, version, HMAC);
	}

	@Test
	void 새_암호문에는_키_버전() {
		String enc = crypto(1).encrypt("01012345678");
		assertThat(enc).startsWith("v1:");
		assertThat(crypto(1).decrypt(enc)).isEqualTo("01012345678");
		assertThat(crypto(1).encrypt("01012345678")).isNotEqualTo(enc); // 무작위 IV
	}

	@Test
	void 키_버전을_넣기_전_암호문도_읽음() throws Exception {
		byte[] iv = new byte[12];
		Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
		c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(Base64.getDecoder().decode(KEY1), "AES"), new GCMParameterSpec(128, iv));
		byte[] body = c.doFinal("옛 암호문".getBytes(StandardCharsets.UTF_8));
		String legacy = Base64.getEncoder().encodeToString(ByteBuffer.allocate(12 + body.length).put(iv).put(body).array());
		assertThat(crypto(1).decrypt(legacy)).isEqualTo("옛 암호문");
	}

	@Test
	void 키를_바꿔도_옛_키_값을_읽고_접두사를_바꾸면_실패() {
		String old = crypto(1).encrypt("계좌 123");
		String now = crypto(2).encrypt("계좌 123");
		assertThat(now).startsWith("v2:");
		assertThat(crypto(2).decrypt(old)).isEqualTo("계좌 123");
		assertThat(crypto(2).decrypt(now)).isEqualTo("계좌 123");
		assertThatThrownBy(() -> crypto(2).decrypt("v1:" + now.substring(3))).isInstanceOf(IllegalStateException.class);
		assertThatThrownBy(() -> crypto(2).decrypt("v9:" + now.substring(3))).isInstanceOf(IllegalStateException.class);
		assertThatThrownBy(() -> new PersonalDataCrypto(new MockEnvironment().withProperty("app.crypto.aes-key", KEY1), 3, HMAC))
				.hasMessageContaining("app.crypto.aes-keys.3");
	}

}
