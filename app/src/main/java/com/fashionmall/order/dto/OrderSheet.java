package com.fashionmall.order.dto;

import java.io.Serializable;
import java.util.List;

/**
 * 주문서 (세션에 둠): 주문서를 열 때 서버가 발급한 주문서 키 + 살 옵션·수량 + 장바구니에서 왔는지.
 * 주문서 키는 주문의 주문서 키(UNIQUE)로 저장되어 같은 주문서로 두 번 주문하지 못한다.
 *
 * @param memberId 회원 아이디, 비회원이면 {@code OrderOwner.GUEST}
 */
public record OrderSheet(String key, String memberId, List<Item> items, boolean fromCart) implements Serializable {

	/** 비회원 주문서를 열어 둔 채 로그인하면 그 회원의 주문서로 */
	public OrderSheet ownedBy(String owner) {
		return new OrderSheet(key, owner, items, fromCart);
	}

	public record Item(String productCode, int optionNo, int quantity) implements Serializable {
		public String key() {
			return productCode + "-" + optionNo;
		}
	}
}
