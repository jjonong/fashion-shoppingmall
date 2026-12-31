package com.fashionmall.order.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.Map;

/** 취소와 반품의 배송비·쿠폰을 주문 상세별로 나눈다. 같은 줄에 두 번 끝수가 몰려도 그 줄의 환불액을 넘지 않는다. */
public record RefundAllocation(Map<Integer, Long> shippingRefund, Map<Integer, Long> shippingDeduct, Map<Integer, Long> couponDeduct) {

	public static RefundAllocation split(Map<Integer, Long> bases, long refund, long shipping, long coupon) {
		if (bases.isEmpty() || bases.values().stream().anyMatch(v -> v < 0) || refund < 0 || shipping < 0 || coupon < 0) {
			throw new OrderException("환불 금액을 확인해 주세요.");
		}
		Map<Integer, Long> available = new LinkedHashMap<>(bases);
		Map<Integer, Long> sr = allocate(refund, available, false);
		available.replaceAll((no, value) -> Math.addExact(value, sr.get(no)));
		Map<Integer, Long> sd = allocate(shipping, available, true);
		available.replaceAll((no, value) -> value - sd.get(no));
		Map<Integer, Long> cd = allocate(coupon, available, true);
		return new RefundAllocation(sr, sd, cd);
	}

	private static Map<Integer, Long> allocate(long amount, Map<Integer, Long> weights, boolean deduct) {
		long sum = weights.values().stream().reduce(0L, Math::addExact);
		if (deduct && amount > sum) {
			throw new OrderException("이 상품만 취소하면 돌려받을 쿠폰 할인이 환불액보다 많습니다. 함께 산 상품을 모두 취소하거나 고객센터로 문의해 주세요.");
		}
		Map<Integer, Long> out = new LinkedHashMap<>();
		long left = amount;
		for (var e : weights.entrySet()) {
			// 상품 몫이 모두 0원인 경우에도 돌려줄 배송비가 있으면 균등 배분한다.
			long part = sum == 0 ? amount / weights.size() : BigDecimal.valueOf(amount).multiply(BigDecimal.valueOf(e.getValue()))
					.divide(BigDecimal.valueOf(sum), 0, RoundingMode.DOWN).longValueExact();
			out.put(e.getKey(), part);
			left -= part;
		}
		if (left > 0) {
			// 기존처럼 가장 큰 줄부터 끝수를 배분하되, 차감할 여유가 없으면 다음 줄에 넘긴다.
			for (var e : weights.entrySet().stream().sorted(Map.Entry.<Integer, Long>comparingByValue().reversed()).toList()) {
				long part = deduct ? Math.min(left, e.getValue() - out.get(e.getKey())) : left;
				out.merge(e.getKey(), part, Long::sum);
				left -= part;
				if (left == 0) {
					break;
				}
			}
		}
		return out;
	}
}
