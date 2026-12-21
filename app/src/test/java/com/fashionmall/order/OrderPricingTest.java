package com.fashionmall.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.fashionmall.benefit.domain.CouponTarget;
import com.fashionmall.benefit.dto.UsableCoupon;
import com.fashionmall.brand.domain.BrandShippingPolicy;
import com.fashionmall.order.service.OrderException;
import com.fashionmall.order.service.OrderPricing;
import com.fashionmall.order.service.OrderPricing.Choice;
import com.fashionmall.order.service.OrderPricing.Line;
import com.fashionmall.order.service.OrderPricing.Result;

/** 주문 금액 계산 (DB 없이): 쿠폰 배분·배송비·포인트 한도·적립 예정 */
class OrderPricingTest {

	static final Line BOOTS = new Line("1000501-1", "tread-lab", "1000501", List.of("SHOES", "BOOTS", "ANKLE_BOOTS"), 239000, 259000, 1);
	static final Line SHIRT = new Line("1000126-1", "atelier-noon", "1000126", List.of("WOMEN_TOP", "TOP", "SHIRT"), 79000, 89000, 1);

	static BrandShippingPolicy policy(String brandId, long base, Long freeMin, long jeju, long remote) {
		BrandShippingPolicy p = new BrandShippingPolicy();
		p.setBrandId(brandId);
		p.setBaseShippingFee(base);
		p.setFreeShippingMinAmount(freeMin);
		p.setJejuExtraFee(jeju);
		p.setRemoteExtraFee(remote);
		return p;
	}

	static final Map<String, BrandShippingPolicy> POLICIES = Map.of("tread-lab", policy("tread-lab", 3000, 300000L, 4000, 6000),
			"atelier-noon", policy("atelier-noon", 3000, 50000L, 3000, 5000));

	static UsableCoupon coupon(int no, String type, String discountType, int value, Long max, long min, String brandId,
			BigDecimal burden) {
		UsableCoupon c = new UsableCoupon();
		c.setMemberCouponNo(no);
		c.setCouponCode("CP" + no);
		c.setCouponName("쿠폰" + no);
		c.setCouponType(type);
		c.setDiscountType(discountType);
		c.setDiscountValue(value);
		c.setMaxDiscountAmount(max);
		c.setMinOrderAmount(min);
		c.setBrandId(brandId);
		c.setBrandBurdenRate(burden);
		c.setExpiresAt(LocalDateTime.of(2027, 1, 1, 0, 0));
		return c;
	}

	/** 가입 쿠폰 3종 (장바구니 10% 최대 1만 원·3만 원 이상 / 상품 5,000원·5만 원 이상 / 배송비 3,000원) */
	static final Map<Integer, UsableCoupon> JOIN = Map.of(
			1, coupon(1, "CART", "RATE", 10, 10000L, 30000, null, BigDecimal.ZERO),
			2, coupon(2, "PRODUCT", "AMOUNT", 5000, null, 50000, null, BigDecimal.ZERO),
			3, coupon(3, "SHIPPING", "AMOUNT", 3000, null, 0, null, BigDecimal.ZERO));

	static Result calc(Map<Integer, UsableCoupon> coupons, Choice choice, String area, int point, int balance, boolean strict) {
		return OrderPricing.calc(new OrderPricing.Input(List.of(BOOTS, SHIRT), POLICIES, area, coupons, choice, point, balance,
				new BigDecimal("0.50")), strict);
	}

	@Test
	void 쿠폰_없이_브랜드별_배송비와_적립_예정() {
		Result r = calc(JOIN, Choice.none(), null, 0, 0, true);
		assertThat(r.productAmount()).isEqualTo(318000);
		assertThat(r.listAmount()).isEqualTo(348000);
		// 트레드 랩 239,000 < 30만 → 3,000원, 아뜰리에 눈 79,000 ≥ 5만 → 무료
		assertThat(r.shippingFee()).isEqualTo(3000);
		assertThat(r.payAmount()).isEqualTo(321000);
		// 0.5%: 1,195 + 395
		assertThat(r.earnPoint()).isEqualTo(1590);
	}

	@Test
	void 제주는_무료_배송이어도_브랜드마다_추가_배송비() {
		Result r = calc(JOIN, Choice.none(), "JEJU", 0, 0, true);
		assertThat(r.shippingFee()).isEqualTo(3000 + 4000 + 3000);
		assertThat(r.brands()).anySatisfy(b -> {
			assertThat(b.brandId()).isEqualTo("atelier-noon");
			assertThat(b.shippingFee()).isEqualTo(3000);
			assertThat(b.extraShippingFee()).isEqualTo(3000);
		});
	}

	@Test
	void 상품_장바구니_배송비_쿠폰과_포인트를_줄마다_나눈다() {
		Result r = calc(JOIN, new Choice(Map.of(BOOTS.key(), 2), 1, 3), null, 3000, 3000, true);
		assertThat(r.couponDiscount()).isEqualTo(5000 + 10000 + 3000);
		var boots = r.lines().get(0);
		var shirt = r.lines().get(1);
		// 장바구니 쿠폰 10,000원을 (234,000 : 79,000)으로 → 7,476 + 2,523, 끝수 1원은 큰 줄(부츠)
		assertThat(boots.discount()).isEqualTo(5000 + 7477 + 3000);
		assertThat(shirt.discount()).isEqualTo(2523);
		// 포인트 3,000을 할인 뒤 금액(223,523 : 76,477)으로 → 2,235 + 764 + 끝수 1
		assertThat(boots.point()).isEqualTo(2236);
		assertThat(shirt.point()).isEqualTo(764);
		assertThat(boots.earnPoint()).isEqualTo(1106);
		assertThat(shirt.earnPoint()).isEqualTo(378);
		assertThat(r.payAmount()).isEqualTo(318000 - 18000 - 3000 + 3000);
		assertThat(r.coupons()).anySatisfy(c -> assertThat(c.shippingBrandId()).isEqualTo("tread-lab"));
	}

	@Test
	void 포인트는_보유와_할인_뒤_상품_금액까지_넘으면_주문서는_줄이고_주문은_거절() {
		Result r = calc(JOIN, Choice.none(), null, 5000, 3000, false);
		assertThat(r.pointMax()).isEqualTo(3000);
		assertThat(r.pointAmount()).isEqualTo(3000);
		assertThatThrownBy(() -> calc(JOIN, Choice.none(), null, 5000, 3000, true)).isInstanceOf(OrderException.class)
				.hasMessageContaining("3,000P");
	}

	@Test
	void 쓸_수_없는_쿠폰은_문장으로_거절() {
		// 최소 주문 금액 미달
		Map<Integer, UsableCoupon> big = Map.of(9, coupon(9, "CART", "AMOUNT", 50000, null, 500000, null, BigDecimal.ZERO));
		assertThatThrownBy(() -> calc(big, new Choice(Map.of(), 9, null), null, 0, 0, true)).hasMessageContaining("500,000원 이상");
		// 같은 쿠폰을 두 줄에
		assertThatThrownBy(() -> calc(JOIN, new Choice(Map.of(BOOTS.key(), 2, SHIRT.key(), 2), null, null), null, 0, 0, true))
				.hasMessageContaining("한 번만");
		// 자리가 다른 쿠폰 (장바구니 쿠폰을 상품 쿠폰 자리에)
		assertThatThrownBy(() -> calc(JOIN, new Choice(Map.of(BOOTS.key(), 1), null, null), null, 0, 0, true))
				.hasMessageContaining("이 자리에");
		// 가진 적 없는 쿠폰
		assertThatThrownBy(() -> calc(JOIN, new Choice(Map.of(), 77, null), null, 0, 0, true)).hasMessageContaining("쓸 수 없는 쿠폰");
	}

	@Test
	void 브랜드_쿠폰과_적용_대상_카테고리_제외() {
		UsableCoupon brand = coupon(5, "PRODUCT", "RATE", 10, 30000L, 0, "atelier-noon", new BigDecimal("100"));
		assertThat(brand.appliesTo("atelier-noon", "1000126", SHIRT.categoryPath())).isTrue();
		assertThat(brand.appliesTo("tread-lab", "1000501", BOOTS.categoryPath())).isFalse();

		UsableCoupon shoes = coupon(6, "CART", "AMOUNT", 1000, null, 0, null, BigDecimal.ZERO);
		CouponTarget include = new CouponTarget();
		include.setTargetNo(1);
		include.setCategoryCode("SHOES");
		include.setIsExcluded("N");
		CouponTarget exclude = new CouponTarget();
		exclude.setTargetNo(2);
		exclude.setProductCode("1000501");
		exclude.setIsExcluded("Y");
		shoes.setTargets(List.of(include, exclude));
		assertThat(shoes.appliesTo("tread-lab", "1000502", List.of("SHOES", "BOOTS", "ANKLE_BOOTS"))).isTrue();
		assertThat(shoes.appliesTo("tread-lab", "1000501", BOOTS.categoryPath())).isFalse(); // 제외가 우선
		assertThat(shoes.appliesTo("atelier-noon", "1000126", SHIRT.categoryPath())).isFalse();

		// 브랜드 부담 100%면 할인 전부 브랜드 부담
		Result r = calc(Map.of(5, brand), new Choice(Map.of(SHIRT.key(), 5), null, null), null, 0, 0, true);
		assertThat(r.coupons().get(0).discount()).isEqualTo(7900);
		assertThat(r.coupons().get(0).brandBurden()).isEqualTo(7900);
	}
}
