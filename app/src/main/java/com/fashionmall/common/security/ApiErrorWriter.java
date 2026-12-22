package com.fashionmall.common.security;

import java.io.IOException;

import jakarta.servlet.http.HttpServletResponse;

/** 필터에서 컨트롤러와 같은 모양의 오류 JSON {@code {field, message, step}}을 직접 쓴다 (문장에는 따옴표·역슬래시를 넣지 않음) */
final class ApiErrorWriter {

	private ApiErrorWriter() {
	}

	static void write(HttpServletResponse response, int status, String message) throws IOException {
		response.setStatus(status);
		response.setContentType("application/json;charset=UTF-8");
		response.getWriter().write("{\"field\":null,\"message\":\"" + message.replace("\\", "").replace("\"", "") + "\",\"step\":null}");
	}
}
