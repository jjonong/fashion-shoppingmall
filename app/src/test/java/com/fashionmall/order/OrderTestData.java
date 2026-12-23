package com.fashionmall.order;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.fashionmall.member.dto.JoinRequest;
import com.fashionmall.member.dto.VerifiedEmail;
import com.fashionmall.member.dto.VerifiedIdentity;
import com.fashionmall.order.dto.PayMethodPick;
import com.fashionmall.order.dto.PlaceOrderRequest;
import com.fashionmall.order.service.OrderPricing;

/** 주문 테스트용 값: 새로 가입한 회원(가입 쿠폰 3장 + 축하 포인트 3,000P), 부츠 + 셔츠 */
final class OrderTestData {

	static final String BOOTS = "1000501-1"; // 첼시 앵클부츠 239,000 (트레드 랩: 30만 원 미만 배송비 3,000)
	static final String SHIRT = "1000126-1"; // 코튼 오버핏 셔츠 79,000 (아뜰리에 눈: 5만 원 이상 무료)
	static final PayMethodPick CARD = new PayMethodPick("CARD", null);

	private OrderTestData() {
	}

	static JoinRequest join(String memberId) {
		String email = memberId + "@example.com";
		VerifiedIdentity identity = new VerifiedIdentity("주문해", "010-2222-3333", LocalDate.of(1995, 5, 5), "F", "CI-" + memberId,
				LocalDateTime.of(2026, 12, 21, 9, 0));
		return new JoinRequest(identity, memberId, "order!2026", email, new VerifiedEmail(email, LocalDateTime.of(2026, 12, 21, 9, 1)),
				memberId + "닉", "PC_WEB", Set.of("SERVICE", "PRIVACY", "AGE_14"), false, false, false, false, List.of(),
				"198.51.100.9");
	}

	static PlaceOrderRequest.NewAddress newAddress(String zipcode) {
		return new PlaceOrderRequest.NewAddress("집", "주문해", "010-2222-3333", zipcode, "서울 성동구 왕십리로 50", "101동 1203호", true, false);
	}

	/** 가입 쿠폰 번호: 1 장바구니 10%, 2 상품 5,000원, 3 배송비 3,000원 */
	static OrderPricing.Choice allCoupons() {
		return new OrderPricing.Choice(Map.of(BOOTS, 2), 1, 3);
	}

	static PlaceOrderRequest place(String sheetKey, OrderPricing.Choice coupons, int point) {
		return new PlaceOrderRequest(sheetKey, null, newAddress("04779"), "문 앞에 놓아 주세요", coupons, point, CARD,
				List.of("ORDER_PURCHASE", "ORDER_SELLER_PRIVACY"), null);
	}
}
