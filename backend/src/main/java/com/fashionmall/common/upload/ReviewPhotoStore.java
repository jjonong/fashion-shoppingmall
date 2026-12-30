package com.fashionmall.common.upload;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 리뷰 사진 저장 (서버 폴더 fashionmall.upload.dir/reviews/연월/UUID.jpg, 주소 /api/files/reviews/연월/UUID.jpg).
 * 긴 변을 1600px로 줄여 JPEG로 다시 저장한다(ImageFileStore).
 */
@Component
public class ReviewPhotoStore extends ImageFileStore {

	public static final String URL_PREFIX = "/api/files/reviews/";
	static final int MAX_SIDE = 1600;

	public ReviewPhotoStore(@Value("${fashionmall.upload.dir:uploads}") String dir) {
		super(dir, "reviews", URL_PREFIX, MAX_SIDE, MAX_SIDE);
	}
}
