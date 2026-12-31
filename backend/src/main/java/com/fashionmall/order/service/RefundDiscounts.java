package com.fashionmall.order.service;

import static com.fashionmall.order.service.OrderCancelRequestService.share;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import com.fashionmall.order.dto.CancelRows.AllocRow;
import com.fashionmall.order.dto.CancelRows.ItemRow;

/** 취소·반품 시 상품별로 아직 결제하지 않은 할인 몫을 계산한다. 쿠폰을 돌려줘도 회수 한도 때문에 할인이 남을 수 있다. */
public final class RefundDiscounts {
	private record Part(int start, int qty, long amount) {
		long portion(int prev, int count) {
			return share(amount, prev + count - start, qty) - share(amount, prev - start, qty);
		}
	}

	private final Map<Integer, List<Part>> byItem = new HashMap<>();

	public RefundDiscounts(List<AllocRow> rows, Set<Integer> open, Map<Integer, ItemRow> items) {
		Map<Integer, List<AllocRow>> recovered = new TreeMap<>();
		for (AllocRow row : rows) {
			if (open.contains(row.useNo())) {
				add(row.itemNo(), 0, items.get(row.itemNo()).getQuantity(), row.discountAmount());
			} else if (row.cancelPaymentNo() != null) {
				recovered.computeIfAbsent(row.useNo(), key -> new ArrayList<>()).add(row);
			}
		}

		// 한 환불에서 여러 쿠폰을 회수했다면 당시와 같은 사용 번호 순으로 실차감액을 한 번씩만 배정한다.
		Map<Integer, Long> leftByPayment = new HashMap<>();
		for (List<AllocRow> coupon : recovered.values()) {
			AllocRow first = coupon.get(0);
			long left = leftByPayment.getOrDefault(first.cancelPaymentNo(), first.recoveredTotal());
			Map<Integer, Long> weights = new LinkedHashMap<>();
			for (AllocRow row : coupon) {
				int qty = items.get(row.itemNo()).getQuantity();
				weights.put(row.itemNo(), row.discountAmount() - share(row.discountAmount(), row.qtyAtRecovery(), qty));
			}
			long remaining = weights.values().stream().mapToLong(Long::longValue).sum();
			long paid = Math.min(left, remaining);
			leftByPayment.put(first.cancelPaymentNo(), left - paid);
			if (paid == remaining) {
				continue;
			}
			// 실제 회수액만 제외하고 나머지 할인은 회수 시점에 남아 있던 상품과 수량에 나눈다.
			Map<Integer, Long> applied = RefundAllocation.split(weights, 0, 0, paid).couponDeduct();
			for (AllocRow row : coupon) {
				int no = row.itemNo();
				add(no, row.qtyAtRecovery(), items.get(no).getQuantity() - row.qtyAtRecovery(), weights.get(no) - applied.get(no));
			}
		}
	}

	private void add(int no, int start, int qty, long amount) {
		if (amount > 0) {
			byItem.computeIfAbsent(no, key -> new ArrayList<>()).add(new Part(start, qty, amount));
		}
	}

	public long forQuantity(int no, int prev, int count) {
		return byItem.getOrDefault(no, List.of()).stream().mapToLong(p -> p.portion(prev, count)).sum();
	}
}
