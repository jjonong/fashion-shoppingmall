package com.fashionmall.common.photo;

import java.util.List;

/**
 * 브랜드 관리자가 올린 상품 사진 (상품 모듈이 구현). DemoPhotos가 상품 사진을 고를 때 먼저 묻는다.
 * 올린 사진이 하나도 없는 상품(기초 데이터)은 빈 값이라 예시 사진을 쓴다.
 */
public interface UploadedProductPhotos {

	/** 올린 사진이 있는 상품의 사진 목록. 없으면 null */
	Uploaded find(String productCode);

	/**
	 * @param listImage 올려서 따로 지정한 목록 이미지 (없으면 null)
	 * @param gallery 갤러리 순서대로: 올린 사진은 주소, 기초 데이터의 가짜 주소는 null(예시 사진으로 바꿔 보여 줌)
	 */
	record Uploaded(String listImage, List<String> gallery) {
	}
}
