package com.fashionmall.community;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.community.dto.HelpfulResult;
import com.fashionmall.community.dto.ReviewSection;
import com.fashionmall.community.dto.ReviewView;
import com.fashionmall.community.service.ReviewHelpfulException;
import com.fashionmall.community.service.ReviewService;

/**
 * 상품 상세 리뷰 거르기: 기초 데이터의 코트(1000123) 리뷰 11개 = 포토 6 · jiwoo01(키 165·몸무게 52)과 비슷한 체형 5 · 둘 다 3.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ReviewServiceTest {

	@Autowired
	ReviewService reviewService;

	@Autowired
	JdbcTemplate jdbc;

	@Test
	void 조건별_개수와_거르기() {
		ReviewSection all = reviewService.section("1000123", false, false, "jiwoo01");
		assertThat(all.getTotal()).isEqualTo(11);
		assertThat(all.getPhotoCount()).isEqualTo(6);
		assertThat(all.getSimilarCount()).isEqualTo(5);
		assertThat(all.getBothCount()).isEqualTo(3);
		assertThat(all.getReviews()).hasSize(11);
		assertThat(all.getReviews()).filteredOn(ReviewView::isSimilar).hasSize(5);

		assertThat(reviewService.section("1000123", true, false, "jiwoo01").getReviews()).hasSize(6)
				.allMatch(v -> "Y".equals(v.getReview().getIsPhotoReview()) && !v.getImageUrls().isEmpty());
		assertThat(reviewService.section("1000123", false, true, "jiwoo01").getReviews()).hasSize(5)
				.allMatch(v -> "Y".equals(v.getReview().getIsBodyPublic()));
		assertThat(reviewService.section("1000123", true, true, "jiwoo01").getReviews()).hasSize(3);
	}

	@Test
	void 비회원이면_비슷한_체형으로_거르지_않는다() {
		ReviewSection guest = reviewService.section("1000123", false, true, null);
		assertThat(guest.isSimilar()).isFalse();
		assertThat(guest.getReviews()).hasSize(11);
		assertThat(guest.getSimilarCount()).isZero();
		assertThat(guest.getMe()).isNull();
	}

	@Test
	void 최신순이고_작성자는_가리고_구매_옵션을_보여준다() {
		ReviewSection s = reviewService.section("1000123", false, false, null);
		ReviewView first = s.getReviews().get(0), last = s.getReviews().get(s.getReviews().size() - 1);
		assertThat(first.getReview().getCreatedAt()).isAfterOrEqualTo(last.getReview().getCreatedAt());
		assertThat(first.getWriter()).endsWith("***").hasSize(6);
		assertThat(first.getOptionLabel()).contains(" / ");
	}

	@Test
	void 숨긴_리뷰는_빠진다() {
		String key = jdbc.queryForObject("SELECT CONCAT(order_no, ',', item_no) FROM product_review"
				+ " WHERE product_code = '1000123' AND is_photo_review = 'Y' LIMIT 1", String.class);
		String[] k = key.split(",");
		jdbc.update("UPDATE product_review SET status = 'HIDDEN', hide_reason = '테스트', hidden_at = NOW()"
				+ " WHERE order_no = ? AND item_no = ?", k[0], Integer.parseInt(k[1]));
		ReviewSection s = reviewService.section("1000123", false, false, null);
		assertThat(s.getTotal()).isEqualTo(10);
		assertThat(s.getPhotoCount()).isEqualTo(5);
	}

	// ---------------------------------------------------------------- 도움돼요 (코트 리뷰: jiwoo01이 쓴 리뷰 1개, yuna95 리뷰는 도움돼요 2)

	private ReviewView review(String viewer, String writer) {
		return reviewService.section("1000123", false, false, viewer).getReviews().stream()
				.filter(v -> v.getWriter().equals(writer.substring(0, 3) + "***")).findFirst().orElseThrow();
	}

	@Test
	void 도움돼요를_누르면_수가_함께_바뀌고_두_번_눌러도_한_번() {
		ReviewView yuna = review("jiwoo01", "yuna95");
		assertThat(yuna.isMine()).isFalse();
		assertThat(yuna.isHelpfulByMe()).isFalse();
		assertThat(yuna.getReviewKey()).hasSize(20).doesNotContain(yuna.getReview().getOrderNo());
		String key = yuna.getReviewKey();

		assertThat(reviewService.setHelpful("jiwoo01", "1000123", key, true)).contains(new HelpfulResult(true, 3));
		assertThat(reviewService.setHelpful("jiwoo01", "1000123", key, true)).contains(new HelpfulResult(true, 3));
		assertThat(review("jiwoo01", "yuna95").isHelpfulByMe()).isTrue();
		assertThat(review("jiwoo01", "yuna95").getReview().getHelpfulCount()).isEqualTo(3);
		// 도움돼요 수만 바꿔서 리뷰 수정일시는 그대로
		assertThat(jdbc.queryForObject("SELECT updated_at = '2026-11-08 20:00:00' OR updated_at < NOW() - INTERVAL 1 MINUTE FROM product_review WHERE order_no = ? AND item_no = 1",
				Boolean.class, yuna.getReview().getOrderNo())).isTrue();

		assertThat(reviewService.setHelpful("jiwoo01", "1000123", key, false)).contains(new HelpfulResult(false, 2));
		assertThat(reviewService.setHelpful("jiwoo01", "1000123", key, false)).contains(new HelpfulResult(false, 2));
		// 기초 데이터에서 이미 누른 회원은 누른 상태로 보임
		assertThat(review("chaewon2", "yuna95").isHelpfulByMe()).isTrue();
	}

	@Test
	void 내가_쓴_리뷰와_없는_리뷰에는_누를_수_없다() {
		ReviewView mine = review("jiwoo01", "jiwoo01");
		assertThat(mine.isMine()).isTrue();
		assertThatThrownBy(() -> reviewService.setHelpful("jiwoo01", "1000123", mine.getReviewKey(), true))
				.isInstanceOf(ReviewHelpfulException.class);
		assertThat(reviewService.setHelpful("jiwoo01", "1000123", "0123456789abcdef0123", true)).isEmpty();
		assertThat(reviewService.setHelpful("jiwoo01", "1000124", mine.getReviewKey(), true)).isEmpty(); // 다른 상품
	}
}
