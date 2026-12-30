package com.fashionmall.order.web;

import java.util.HashSet;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import com.fashionmall.common.web.ApiError;
import com.fashionmall.member.web.LoginMember;
import com.fashionmall.order.service.OrderOwner;

import jakarta.servlet.http.HttpSession;

/**
 * 이 세션이 주문을 볼 수 있는지. 회원은 로그인 회원, 비회원은 이 브라우저에서 주문했거나 주문 번호 + 비밀번호로 조회에 성공한 주문만
 * (세션에 주문 번호를 둠). 비회원 주문은 서비스가 회원 번호가 없는 주문인지 한 번 더 확인한다.
 */
public final class OrderAccess {

	static final String SESSION_ORDERS = "guestOrders";

	private OrderAccess() {
	}

	@SuppressWarnings("unchecked")
	static boolean isOpened(HttpSession session, String orderNo) {
		Set<String> orders = (Set<String>) session.getAttribute(SESSION_ORDERS);
		return orderNo != null && orders != null && orders.contains(orderNo);
	}

	@SuppressWarnings("unchecked")
	static void open(HttpSession session, String orderNo) {
		Set<String> orders = (Set<String>) session.getAttribute(SESSION_ORDERS);
		HashSet<String> next = orders == null ? new HashSet<>() : new HashSet<>(orders);
		next.add(orderNo);
		session.setAttribute(SESSION_ORDERS, next);
	}

	/** 주문 서비스에 넘길 주인: 이 세션에 열린 비회원 주문이면 GUEST, 아니면 로그인 회원 아이디, 둘 다 아니면 null(401) */
	public static String owner(HttpSession session, LoginMember login, String orderNo) {
		if (isOpened(session, orderNo)) {
			return OrderOwner.GUEST;
		}
		return login == null ? null : login.getMemberId();
	}

	public static ResponseEntity<ApiError> needLogin() {
		return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiError.of("로그인하거나 비회원 주문 조회를 해 주세요."));
	}
}
