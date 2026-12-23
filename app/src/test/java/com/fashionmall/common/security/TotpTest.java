package com.fashionmall.common.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import org.junit.jupiter.api.Test;

/** RFC 6238 부록 B의 예시 값(SHA1, 8자리 중 뒤 6자리)과 대조 */
class TotpTest {

	private static final String SECRET = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"; // "12345678901234567890"

	@Test
	void 표준_예시와_같은_번호() {
		assertThat(Totp.code(SECRET, Instant.ofEpochSecond(59))).isEqualTo("287082");
		assertThat(Totp.code(SECRET, Instant.ofEpochSecond(1111111109))).isEqualTo("081804");
		assertThat(Totp.code(SECRET, Instant.ofEpochSecond(20000000000L))).isEqualTo("353130");
	}

	@Test
	void 앞뒤_30초까지만_맞음() {
		Instant at = Instant.ofEpochSecond(1111111109);
		String code = Totp.code(SECRET, at);
		assertThat(Totp.match(SECRET, code, at.plusSeconds(30))).isEqualTo(1111111109 / 30);
		assertThat(Totp.match(SECRET, code, at.plusSeconds(90))).isEqualTo(-1);
		assertThat(Totp.match(SECRET, null, at)).isEqualTo(-1);
		assertThat(Totp.match(SECRET, "12a456", at)).isEqualTo(-1);
		assertThat(Totp.newSecret()).matches("[A-Z2-7]{32}").isNotEqualTo(Totp.newSecret());
	}
}
