package com.fashionmall.common.web;

/**
 * API 오류 응답: 화면에 보일 문장 + 문제가 있는 칸(없으면 null) + 열어야 할 단계(가입 화면, 없으면 null).
 */
public record ApiError(String field, String message, Integer step) {

	public static ApiError of(String message) {
		return new ApiError(null, message, null);
	}
}
