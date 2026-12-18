package com.fashionmall.common.web;

import java.util.List;

import com.fashionmall.common.photo.DemoPhotos;

/**
 * 화면 데이터 + 이번 응답에 쓴 예시 사진의 작가 목록(꼬리말에 표기, Unsplash 라이선스).
 */
public record PageData<T>(T data, List<String> photoCredits) {

	public static <T> PageData<T> of(T data) {
		return new PageData<>(data, DemoPhotos.credits());
	}
}
