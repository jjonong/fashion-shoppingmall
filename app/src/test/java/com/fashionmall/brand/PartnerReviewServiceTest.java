package com.fashionmall.brand;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.brand.dto.PartnerReviewView;
import com.fashionmall.brand.service.PartnerException;
import com.fashionmall.brand.service.PartnerLoginService;
import com.fashionmall.brand.service.PartnerReviewService;
import com.fashionmall.brand.web.PartnerUser;
import com.fashionmall.community.service.ReviewService;

/** 브랜드 관리자 센터 리뷰 관리: 거르기·답글 쓰기/고치기/지우기·맡은 브랜드만 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class PartnerReviewServiceTest {

	static final String COAT = "1000123";

	@Autowired
	PartnerReviewService service;
	@Autowired
	PartnerLoginService loginService;
	@Autowired
	ReviewService reviewService;
	@Autowired
	JdbcTemplate jdbc;

	PartnerUser noon;

	@BeforeEach
	void setUp() {
		noon = login("an_admin");
	}

	private PartnerUser login(String id) {
		loginService.checkPassword(id, "partner1234!", "198.51.100.41", "JUnit");
		return loginService.complete(id, "198.51.100.41", "JUnit").user();
	}

	private PartnerReviewView.Review unanswered() {
		return service.reviews(noon, null, "N", null, COAT, 1).reviews().get(0);
	}

	@Test
	void 거르기와_숫자() {
		PartnerReviewView.Page all = service.reviews(noon, null, null, null, null, 1);
		assertThat(all.total()).isEqualTo(all.summary().count());
		PartnerReviewView.Page no = service.reviews(noon, null, "N", null, null, 1);
		assertThat(no.total()).isEqualTo(all.summary().unanswered());
		assertThat(no.reviews()).allMatch(r -> r.reply() == null);
		assertThat(service.reviews(noon, null, "Y", null, null, 1).total()).isEqualTo(all.total() - no.total());
		assertThat(service.reviews(noon, null, null, 2, null, 1).reviews()).isNotEmpty().allMatch(r -> r.rating() == 2);
		assertThat(service.reviews(noon, null, null, null, "코트", 1).total()).isEqualTo(11);
		assertThat(service.reviews(noon, null, null, null, "%", 1).total()).isZero();
		assertThat(service.reviews(noon, "sora-studio", null, null, null, 1).reviews()).allMatch(r -> r.brandNameEn().equals("SORA STUDIO"));
		// 작성자는 가리고, 체형은 공개한 리뷰만
		assertThat(all.reviews()).allMatch(r -> r.writer().endsWith("***"));
		assertThat(all.reviews()).anyMatch(r -> r.body() == null).anyMatch(r -> r.body() != null);
		assertThat(all.reviews()).anyMatch(r -> !r.imageUrls().isEmpty());
	}

	@Test
	void 답글을_쓰고_고치고_지우면_상품_상세에도_반영된다() {
		PartnerReviewView.Review r = unanswered();
		assertThatThrownBy(() -> service.saveReply(noon, r.orderNo(), r.itemNo(), "  ")).hasMessageContaining("답글을 입력해");
		assertThatThrownBy(() -> service.saveReply(noon, r.orderNo(), r.itemNo(), "가".repeat(1001))).hasMessageContaining("1,000자");
		service.saveReply(noon, r.orderNo(), r.itemNo(), " 감사합니다. ");
		assertThat(shown("감사합니다.")).isEqualTo(1);
		assertThat(service.saveReply(noon, r.orderNo(), r.itemNo(), "고맙습니다.").message()).contains("수정했습니다");
		assertThat(shown("고맙습니다.")).isEqualTo(1);
		assertThat(jdbc.queryForObject("SELECT created_by FROM product_review_reply WHERE order_no = ? AND item_no = ?", String.class, r.orderNo(),
				r.itemNo())).isEqualTo("B:an_admin");
		service.deleteReply(noon, r.orderNo(), r.itemNo());
		assertThat(shown("고맙습니다.")).isZero();
		assertThatThrownBy(() -> service.deleteReply(noon, r.orderNo(), r.itemNo())).hasMessageContaining("이미 삭제된");
	}

	private long shown(String text) {
		return reviewService.section(COAT, false, false, null).getReviews().stream()
				.filter(v -> v.getReply() != null && v.getReply().getReplyContent().equals(text)).count();
	}

	@Test
	void 맡지_않은_브랜드와_게시_중이_아닌_리뷰에는_답할_수_없다() {
		PartnerReviewView.Review r = unanswered();
		for (String other : new String[] { "hb_admin", "ss_admin" }) { // 다른 입점사, 같은 입점사의 다른 브랜드 담당자
			PartnerUser u = login(other);
			assertThatThrownBy(() -> service.saveReply(u, r.orderNo(), r.itemNo(), "x")).isInstanceOf(PartnerException.NotFound.class);
			assertThat(service.reviews(u, "atelier-noon", null, null, COAT, 1).total()).isZero();
		}
		jdbc.update("UPDATE product_review SET status = 'DELETED', deleted_at = NOW() WHERE order_no = ? AND item_no = ?", r.orderNo(), r.itemNo());
		assertThatThrownBy(() -> service.saveReply(noon, r.orderNo(), r.itemNo(), "x")).isInstanceOf(PartnerException.NotFound.class);
	}
}
