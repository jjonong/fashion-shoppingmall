package com.fashionmall.community;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.fashionmall.common.upload.ReviewPhotoStore;
import com.fashionmall.community.dto.ReviewSection;
import com.fashionmall.community.dto.ReviewWriteRequest;
import com.fashionmall.community.dto.ReviewWriteView;
import com.fashionmall.community.service.ReviewNotFoundException;
import com.fashionmall.community.service.ReviewService;
import com.fashionmall.community.service.ReviewWriteService;
import com.fashionmall.order.dto.MyOrderView;
import com.fashionmall.order.service.MyOrderService;

/**
 * 리뷰 쓰기·고치기·지우기. 기초 데이터에서 구매 확정했고 리뷰를 안 쓴 줄:
 * hyunwoo88 20261104000001-1 셔츠(의류, 1000126: 리뷰 1개·별점 합계 3·커요 1), doha90 20261023000001-1 가방
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ReviewWriteServiceTest {

	static final String ME = "hyunwoo88";
	static final String ORDER = "20261104000001";
	static final String TEXT = "어깨선이 자연스럽고 소매 길이도 딱 맞아요. 두께감도 적당합니다.";

	@Autowired
	ReviewWriteService service;
	@Autowired
	ReviewService reviewService;
	@Autowired
	MyOrderService myOrderService;
	@Autowired
	com.fashionmall.benefit.service.PointService pointService;
	@Autowired
	JdbcTemplate jdbc;
	@Value("${fashionmall.upload.dir}")
	String uploadDir;

	static MockMultipartFile png(int w, int h) throws Exception {
		BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = img.createGraphics();
		g.setColor(new Color(180, 160, 120));
		g.fillRect(0, 0, w, h);
		g.dispose();
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ImageIO.write(img, "png", out);
		return new MockMultipartFile("photos", "photo.png", "image/png", out.toByteArray());
	}

	private Map<String, Object> stat(String productCode) {
		return jdbc.queryForMap("SELECT review_count, rating_sum, rating_avg, size_small_count, size_true_count, size_large_count"
				+ " FROM product_stat WHERE product_code = ?", productCode);
	}

	private static ReviewWriteRequest req(int rating, String text, String fit, List<Integer> keep) {
		return new ReviewWriteRequest(ORDER, 1, rating, text, fit, null, true, keep);
	}

	private Path file(String url) {
		return Path.of(uploadDir).toAbsolutePath().resolve("reviews").resolve(url.substring(ReviewPhotoStore.URL_PREFIX.length()));
	}

	@Test
	void 리뷰를_쓰면_체형을_복사하고_상품_집계에_더하고_고치고_지울_수_있다() throws Exception {
		ReviewWriteView.Form f = service.form(ME, ORDER, 1);
		assertThat(f.sizeFits()).extracting(ReviewWriteView.Code::code).containsExactly("SMALL", "TRUE_TO_SIZE", "LARGE");
		assertThat(f.widthFits()).isEmpty(); // 의류는 발볼을 묻지 않음
		assertThat(f.body()).contains("cm");
		assertThat(f.current()).isNull();
		assertThat(f.deadline()).isEqualTo(java.time.LocalDate.of(2026, 11, 7).plusDays(90));

		ReviewWriteView.Saved s = service.write(ME, req(5, TEXT, "TRUE_TO_SIZE", null), List.of(png(2000, 1000)));
		assertThat(s.productCode()).isEqualTo("1000126");
		Map<String, Object> r = jdbc.queryForMap("SELECT * FROM product_review WHERE order_no = ? AND item_no = 1", ORDER);
		Map<String, Object> body = jdbc.queryForMap("SELECT * FROM member_body WHERE member_id = ?", ME);
		assertThat(r.get("height_cm")).isEqualTo(body.get("height_cm"));
		assertThat(r.get("is_photo_review")).isEqualTo("Y");
		assertThat(r.get("content")).isEqualTo(TEXT);
		assertThat(stat("1000126")).containsEntry("review_count", 2).containsEntry("rating_sum", 8).containsEntry("size_true_count", 1)
				.containsEntry("size_large_count", 1);
		assertThat(stat("1000126").get("rating_avg").toString()).isEqualTo("4.0");

		// 사진: 다시 저장한 JPEG, 긴 변 1600
		String url = jdbc.queryForObject("SELECT image_url FROM product_review_image WHERE order_no = ? AND item_no = 1", String.class, ORDER);
		assertThat(url).startsWith(ReviewPhotoStore.URL_PREFIX).endsWith(".jpg");
		BufferedImage saved = ImageIO.read(file(url).toFile());
		assertThat(saved.getWidth()).isEqualTo(1600);
		assertThat(saved.getHeight()).isEqualTo(800);

		// 상품 상세·주문 내역·내 리뷰
		ReviewSection sec = reviewService.section("1000126", true, false, null);
		assertThat(sec.getReviews()).anySatisfy(v -> assertThat(v.getImageUrls()).containsExactly(url));
		MyOrderView.Item item = myOrderService.detail(ME, ORDER).groups().get(0).items().get(0);
		assertThat(item.canReview()).isFalse();
		assertThat(item.hasReview()).isTrue();
		ReviewWriteView.Mine mine = service.mine(ME);
		assertThat(mine.written()).anySatisfy(w -> {
			assertThat(w.item().orderNo()).isEqualTo(ORDER);
			assertThat(w.imageUrls()).containsExactly(url);
			assertThat(w.sizeFitLabel()).isEqualTo("정사이즈");
		});
		assertThat(mine.writable()).noneMatch(w -> w.item().orderNo().equals(ORDER) && w.item().itemNo() == 1);

		// 고치기: 별점 4, 커요, 사진 빼기 → 집계는 차이만큼
		assertThat(service.form(ME, ORDER, 1).current().images()).hasSize(1);
		service.edit(ME, ORDER, 1, req(4, TEXT + " 세탁 후에도 그대로예요.", "LARGE", List.of()), null);
		assertThat(stat("1000126")).containsEntry("review_count", 2).containsEntry("rating_sum", 7).containsEntry("size_true_count", 0)
				.containsEntry("size_large_count", 2);
		assertThat(jdbc.queryForObject("SELECT is_photo_review FROM product_review WHERE order_no = ? AND item_no = 1", String.class, ORDER))
				.isEqualTo("N");
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM product_review_image WHERE order_no = ? AND item_no = 1", Integer.class, ORDER))
				.isZero();

		// 지우기: 집계에서 빼고 다시 쓸 수 없음
		service.delete(ME, ORDER, 1);
		assertThat(stat("1000126")).containsEntry("review_count", 1).containsEntry("rating_sum", 3).containsEntry("size_large_count", 1);
		assertThat(stat("1000126").get("rating_avg").toString()).isEqualTo("3.0");
		assertThatThrownBy(() -> service.form(ME, ORDER, 1)).isInstanceOf(ReviewNotFoundException.class);
		assertThatThrownBy(() -> service.write(ME, req(5, TEXT, "TRUE_TO_SIZE", null), null)).hasMessageContaining("지운 리뷰");
		Files.deleteIfExists(file(url));
	}

	private int balance() {
		return jdbc.queryForObject("SELECT point_balance FROM member_point WHERE member_id = ?", Integer.class, ME);
	}

	@Test
	void 리뷰를_쓰면_포인트와_첫_리뷰_쿠폰을_주고_지우면_포인트만_회수한다() throws Exception {
		int before = balance();
		int orderEarned = jdbc.queryForObject("SELECT SUM(change_point) FROM member_point_history WHERE member_id = ? AND order_no = ? AND change_type = 'EARN_ORDER'",
				Integer.class, ME, ORDER);
		ReviewWriteView.Saved s = service.write(ME, req(5, TEXT, "TRUE_TO_SIZE", null), List.of(png(400, 400)));
		assertThat(s.earnedPoint()).isEqualTo(1000);
		assertThat(s.issuedCoupons()).isEqualTo(1);
		assertThat(balance()).isEqualTo(before + 1000);
		assertThat(jdbc.queryForMap("SELECT remaining_point, item_no FROM member_point_history WHERE member_id = ? AND change_type = 'EARN_REVIEW'", ME))
				.containsEntry("remaining_point", 1000).containsEntry("item_no", 1);
		service.edit(ME, ORDER, 1, req(4, TEXT, "LARGE", List.of()), null); // 고쳐도 더 주거나 빼지 않음
		assertThat(balance()).isEqualTo(before + 1000);

		service.delete(ME, ORDER, 1);
		assertThat(balance()).isEqualTo(before);
		// 같은 주문 상세의 구매 적립은 그대로 남아, 나중에 반품하면 그만큼 회수됨
		assertThat(pointService.cancelEarn(ME, 1_000_000, ORDER, 1, ME, java.time.LocalDateTime.now())).isEqualTo(orderEarned);
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM member_coupon WHERE member_id = ? AND coupon_code = 'CP2026120011'", Integer.class, ME))
				.isEqualTo(1);
	}

	@Test
	void 사진_없는_리뷰는_500P이고_첫_리뷰_쿠폰은_한_번만() {
		jdbc.update("INSERT INTO member_coupon (member_id, member_coupon_no, coupon_code, expires_at, created_by, updated_by, created_at)"
				+ " VALUES (?, 90, 'CP2026120011', '2026-01-31 23:59:59', 'SYSTEM', 'SYSTEM', '2026-01-01 00:00:00')", ME);
		ReviewWriteView.Saved s = service.write(ME, req(5, TEXT, "TRUE_TO_SIZE", null), null);
		assertThat(s.earnedPoint()).isEqualTo(500);
		assertThat(s.issuedCoupons()).isZero();
	}

	@Test
	void 가방은_사이즈를_묻지_않고_보낸_값도_저장하지_않는다() {
		ReviewWriteView.Form f = service.form("doha90", "20261023000001", 1);
		assertThat(f.sizeFits()).isEmpty();
		service.write("doha90", new ReviewWriteRequest("20261023000001", 1, 4, TEXT, "LARGE", "WIDE", false, null), null);
		Map<String, Object> r = jdbc.queryForMap("SELECT * FROM product_review WHERE order_no = '20261023000001' AND item_no = 1");
		assertThat(r.get("size_fit_type")).isNull();
		assertThat(r.get("width_fit_type")).isNull();
		assertThat(r.get("is_body_public")).isEqualTo("N"); // 공개하지 않음을 고름
		assertThat(r.get("is_photo_review")).isEqualTo("N");
	}

	@Test
	void 쓸_수_없는_경우를_막는다() throws Exception {
		assertThatThrownBy(() -> service.write(ME, req(5, "짧아요", "TRUE_TO_SIZE", null), null)).hasMessageContaining("20자");
		assertThatThrownBy(() -> service.write(ME, req(0, TEXT, "TRUE_TO_SIZE", null), null)).hasMessageContaining("별점");
		assertThatThrownBy(() -> service.write(ME, req(5, TEXT, null, null), null)).hasMessageContaining("사이즈");
		assertThatThrownBy(() -> service.form("doha90", ORDER, 1)).isInstanceOf(ReviewNotFoundException.class); // 남의 주문
		List<MultipartFile> six = List.of(png(100, 100), png(100, 100), png(100, 100), png(100, 100), png(100, 100), png(100, 100));
		assertThatThrownBy(() -> service.write(ME, req(5, TEXT, "TRUE_TO_SIZE", null), six)).hasMessageContaining("5장");
		MockMultipartFile text = new MockMultipartFile("photos", "x.jpg", "image/jpeg", "not an image".getBytes());
		assertThatThrownBy(() -> service.write(ME, req(5, TEXT, "TRUE_TO_SIZE", null), List.of(text))).hasMessageContaining("JPG");

		// 배송 완료 후 90일이 지나면
		jdbc.update("UPDATE delivery_shipment SET delivered_at = '2026-08-01 10:00:00' WHERE order_no = ?", ORDER);
		assertThatThrownBy(() -> service.form(ME, ORDER, 1)).hasMessageContaining("90일");
		assertThat(myOrderService.detail(ME, ORDER).groups().get(0).items().get(0).canReview()).isFalse();
		// 구매 확정 전이면
		assertThatThrownBy(() -> service.form(ME, "20261126000001", 1)).isInstanceOf(ReviewNotFoundException.class);
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM product_review WHERE order_no = ?", Integer.class, ORDER)).isZero();
	}
}
