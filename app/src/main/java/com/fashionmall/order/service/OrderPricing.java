package com.fashionmall.order.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.fashionmall.benefit.dto.UsableCoupon;
import com.fashionmall.brand.domain.BrandShippingPolicy;

/**
 * 주문 금액 계산 (주문서 화면과 주문 생성이 같이 씀, DB를 읽지 않는 순수 계산).
 * <ol>
 * <li>상품 금액 = (판매가 + 추가 금액) × 수량, 브랜드 배송비 = 기본 배송비(무료 배송 기준 이상이면 0) + 제주·도서산간 추가(무료여도 부과)
 * <li>상품 쿠폰: 상품 한 줄에 1장, 그 줄 금액 기준(최소 주문 금액도 그 줄 금액)
 * <li>장바구니 쿠폰: 주문에 1장, 적용 대상 줄의 (줄 금액 − 상품 쿠폰 할인) 합계 기준, 그 비율로 줄마다 배분
 * <li>배송비 쿠폰: 주문에 1장, 쓸 수 있는 브랜드 중 배송비가 가장 큰 브랜드의 배송비에, 그 브랜드 줄에 금액 비율로 배분
 * <li>포인트: 보유 포인트, 쿠폰 할인 뒤 상품 금액, 결제 금액이 {@value #MIN_PAY_AMOUNT}원 남는 금액 중 가장 작은 값까지. 줄마다 금액 비율로 배분
 * <li>적립 예정 포인트 = 줄마다 (줄 금액 − 할인 − 포인트) × 등급 적립률, 원 미만 버림
 * </ol>
 * 배분의 원 단위 끝수는 금액이 가장 큰 줄에. 브랜드 부담 금액 = 할인 × 쿠폰의 브랜드 부담 비율(원 미만 버림), 같은 비율로 줄마다.
 */
public final class OrderPricing {

	/** 결제 금액 최소(토스페이먼츠 카드 최소 결제 금액). 0원 결제 규칙은 나중 */
	public static final long MIN_PAY_AMOUNT = 100;

	private OrderPricing() {
	}

	/** 주문할 한 줄 (옵션 하나) */
	public record Line(String key, String brandId, String productCode, List<String> categoryPath, long unitPrice,
			long listUnitPrice, int quantity) {
		long amount() {
			return unitPrice * quantity;
		}
	}

	/** 고른 쿠폰: 상품 쿠폰(줄 키 → 회원 쿠폰 번호), 장바구니 쿠폰, 배송비 쿠폰 (없으면 null) */
	public record Choice(Map<String, Integer> product, Integer cart, Integer shipping) {
		public static Choice none() {
			return new Choice(Map.of(), null, null);
		}
	}

	public record Input(List<Line> lines, Map<String, BrandShippingPolicy> policies, String extraAreaType,
			Map<Integer, UsableCoupon> coupons, Choice choice, int point, int pointBalance, BigDecimal pointRate) {
	}

	public record PricedLine(String key, long amount, long listAmount, long discount, long point, int earnPoint) {
	}

	public record PricedBrand(String brandId, long productAmount, long shippingFee, long extraShippingFee,
			long freeShippingLeft) {
	}

	/** 쓴 쿠폰 한 장과 줄마다 배분 (줄 키 → 할인, 줄 키 → 브랜드 부담) */
	public record PricedCoupon(int memberCouponNo, String couponType, String couponName, long discount, long brandBurden,
			String shippingBrandId, Map<String, Long> allocation, Map<String, Long> burdenAllocation) {
	}

	public record Result(List<PricedLine> lines, List<PricedBrand> brands, List<PricedCoupon> coupons, long listAmount,
			long productAmount, long couponDiscount, long pointAmount, int pointMax, long shippingFee, long payAmount,
			long earnPoint) {
	}

	/**
	 * @param strict true면 고른 포인트가 한도를 넘으면 예외(주문 생성), false면 한도로 줄임(주문서 화면)
	 * @throws OrderException 고른 쿠폰을 쓸 수 없을 때
	 */
	public static Result calc(Input in, boolean strict) {
		Map<String, Line> lines = new LinkedHashMap<>();
		for (Line l : in.lines()) {
			lines.put(l.key(), l);
		}

		// 1. 브랜드별 상품 금액·배송비
		Map<String, Long> brandAmount = new LinkedHashMap<>();
		for (Line l : lines.values()) {
			brandAmount.merge(l.brandId(), l.amount(), Long::sum);
		}
		List<PricedBrand> brands = new ArrayList<>();
		Map<String, Long> brandShipping = new LinkedHashMap<>();
		for (var e : brandAmount.entrySet()) {
			BrandShippingPolicy p = in.policies().get(e.getKey());
			long base = ShippingFees.baseFee(p, e.getValue());
			long extra = extraFee(p, in.extraAreaType());
			brands.add(new PricedBrand(e.getKey(), e.getValue(), base + extra, extra, ShippingFees.freeShippingLeft(p, e.getValue())));
			brandShipping.put(e.getKey(), base + extra);
		}

		Map<String, Long> discount = new LinkedHashMap<>();
		lines.keySet().forEach(k -> discount.put(k, 0L));
		List<PricedCoupon> used = new ArrayList<>();
		Set<Integer> usedNos = new HashSet<>();
		Choice choice = in.choice() == null ? Choice.none() : in.choice();

		// 2. 상품 쿠폰
		Map<String, Long> productDiscount = new LinkedHashMap<>();
		for (var e : (choice.product() == null ? Map.<String, Integer>of() : choice.product()).entrySet()) {
			if (e.getValue() == null) {
				continue;
			}
			Line l = lines.get(e.getKey());
			UsableCoupon c = coupon(in, e.getValue(), UsableCoupon.PRODUCT, usedNos);
			if (l == null) {
				throw new OrderException("주문서에 없는 상품에 쿠폰을 쓸 수 없습니다.");
			}
			if (!c.appliesTo(l.brandId(), l.productCode(), l.categoryPath())) {
				throw new OrderException(c.getCouponName() + "은(는) 이 상품에 쓸 수 없습니다.");
			}
			if (l.amount() < c.getMinOrderAmount()) {
				throw new OrderException(String.format("%s은(는) 상품 금액 %,d원 이상일 때 쓸 수 있습니다.", c.getCouponName(), c.getMinOrderAmount()));
			}
			long d = c.discountOf(l.amount());
			productDiscount.put(l.key(), d);
			used.add(priced(c, d, null, Map.of(l.key(), d)));
		}
		productDiscount.forEach((k, d) -> discount.merge(k, d, Long::sum));

		// 3. 장바구니 쿠폰
		if (choice.cart() != null) {
			UsableCoupon c = coupon(in, choice.cart(), UsableCoupon.CART, usedNos);
			Map<String, Long> weights = new LinkedHashMap<>();
			for (Line l : lines.values()) {
				if (c.appliesTo(l.brandId(), l.productCode(), l.categoryPath())) {
					weights.put(l.key(), l.amount() - productDiscount.getOrDefault(l.key(), 0L));
				}
			}
			long base = weights.values().stream().mapToLong(Long::longValue).sum();
			if (weights.isEmpty() || base <= 0) {
				throw new OrderException(c.getCouponName() + "을(를) 쓸 수 있는 상품이 없습니다.");
			}
			if (base < c.getMinOrderAmount()) {
				throw new OrderException(String.format("%s은(는) 적용 상품 금액이 %,d원 이상일 때 쓸 수 있습니다.", c.getCouponName(), c.getMinOrderAmount()));
			}
			long d = c.discountOf(base);
			Map<String, Long> alloc = allocate(d, weights);
			alloc.forEach((k, v) -> discount.merge(k, v, Long::sum));
			used.add(priced(c, d, null, alloc));
		}

		// 4. 배송비 쿠폰: 쓸 수 있는 브랜드 중 배송비가 가장 큰 브랜드
		if (choice.shipping() != null) {
			UsableCoupon c = coupon(in, choice.shipping(), UsableCoupon.SHIPPING, usedNos);
			String best = null;
			for (var e : brandShipping.entrySet()) {
				String b = e.getKey();
				boolean applies = lines.values().stream()
						.anyMatch(l -> l.brandId().equals(b) && c.appliesTo(l.brandId(), l.productCode(), l.categoryPath()));
				if (applies && e.getValue() > 0 && brandAmount.get(b) >= c.getMinOrderAmount()
						&& (best == null || e.getValue() > brandShipping.get(best))) {
					best = b;
				}
			}
			if (best == null) {
				throw new OrderException(c.getCouponName() + "을(를) 쓸 수 있는 배송비가 없습니다.");
			}
			long d = c.discountOf(brandShipping.get(best));
			String brand = best;
			Map<String, Long> weights = new LinkedHashMap<>();
			lines.values().stream().filter(l -> l.brandId().equals(brand)).forEach(l -> weights.put(l.key(), l.amount()));
			Map<String, Long> alloc = allocate(d, weights);
			alloc.forEach((k, v) -> discount.merge(k, v, Long::sum));
			used.add(priced(c, d, brand, alloc));
		}

		// 5. 합계와 포인트
		long productAmount = brandAmount.values().stream().mapToLong(Long::longValue).sum();
		long listAmount = lines.values().stream().mapToLong(l -> l.listUnitPrice() * l.quantity()).sum();
		long shippingFee = brandShipping.values().stream().mapToLong(Long::longValue).sum();
		long couponDiscount = used.stream().mapToLong(PricedCoupon::discount).sum();
		long payBeforePoint = productAmount - couponDiscount + shippingFee;
		if (payBeforePoint < MIN_PAY_AMOUNT) {
			throw new OrderException(String.format("결제 금액이 %,d원 이상이어야 합니다. 쿠폰을 다시 골라 주세요.", MIN_PAY_AMOUNT));
		}
		Map<String, Long> net = new LinkedHashMap<>();
		for (Line l : lines.values()) {
			net.put(l.key(), Math.max(0, l.amount() - discount.get(l.key())));
		}
		long netSum = net.values().stream().mapToLong(Long::longValue).sum();
		int pointMax = (int) Math.max(0, Math.min(in.pointBalance(), Math.min(netSum, payBeforePoint - MIN_PAY_AMOUNT)));
		int point = Math.max(0, in.point());
		if (point > pointMax) {
			if (strict) {
				throw new OrderException(String.format("포인트는 %,dP까지 쓸 수 있습니다.", pointMax));
			}
			point = pointMax;
		}
		Map<String, Long> pointAlloc = point == 0 ? Map.of() : allocate(point, net);

		// 6. 줄마다 결과 + 적립 예정 포인트
		List<PricedLine> priced = new ArrayList<>();
		long earn = 0;
		BigDecimal rate = in.pointRate() == null ? BigDecimal.ZERO : in.pointRate();
		for (Line l : lines.values()) {
			long d = discount.get(l.key());
			long p = pointAlloc.getOrDefault(l.key(), 0L);
			long basis = Math.max(0, l.amount() - d - p);
			int e = BigDecimal.valueOf(basis).multiply(rate).divide(BigDecimal.valueOf(100), 0, RoundingMode.DOWN).intValue();
			earn += e;
			priced.add(new PricedLine(l.key(), l.amount(), l.listUnitPrice() * l.quantity(), d, p, e));
		}
		return new Result(priced, brands, used, listAmount, productAmount, couponDiscount, point, pointMax, shippingFee,
				payBeforePoint - point, earn);
	}

	/** 제주·도서산간 추가 배송비 (브랜드 정책에 따라, 우편번호가 목록에 없으면 0) */
	static long extraFee(BrandShippingPolicy p, String areaType) {
		if (p == null || areaType == null) {
			return 0;
		}
		return switch (areaType) {
		case "JEJU" -> p.getJejuExtraFee();
		case "REMOTE" -> p.getRemoteExtraFee();
		default -> 0;
		};
	}

	private static UsableCoupon coupon(Input in, int memberCouponNo, String type, Set<Integer> usedNos) {
		UsableCoupon c = in.coupons().get(memberCouponNo);
		if (c == null) {
			throw new OrderException("쓸 수 없는 쿠폰입니다(이미 썼거나 기한이 지났습니다). 쿠폰을 다시 골라 주세요.");
		}
		if (!type.equals(c.getCouponType())) {
			throw new OrderException(c.getCouponName() + "은(는) 이 자리에 쓸 수 없는 쿠폰입니다.");
		}
		if (!usedNos.add(memberCouponNo)) {
			throw new OrderException(c.getCouponName() + "은(는) 한 번만 쓸 수 있습니다.");
		}
		return c;
	}

	private static PricedCoupon priced(UsableCoupon c, long d, String shippingBrandId, Map<String, Long> alloc) {
		BigDecimal rate = c.getBrandBurdenRate() == null ? BigDecimal.ZERO : c.getBrandBurdenRate();
		long burden = BigDecimal.valueOf(d).multiply(rate).divide(BigDecimal.valueOf(100), 0, RoundingMode.DOWN).longValue();
		Map<String, Long> burdenAlloc = burden == 0 ? Map.of() : allocate(burden, alloc);
		return new PricedCoupon(c.getMemberCouponNo(), c.getCouponType(), c.getCouponName(), d, burden, shippingBrandId,
				alloc, burdenAlloc);
	}

	/** 금액을 가중치 비율로 나눔: 원 미만 버림, 끝수는 가중치가 가장 큰 줄(같으면 앞 줄)에. 가중치 0인 줄은 받지 않음 */
	static Map<String, Long> allocate(long total, Map<String, Long> weights) {
		Map<String, Long> out = new LinkedHashMap<>();
		long sum = weights.values().stream().mapToLong(Long::longValue).sum();
		if (total == 0 || sum <= 0) {
			return out;
		}
		String biggest = null;
		long given = 0;
		for (var e : weights.entrySet()) {
			if (e.getValue() <= 0) {
				continue;
			}
			long part = BigDecimal.valueOf(total).multiply(BigDecimal.valueOf(e.getValue()))
					.divide(BigDecimal.valueOf(sum), 0, RoundingMode.DOWN).longValue();
			out.put(e.getKey(), part);
			given += part;
			if (biggest == null || e.getValue() > weights.get(biggest)) {
				biggest = e.getKey();
			}
		}
		out.merge(biggest, total - given, Long::sum);
		out.values().removeIf(v -> v == 0);
		return out;
	}
}
