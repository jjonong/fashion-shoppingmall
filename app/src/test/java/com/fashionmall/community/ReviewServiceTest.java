package com.fashionmall.community;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.fashionmall.community.dto.ReviewSection;
import com.fashionmall.community.dto.ReviewView;
import com.fashionmall.community.service.ReviewService;

/** 상품 상세 리뷰 거르기: 코트(1000123) 리뷰 11개, 포토 6 · jiwoo01과 비슷한 체형 5 · 둘 다 3 (기초 데이터) */
@SpringBootTest
class ReviewServiceTest {

	@Autowired
	ReviewService reviewService;

	@Test
	void 비회원은_전체와_포토_리뷰만() {
		ReviewSection all = reviewService.section("1000123", false, true, null);
		assertThat(all.getTotal()).isEqualTo(11);
		assertThat(all.getPhotoCount()).isEqualTo(6);
		assertThat(all.isSimilar()).as("체형이 없으면 비슷한 체형으로 거르지 않음").isFalse();
		assertThat(all.getReviews()).hasSize(11);
		assertThat(reviewService.section("1000123", true, false, null).getReviews()).hasSize(6)
				.allMatch(v -> "Y".equals(v.getReview().getIsPhotoReview()));
	}

	@Test
	void 로그인_회원은_비슷한_체형으로_거름() {
		ReviewSection s = reviewService.section("1000123", false, true, "jiwoo01");
		assertThat(s.getSimilarCount()).isEqualTo(5);
		assertThat(s.getBothCount()).isEqualTo(3);
		assertThat(s.getReviews()).hasSize(5).allMatch(ReviewView::isSimilar)
				.allMatch(v -> "Y".equals(v.getReview().getIsBodyPublic()))
				.allMatch(v -> Math.abs(v.getReview().getHeightCm() - s.getMe().getHeightCm()) <= 3
						&& Math.abs(v.getReview().getWeightKg() - s.getMe().getWeightKg()) <= 3);
		assertThat(reviewService.section("1000123", true, true, "jiwoo01").getReviews()).hasSize(3);
	}

	@Test
	void 최신순() {
		ReviewSection s = reviewService.section("1000123", false, false, null);
		for (int i = 1; i < s.getReviews().size(); i++) {
			assertThat(s.getReviews().get(i - 1).getReview().getCreatedAt()).isAfterOrEqualTo(s.getReviews().get(i).getReview().getCreatedAt());
		}
	}
}
