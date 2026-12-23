package com.fashionmall.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.URI;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/** 연습용 기능을 끈 서버(외부 공개용 설정) */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@TestPropertySource(properties = "fashionmall.demo.enabled=false")
class DemoOffApiTest {

	@Autowired
	MockMvc mvc;
	@Autowired
	@Qualifier("requestMappingHandlerMapping")
	RequestMappingHandlerMapping mappings;

	private int send(String path) throws Exception {
		return mvc.perform(post(URI.create(path)).contentType(MediaType.APPLICATION_JSON).content("{}")).andReturn().getResponse().getStatus();
	}

	@Test
	void 인증번호나_링크를_화면에_보여_주는_요청은_받지_않음() throws Exception {
		for (String p : List.of("/api/join/identity/send", "/api/join/identity/verify", "/api/join/email/send", "/api/find/identity/send",
				"/api/my/info/phone/send", "/api/my/info/email/send", "/api/password/reset/request", "/api/partner/login", "/api/partner/login/resend",
				"/api/partner/logi%6E", "/api/guest/phone/send")) {
			assertThat(send(p)).as(p).isEqualTo(503);
		}
	}

	@Test
	void 연습용_소셜_로그인과_배송_버튼은_없는_주소() throws Exception {
		assertThat(send("/api/login/social")).isEqualTo(404);
		assertThat(send("/api/my/info/social/KAKAO")).isEqualTo(404);
		mvc.perform(get("/api/login/form")).andExpect(status().isOk()).andExpect(jsonPath("$.providers.length()").value(0));
		mvc.perform(get("/api/partner/me")).andExpect(jsonPath("$.demo").value(false));
		mvc.perform(get("/api/chat")).andExpect(jsonPath("$.enabled").value(false)); // 쇼핑 도우미의 연습용 응답도 꺼짐

		// 이름이 demo-로 시작하는 주소는 하나도 빠짐없이
		List<String> demos = mappings.getHandlerMethods().keySet().stream().flatMap(i -> i.getPatternValues().stream())
				.filter(p -> p.contains("/demo-")).toList();
		assertThat(demos).hasSizeGreaterThanOrEqualTo(2);
		for (String p : demos) {
			assertThat(send(p.replaceAll("\\{[^}]+}", "1"))).as(p).isEqualTo(404);
		}
	}

	@Test
	void 아이디_비밀번호_로그인과_상품_보기는_그대로() throws Exception {
		assertThat(send("/api/login")).isEqualTo(400);
		mvc.perform(get("/api/products")).andExpect(status().isOk());
	}
}
