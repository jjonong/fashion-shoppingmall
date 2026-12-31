package com.fashionmall.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigInteger;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.fashionmall.order.dto.CancelRows.AllocRow;
import com.fashionmall.order.dto.CancelRows.ItemRow;
import com.fashionmall.order.service.OrderCancelRequestService;
import com.fashionmall.order.service.OrderException;
import com.fashionmall.order.service.RefundAllocation;
import com.fashionmall.order.service.RefundDiscounts;

class RefundAllocationTest {

	@Test
	void 수량_열_개까지_모든_누적_몫이_원_미만_버림과_같고_끝수가_남지_않는다() {
		for (long total : new long[] { 0, 1, 7, 1_001, 10_000, 99_999, Long.MAX_VALUE }) {
			for (int qty = 1; qty <= 10; qty++) {
				long prev = 0;
				for (int n = 1; n <= qty; n++) {
					long current = OrderCancelRequestService.share(total, n, qty);
					long expected = BigInteger.valueOf(total).multiply(BigInteger.valueOf(n)).divide(BigInteger.valueOf(qty)).longValueExact();
					assertThat(current).isEqualTo(expected).isGreaterThanOrEqualTo(prev);
					prev = current;
				}
				assertThat(prev).isEqualTo(total);
			}
		}
	}

	@Test
	void 배송비와_쿠폰을_함께_차감해도_어느_상품도_음수가_되지_않는다() {
		Map<Integer, Long> bases = Map.of(1, 1L, 2, 1L, 3, 1L, 4, 0L);
		for (int shipping = 0; shipping <= 3; shipping++) {
			for (int coupon = 0; coupon <= 3 - shipping; coupon++) {
				RefundAllocation split = RefundAllocation.split(bases, 0, shipping, coupon);
				assertThat(split.shippingDeduct().values().stream().mapToLong(Long::longValue).sum()).isEqualTo(shipping);
				assertThat(split.couponDeduct().values().stream().mapToLong(Long::longValue).sum()).isEqualTo(coupon);
				bases.forEach((no, base) -> assertThat(base - split.shippingDeduct().get(no) - split.couponDeduct().get(no)).isNotNegative());
			}
		}
		assertThatThrownBy(() -> RefundAllocation.split(bases, 0, 2, 2)).isInstanceOf(OrderException.class);
	}

	@Test
	void 같은_회차의_쿠폰_두_장과_남은_여러_상품에_실제_회수액을_한_번만_적용한다() {
		ItemRow first = new ItemRow();
		first.setQuantity(3);
		ItemRow second = new ItemRow();
		second.setQuantity(1);
		// 회수 때 1번 상품은 2개 남음. 첫 쿠폰의 2,000원 전액과 두 번째 쿠폰의 6,000원 중 1,000원만 회수.
		RefundDiscounts discounts = new RefundDiscounts(List.of(
				new AllocRow(1, 1, 3_000, 2, 1, 3_000),
				new AllocRow(1, 2, 3_000, 2, 1, 3_000),
				new AllocRow(2, 2, 4_000, 2, 0, 3_000)), Set.of(), Map.of(1, first, 2, second));
		assertThat(discounts.forQuantity(1, 1, 1)).isEqualTo(833);
		assertThat(discounts.forQuantity(1, 2, 1)).isEqualTo(834);
		assertThat(discounts.forQuantity(1, 1, 2) + discounts.forQuantity(2, 0, 1)).isEqualTo(5_000);
	}

	@Test
	void 큰_금액도_곱셈이_넘치지_않고_상품_몫이_없어도_배송비는_돌려준다() {
		var split = RefundAllocation.split(Map.of(1, 4_000_000_000L, 2, 2_000_000_000L), 0, 3_000_000_000L, 0);
		assertThat(split.shippingDeduct()).containsEntry(1, 2_000_000_000L).containsEntry(2, 1_000_000_000L);
		var onlyShipping = RefundAllocation.split(Map.of(1, 0L, 2, 0L), 3_001, 0, 0);
		assertThat(onlyShipping.shippingRefund().values()).containsExactlyInAnyOrder(1_500L, 1_501L);
	}
}
