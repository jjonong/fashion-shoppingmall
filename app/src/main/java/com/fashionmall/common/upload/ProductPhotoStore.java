package com.fashionmall.common.upload;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 상품 사진 저장 (서버 폴더 fashionmall.upload.dir/products/연월/UUID.jpg, 주소 /api/files/products/연월/UUID.jpg).
 * 갤러리·목록 이미지와 상세 설명 속 이미지를 같이 저장한다. 상세 이미지는 세로로 긴 그림이 많아
 * 폭만 1600px로 줄이고 높이는 12000px까지 둔다.
 */
@Component
public class ProductPhotoStore extends ImageFileStore {

	public static final String URL_PREFIX = "/api/files/products/";

	public ProductPhotoStore(@Value("${fashionmall.upload.dir:uploads}") String dir) {
		super(dir, "products", URL_PREFIX, 1600, 12000);
	}
}
