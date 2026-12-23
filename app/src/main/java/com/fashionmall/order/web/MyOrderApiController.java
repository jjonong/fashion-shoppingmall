package com.fashionmall.order.web;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.SessionAttribute;

import com.fashionmall.common.web.PageData;
import com.fashionmall.member.web.LoginMember;
import com.fashionmall.order.dto.AddressChange;
import com.fashionmall.order.service.MyOrderService;
import com.fashionmall.order.service.OrderAddressService;

import jakarta.servlet.http.HttpSession;

/** 마이페이지 주문 API (로그인 회원 본인 주문만, 아니면 401·404) */
@RestController
public class MyOrderApiController {

	private final MyOrderService myOrderService;
	private final OrderAddressService addressService;

	public MyOrderApiController(MyOrderService myOrderService, OrderAddressService addressService) {
		this.addressService = addressService;
		this.myOrderService = myOrderService;
	}

	/**
	 * 주문 내역. 틀린 값은 기본값(3개월·전체·1쪽)으로.
	 *
	 * @param period 기간(개월) 1/3/6/12
	 * @param status ALL/ACTIVE/DELIVERED/CONFIRMED/CANCELLED
	 */
	@GetMapping("/api/my/orders")
	public ResponseEntity<?> orders(@RequestParam(defaultValue = "3") String period, @RequestParam(defaultValue = "ALL") String status,
			@RequestParam(defaultValue = "1") String page,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		if (login == null) {
			return OrderApiController.needLogin();
		}
		return ResponseEntity.ok(PageData.of(myOrderService.orders(login.getMemberId(), toInt(period, 3), status, toInt(page, 1))));
	}

	@GetMapping("/api/my/orders/{orderNo}")
	public ResponseEntity<?> detail(@PathVariable String orderNo,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		if (login == null) {
			return OrderApiController.needLogin();
		}
		return OrderApiController.run(() -> PageData.of(myOrderService.detail(login.getMemberId(), orderNo)));
	}

	/** 구매 확정 → 적립한 포인트 */
	@PostMapping("/api/my/orders/{orderNo}/items/{itemNo}/confirm")
	public ResponseEntity<?> confirm(@PathVariable String orderNo, @PathVariable int itemNo,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		if (login == null) {
			return OrderApiController.needLogin();
		}
		return OrderApiController.run(() -> Map.of("earnPoint", myOrderService.confirm(login.getMemberId(), orderNo, itemNo)));
	}

	/** 배송지 변경에서 고를 저장된 배송지 (연락처는 가림) */
	@GetMapping("/api/my/orders/addresses")
	public ResponseEntity<?> addresses(@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		if (login == null) {
			return OrderApiController.needLogin();
		}
		return ResponseEntity.ok(addressService.addresses(login.getMemberId()));
	}

	/** 주문 배송지 변경 (송장 입력 전까지, 회원 본인 주문 또는 이 세션에 열린 비회원 주문) */
	@PostMapping("/api/my/orders/{orderNo}/delivery")
	public ResponseEntity<?> changeDelivery(@PathVariable String orderNo, @RequestBody AddressChange body, HttpSession session,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		String owner = OrderAccess.owner(session, login, orderNo);
		if (owner == null) {
			return OrderAccess.needLogin();
		}
		return OrderApiController.run(() -> {
			addressService.change(owner, orderNo, body);
			return Map.of("message", "배송지를 바꿨습니다.");
		});
	}

	private static int toInt(String s, int dflt) {
		try {
			return Integer.parseInt(s);
		} catch (NumberFormatException e) {
			return dflt;
		}
	}
}
