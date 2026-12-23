package com.fashionmall.order.service;

import com.fashionmall.order.domain.Orders;

/**
 * 주문한 사람: 회원 아이디 또는 비회원({@value #GUEST}). 주문 서비스들이 받는 {@code memberId}에 비회원이면 이 값을 넘긴다
 * (등록자·수정자에도 그대로 남음). 회원 아이디는 영문 소문자로 시작해 자바에서는 겹치지 않지만, DB는 대소문자를 구분하지 않아
 * 아이디가 guest인 회원이 있을 수 있으므로 <b>회원 표를 이 값으로 조회하지 않는다</b>.
 * <p>
 * 비회원 주문을 볼 수 있는지(주문 비밀번호를 맞혔는지, 이 브라우저에서 주문했는지)는 웹 계층의 {@code OrderAccess}가 먼저 확인한다.
 */
public final class OrderOwner {

	public static final String GUEST = "GUEST";

	private OrderOwner() {
	}

	public static boolean isGuest(String owner) {
		return GUEST.equals(owner);
	}

	/** 이 주문의 주인인지: 회원은 본인 주문, 비회원은 비회원 주문 */
	public static boolean owns(String owner, Orders o) {
		if (o == null || owner == null) {
			return false;
		}
		return isGuest(owner) ? o.getMemberId() == null : owner.equals(o.getMemberId());
	}
}
