package com.fashionmall.common.security;

import org.springframework.web.util.UrlPathHelper;

import jakarta.servlet.http.HttpServletRequest;

/**
 * 필터가 비교할 요청 주소. {@code getRequestURI()}는 디코딩하지 않은 주소라 {@code /api/logi%6E}처럼 쓰면
 * 필터는 다른 주소로 보고 지나치는데 컨트롤러는 {@code /api/login}으로 처리한다 → 디코딩하고 {@code ;파라미터}를 뗀 주소로 비교.
 */
final class ApiPaths {

	private ApiPaths() {
	}

	static String of(HttpServletRequest request) {
		return UrlPathHelper.defaultInstance.getPathWithinApplication(request);
	}
}
