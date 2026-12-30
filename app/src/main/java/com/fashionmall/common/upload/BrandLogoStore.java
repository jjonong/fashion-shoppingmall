package com.fashionmall.common.upload;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 브랜드 로고 저장 (서버 폴더 fashionmall.upload.dir/brands/연월/UUID.jpg, 주소 /api/files/brands/연월/UUID.jpg).
 * 가장 크게 쓰는 곳이 브랜드관의 96px이라 긴 변을 600px로 줄인다. 투명한 배경은 흰색이 된다.
 */
@Component
public class BrandLogoStore extends ImageFileStore {

	public static final String URL_PREFIX = "/api/files/brands/";
	static final int MAX_SIDE = 600;

	public BrandLogoStore(@Value("${fashionmall.upload.dir:uploads}") String dir) {
		super(dir, "brands", URL_PREFIX, MAX_SIDE, MAX_SIDE);
	}
}
