package com.fashionmall.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** 보안 보완: 요청 제한 · Origin 검사 · 보안 헤더 · 오류 응답 · 로그에 비밀이 남지 않음 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@ExtendWith(OutputCaptureExtension.class)
@Import(SecurityApiTest.Boom.class)
@TestPropertySource(properties = { "fashionmall.rate.enabled=true", "fashionmall.rate.login=3/10", "fashionmall.rate.guest-order-fail=3/10",
		"fashionmall.rate.reset=10/10" })
class SecurityApiTest {

	/** 처리하지 못한 예외를 일부러 내는 주소 (테스트 전용) */
	@RestController
	static class Boom {
		@GetMapping("/api/test/boom")
		String boom() {
			throw new IllegalStateException("SELECT secret_column FROM member_account");
		}
	}

	private static final String GUEST_ORDER = "20261128000001"; // 비밀번호 guest1234!

	@Autowired
	MockMvc mvc;

	private String json(String... kv) {
		StringBuilder sb = new StringBuilder("{");
		for (int i = 0; i < kv.length; i += 2) {
			sb.append(i == 0 ? "" : ",").append('"').append(kv[i]).append("\":\"").append(kv[i + 1]).append('"');
		}
		return sb.append('}').toString();
	}

	@Test
	void 로그인은_IP별_횟수를_넘으면_429() throws Exception {
		for (int i = 0; i < 3; i++) {
			mvc.perform(post("/api/login").contentType(MediaType.APPLICATION_JSON).content(json("memberId", "jiwoo01", "password", "wrong-" + i)))
					.andExpect(status().is4xxClientError()).andExpect(status().is(not429()));
		}
		mvc.perform(post("/api/login").contentType(MediaType.APPLICATION_JSON).content(json("memberId", "jiwoo01", "password", "x")))
				.andExpect(status().isTooManyRequests()).andExpect(header().exists("Retry-After"))
				.andExpect(jsonPath("$.message", containsString("요청이 너무 많습니다")));
	}

	private static org.hamcrest.Matcher<Integer> not429() {
		return not(429);
	}

	@Test
	void 비회원_주문_조회는_세션을_바꿔도_주문_번호별로_막힘() throws Exception {
		for (int i = 0; i < 3; i++) {
			mvc.perform(post("/api/guest/orders/lookup").session(new MockHttpSession()).contentType(MediaType.APPLICATION_JSON)
					.content(json("orderNo", GUEST_ORDER, "password", "wrong"))).andExpect(status().isBadRequest());
		}
		// 새 세션 + 맞는 비밀번호여도 이 주문은 잠시 막힘
		mvc.perform(post("/api/guest/orders/lookup").session(new MockHttpSession()).contentType(MediaType.APPLICATION_JSON)
				.content(json("orderNo", GUEST_ORDER, "password", "guest1234!")))
				.andExpect(status().isTooManyRequests()).andExpect(header().exists("Retry-After"));
	}

	@Test
	void 재설정_요청은_아이디별로도_제한() throws Exception {
		for (int i = 0; i < 3; i++) {
			mvc.perform(post("/api/password/reset/request").contentType(MediaType.APPLICATION_JSON).content(json("memberId", "minseo22", "email", "x@example.com")))
					.andExpect(status().isOk());
		}
		mvc.perform(post("/api/password/reset/request").contentType(MediaType.APPLICATION_JSON).content(json("memberId", " MINSEO22 ", "email", "x@example.com")))
				.andExpect(status().isTooManyRequests());
	}

	@Test
	void 다른_사이트에서_보낸_요청은_403() throws Exception {
		mvc.perform(post("/api/logout").header("Origin", "https://evil.example")).andExpect(status().isForbidden())
				.andExpect(jsonPath("$.message").value("허용되지 않은 곳에서 보낸 요청입니다."));
		mvc.perform(post("/api/logout").header("Referer", "https://evil.example/page")).andExpect(status().isForbidden());
		mvc.perform(post("/api/logout").header("Origin", "http://localhost:5173")).andExpect(status().is2xxSuccessful());
		mvc.perform(post("/api/logout").header("Referer", "http://localhost:5173/mypage")).andExpect(status().is2xxSuccessful());
		mvc.perform(post("/api/logout")).andExpect(status().is2xxSuccessful()); // 브라우저가 아닌 요청
		// 결제사 웹훅은 출처 검사 없음, GET도 검사 없음
		mvc.perform(post("/api/payments/toss/webhook").header("Origin", "https://evil.example").contentType(MediaType.APPLICATION_JSON).content("{}"))
				.andExpect(status().isOk());
		mvc.perform(get("/api/products").header("Origin", "https://evil.example")).andExpect(status().isOk());
	}

	@Test
	void 보안_헤더와_개인정보_응답은_no_store() throws Exception {
		mvc.perform(get("/api/me")).andExpect(header().string("X-Content-Type-Options", "nosniff"))
				.andExpect(header().string("X-Frame-Options", "DENY"))
				.andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"))
				.andExpect(header().string("Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'"))
				.andExpect(header().string("Cache-Control", "no-store"));
		mvc.perform(get("/api/products")).andExpect(header().doesNotExist("Cache-Control"));
	}

	@Test
	void 오류_응답에는_내부_정보가_없음(CapturedOutput output) throws Exception {
		String body = mvc.perform(get("/api/test/boom")).andExpect(status().isInternalServerError())
				.andExpect(jsonPath("$.message", containsString("오류 번호"))).andReturn().getResponse().getContentAsString();
		assertThat(body).doesNotContain("secret_column").doesNotContain("IllegalStateException");
		String errorId = body.replaceAll(".*오류 번호 ([0-9a-f]{8}).*", "$1");
		assertThat(output.getOut() + output.getErr()).contains("[" + errorId + "]"); // 서버 로그에서 같은 번호로 찾음
		mvc.perform(post("/api/password/reset").contentType(MediaType.APPLICATION_JSON).content("{broken")).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("요청 형식이 올바르지 않습니다."));
		mvc.perform(post("/api/products")).andExpect(status().isMethodNotAllowed())
				.andExpect(jsonPath("$.message").value("허용하지 않는 요청 방식입니다."));
	}

	@Test
	void 로그에_비밀번호_토큰_휴대폰이_남지_않음(CapturedOutput output) throws Exception {
		mvc.perform(post("/api/login").contentType(MediaType.APPLICATION_JSON).content(json("memberId", "haeun21", "password", "Leak!Pass2026")));
		String res = mvc.perform(post("/api/password/reset/request").contentType(MediaType.APPLICATION_JSON)
				.content(json("memberId", "jiwoo01", "email", "jiwoo01@example.com"))).andReturn().getResponse().getContentAsString();
		String token = res.replaceAll(".*token=([^\"]+)\".*", "$1");
		mvc.perform(post("/api/join/identity/send").contentType(MediaType.APPLICATION_JSON).content(json("name", "홍길동", "birthDate", "1990-01-01",
				"gender", "M", "carrier", "SKT", "phone1", "010", "phone2", "9876", "phone3", "5432")));
		String logs = output.getOut() + output.getErr();
		assertThat(token).hasSizeGreaterThan(20);
		assertThat(logs).doesNotContain("Leak!Pass2026").doesNotContain(token).doesNotContain("98765432").doesNotContain("9876-5432");
	}

	/** 주소를 퍼센트로 바꿔 써도 같은 주소로 봐야 함 */
	@Test
	void 주소를_인코딩해도_요청_제한과_출처_검사를_피할_수_없음() throws Exception {
		for (int i = 0; i < 3; i++) {
			mvc.perform(post(java.net.URI.create("/api/logi%6E")).with(ip("203.0.113.9")).contentType(MediaType.APPLICATION_JSON)
					.content(json("memberId", "nobody99", "password", "x"))).andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value("아이디 또는 비밀번호가 맞지 않습니다.")); // 컨트롤러는 로그인으로 처리함
		}
		mvc.perform(post(java.net.URI.create("/api/lo%67in")).with(ip("203.0.113.9")).contentType(MediaType.APPLICATION_JSON)
				.content(json("memberId", "nobody99", "password", "x"))).andExpect(status().isTooManyRequests());
		mvc.perform(post(java.net.URI.create("/%61pi/logout")).header("Origin", "https://evil.example")).andExpect(status().isForbidden());
	}

	private static org.springframework.test.web.servlet.request.RequestPostProcessor ip(String ip) {
		return r -> {
			r.setRemoteAddr(ip);
			return r;
		};
	}

}
