package com.fashionmall.benefit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.benefit.service.BenefitService;
import com.fashionmall.benefit.service.CouponIssueService;
import com.fashionmall.brand.service.BrandLikeService;
import com.fashionmall.member.dto.JoinRequest;
import com.fashionmall.member.dto.VerifiedEmail;
import com.fashionmall.member.dto.VerifiedIdentity;
import com.fashionmall.member.service.MemberJoinService;
import com.fashionmall.product.dto.ProductDetailView;
import com.fashionmall.product.service.ProductLikeService;
import com.fashionmall.product.service.ProductService;
import com.fashionmall.product.service.RestockAlertService;

/** 찜 · 재입고 알림 · 쿠폰 · 포인트: 새로 가입한 회원(가입 쿠폰 3장 + 축하 포인트 3,000P) (테스트 DB, 롤백) */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class BenefitServiceTest {

	static final String ME = "benefit01";
	static final String OUTER_COUPON = "CP2026120004"; // 겨울 아우터 10% (내려받기, 아우터 카테고리)
	static final String BRAND_COUPON = "CP2026120006"; // 아뜰리에 눈 15,000원 (내려받기, 브랜드)
	static final String SOLD_OUT_OPTION_PRODUCT = "1000202"; // 옵션 3 재고 0

	@Autowired
	BenefitService benefitService;
	@Autowired
	CouponIssueService couponService;
	@Autowired
	RestockAlertService restockService;
	@Autowired
	BrandLikeService brandLikeService;
	@Autowired
	ProductLikeService likeService;
	@Autowired
	ProductService productService;
	@Autowired
	MemberJoinService joinService;
	@Autowired
	JdbcTemplate jdbc;

	static JoinRequest join(String memberId) {
		String email = memberId + "@example.com";
		VerifiedIdentity identity = new VerifiedIdentity("혜택해", "010-4444-5555", LocalDate.of(1996, 6, 6), "F", "CI-" + memberId,
				LocalDateTime.of(2026, 12, 22, 9, 0));
		return new JoinRequest(identity, memberId, "benefit!2026", email, new VerifiedEmail(email, LocalDateTime.of(2026, 12, 22, 9, 1)),
				memberId + "닉", "PC_WEB", Set.of("SERVICE", "PRIVACY", "AGE_14"), false, false, false, false, List.of(), "198.51.100.9");
	}

	@BeforeEach
	void 가입() {
		joinService.join(join(ME));
	}

	private int issuedCount(String coupon) {
		return jdbc.queryForObject("SELECT issued_count FROM coupon WHERE coupon_code = ?", Integer.class, coupon);
	}

	@Test
	void 가입한_회원의_쿠폰과_포인트와_받을_수_있는_쿠폰() {
		BenefitService.View v = benefitService.view(ME);
		assertThat(v.coupons()).hasSize(3).allMatch(c -> c.state().equals("USABLE"));
		assertThat(v.offers()).extracting(CouponIssueService.Offer::couponCode).contains(OUTER_COUPON, BRAND_COUPON)
				.doesNotContain("CP2026110002"); // 발급 기간이 끝남
		assertThat(v.offers()).allMatch(o -> o.state().equals("AVAILABLE"));
		assertThat(v.points().balance()).isEqualTo(3000);
		assertThat(v.points().rows()).singleElement().matches(r -> r.changeName().equals("이벤트 적립") && r.remainingPoint() == 3000);
		assertThat(v.points().expiringSoon()).isZero();
		assertThat(v.likes()).isEmpty();
		assertThat(v.alerts()).isEmpty();
	}

	@Test
	void 쿠폰을_내려받으면_회원당_한_장_선착순_등급을_지킨다() {
		int before = issuedCount(OUTER_COUPON);
		assertThat(couponService.download(ME, OUTER_COUPON).state()).isEqualTo("DOWNLOADED");
		assertThat(issuedCount(OUTER_COUPON)).isEqualTo(before + 1);
		LocalDateTime expires = jdbc.queryForObject("SELECT expires_at FROM member_coupon WHERE member_id = ? AND coupon_code = ?",
				LocalDateTime.class, ME, OUTER_COUPON);
		assertThat(expires.toLocalTime().toString()).isEqualTo("23:59:59"); // 받은 날 + 14일 끝
		assertThatThrownBy(() -> couponService.download(ME, OUTER_COUPON)).hasMessage("이미 받은 쿠폰입니다.");
		assertThat(benefitService.view(ME).offers()).filteredOn(o -> o.couponCode().equals(OUTER_COUPON))
				.singleElement().matches(o -> o.state().equals("DOWNLOADED"));
		assertThat(benefitService.view(ME).coupons()).hasSize(4);

		assertThatThrownBy(() -> couponService.download(ME, "CP2026120001")).hasMessage("받을 수 없는 쿠폰입니다."); // 가입 자동 쿠폰
		assertThatThrownBy(() -> couponService.download(ME, "CP2026110002")).hasMessage("발급이 끝난 쿠폰입니다.");

		jdbc.update("UPDATE coupon SET issue_limit_count = issued_count WHERE coupon_code = ?", BRAND_COUPON);
		assertThat(benefitService.view(ME).offers()).filteredOn(o -> o.couponCode().equals(BRAND_COUPON))
				.singleElement().matches(o -> o.state().equals("SOLD_OUT"));
		assertThatThrownBy(() -> couponService.download(ME, BRAND_COUPON)).hasMessage("준비한 수량이 모두 나간 쿠폰입니다.");

		jdbc.update("UPDATE coupon SET grade_code = 'BLACK' WHERE coupon_code = 'CP2026120005'");
		assertThat(benefitService.view(ME).offers()).filteredOn(o -> o.couponCode().equals("CP2026120005"))
				.singleElement().matches(o -> o.state().equals("GRADE"));
		assertThatThrownBy(() -> couponService.download(ME, "CP2026120005")).hasMessageContaining("BLACK 등급");
	}

	@Test
	void 쿠폰_번호는_대소문자를_무시하고_한_번만() {
		assertThatThrownBy(() -> couponService.register(ME, "  ")).hasMessage("쿠폰 번호를 입력해 주세요.");
		assertThatThrownBy(() -> couponService.register(ME, "NOPE2026")).hasMessage("쿠폰 번호를 다시 확인해 주세요.");
		assertThat(couponService.register(ME, " hmallwinter ").couponName()).isEqualTo("쿠폰 번호 겨울 7% 할인");
		assertThatThrownBy(() -> couponService.register(ME, "HMALLWINTER")).hasMessage("이미 받은 쿠폰입니다.");
		assertThat(benefitService.view(ME).coupons()).anyMatch(c -> c.discountText().equals("7% (최대 10,000원)"));
	}

	@Test
	void 상품_상세에는_그_상품에_쓸_수_있는_쿠폰만() {
		ProductDetailView coat = productService.detail("1000123", false, false, ME).orElseThrow();
		assertThat(coat.getCoupons()).extracting(CouponIssueService.Offer::couponCode).contains(OUTER_COUPON, BRAND_COUPON, "CP2026120005");
		ProductDetailView boots = productService.detail("1000501", false, false, null).orElseThrow();
		assertThat(boots.getCoupons()).extracting(CouponIssueService.Offer::couponCode).doesNotContain(OUTER_COUPON, BRAND_COUPON)
				.contains("CP2026120005");
	}

	@Test
	void 재입고_알림은_품절_옵션에만_신청하고_재고가_생기면_한_번_보낸다() {
		assertThatThrownBy(() -> restockService.set(ME, SOLD_OUT_OPTION_PRODUCT, 1, true)).hasMessageContaining("재고가 있는 옵션");
		assertThat(restockService.set(ME, SOLD_OUT_OPTION_PRODUCT, 3, true)).isTrue();
		assertThat(restockService.set(ME, SOLD_OUT_OPTION_PRODUCT, 3, true)).isTrue(); // 두 번 눌러도 한 행
		assertThat(restockService.alertedOptions(ME, SOLD_OUT_OPTION_PRODUCT)).containsExactly(3);
		assertThat(productService.detail(SOLD_OUT_OPTION_PRODUCT, false, false, ME).orElseThrow().getAlertedOptions()).containsExactly(3);

		jdbc.update("UPDATE product_option_stock SET stock_qty = 5 WHERE product_code = ? AND option_no = 3", SOLD_OUT_OPTION_PRODUCT);
		assertThat(restockService.notifyRestocked()).isEqualTo(3); // 기초 데이터 대기 신청 2건 + 내 신청
		assertThat(restockService.notifyRestocked()).isZero();
		BenefitService.Alert a = benefitService.view(ME).alerts().get(0);
		assertThat(a.row().notifiedAt()).isNotNull();
		assertThat(a.row().sizeLabel()).isNotBlank();
		assertThat(restockService.alertedOptions(ME, SOLD_OUT_OPTION_PRODUCT)).isEmpty();

		jdbc.update("UPDATE product_option_stock SET stock_qty = 0 WHERE product_code = ? AND option_no = 3", SOLD_OUT_OPTION_PRODUCT);
		restockService.set(ME, SOLD_OUT_OPTION_PRODUCT, 3, true); // 다시 신청: 대기 중으로
		assertThat(benefitService.view(ME).alerts().get(0).row().notifiedAt()).isNull();
		restockService.set(ME, SOLD_OUT_OPTION_PRODUCT, 3, false);
		assertThat(benefitService.view(ME).alerts()).isEmpty();

		jdbc.update("UPDATE product_option SET status = 'PAUSED' WHERE product_code = ? AND option_no = 3", SOLD_OUT_OPTION_PRODUCT);
		assertThatThrownBy(() -> restockService.set(ME, SOLD_OUT_OPTION_PRODUCT, 3, true)).hasMessageContaining("판매를 멈춘");
	}

	@Test
	void 브랜드_찜은_찜_수를_맞추고_운영하지_않는_브랜드는_찜할_수_없다() {
		int before = jdbc.queryForObject("SELECT like_count FROM brand WHERE brand_id = 'atelier-noon'", Integer.class);
		LocalDateTime updatedAt = jdbc.queryForObject("SELECT updated_at FROM brand WHERE brand_id = 'atelier-noon'", LocalDateTime.class);
		assertThat(brandLikeService.setLike(ME, "atelier-noon", true).likeCount()).isEqualTo(before + 1);
		assertThat(brandLikeService.setLike(ME, "atelier-noon", true).likeCount()).isEqualTo(before + 1);
		assertThat(jdbc.queryForObject("SELECT updated_at FROM brand WHERE brand_id = 'atelier-noon'", LocalDateTime.class)).isEqualTo(updatedAt);
		assertThat(benefitService.view(ME).brands()).singleElement().matches(b -> b.brandNameEn().equals("ATELIER NOON") && b.productCount() > 0);
		assertThat(brandLikeService.setLike(ME, "atelier-noon", false).likeCount()).isEqualTo(before);
		assertThat(brandLikeService.setLike(ME, "atelier-noon", false).likeCount()).isEqualTo(before);

		jdbc.update("UPDATE brand SET status = 'PAUSED' WHERE brand_id = 'tread-lab'");
		assertThatThrownBy(() -> brandLikeService.setLike(ME, "tread-lab", true)).hasMessageContaining("운영하지 않는");
		assertThatThrownBy(() -> brandLikeService.setLike(ME, "no-brand", true)).hasMessageContaining("없는 브랜드");
	}

	@Test
	void 찜한_상품은_가격_인하와_판매_상태를_보여_주고_판매_중지가_되어도_해제할_수_있다() {
		likeService.setLike(ME, "1000123", true);
		likeService.setLike(ME, "1000124", true);
		jdbc.update("UPDATE product SET sale_price = sale_price - 10000 WHERE product_code = '1000123'");
		jdbc.update("UPDATE product SET status = 'PAUSED' WHERE product_code = '1000124'");
		var likes = benefitService.view(ME).likes();
		assertThat(likes).hasSize(2);
		assertThat(likes).filteredOn(l -> l.getProductCode().equals("1000123")).singleElement()
				.matches(l -> l.getPriceDrop() == 10000 && l.getSaleState().equals("ON_SALE") && l.isLiked() && l.getImageUrl() != null);
		assertThat(likes).filteredOn(l -> l.getProductCode().equals("1000124")).singleElement().matches(l -> l.getSaleState().equals("HIDDEN"));

		int count = jdbc.queryForObject("SELECT like_count FROM product_stat WHERE product_code = '1000124'", Integer.class);
		assertThat(likeService.setLike(ME, "1000124", false)).hasValueSatisfying(r -> assertThat(r.likeCount()).isEqualTo(count - 1));
		assertThat(likeService.setLike(ME, "1000124", true)).isEmpty(); // 보이지 않는 상품은 찜 불가
	}
}
