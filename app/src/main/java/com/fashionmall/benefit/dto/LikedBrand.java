package com.fashionmall.benefit.dto;

import java.time.LocalDateTime;

/** 찜한 브랜드 (열 순서 = 생성자 순서) */
public record LikedBrand(String brandId, String brandNameEn, String brandNameKo, int likeCount, String status, LocalDateTime likedAt,
		int productCount) {
}
