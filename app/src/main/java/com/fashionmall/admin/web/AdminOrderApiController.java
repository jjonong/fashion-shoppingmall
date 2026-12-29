package com.fashionmall.admin.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.fashionmall.admin.dto.AdminOrderView;
import com.fashionmall.admin.service.AdminException;
import com.fashionmall.admin.service.AdminOrderService;
import com.fashionmall.brand.dto.PartnerClaimView;
import com.fashionmall.brand.dto.PartnerView;
import com.fashionmall.brand.service.PartnerException;
import com.fashionmall.common.web.ApiError;
import com.fashionmall.order.dto.CancelView;
import com.fashionmall.order.service.OrderException;
import com.fashionmall.payment.service.PaymentService.OrderNotFoundException;

/** 운영자 주문·취소·반품·교환 처리 API. 찾기는 검색어(휴대폰 번호 등)가 주소와 서버 로그에 남지 않게 POST */
@RestController
@RequestMapping("/api/admin")
public class AdminOrderApiController {

	private static final String USER = AdminInterceptor.USER_ATTR;

	private final AdminOrderService service;

	public AdminOrderApiController(AdminOrderService service) {
		this.service = service;
	}

	public record SearchBody(String q, String status, Integer page) {
	}

	public record ReasonBody(String reason) {
	}

	@AdminAllow("ORDER_MANAGE")
	@PostMapping("/orders/search")
	public AdminOrderView.Page search(@RequestAttribute(USER) AdminPrincipal me, @RequestBody SearchBody b) {
		return service.search(me, b.q(), b.status(), b.page() == null ? 1 : b.page());
	}

	@AdminAllow("ORDER_MANAGE")
	@GetMapping("/shippings")
	public AdminOrderView.ShippingPage shippings(@RequestAttribute(USER) AdminPrincipal me, @RequestParam(required = false) String status,
			@RequestParam(required = false) String q, @RequestParam(defaultValue = "1") int page) {
		return service.shippings(me, status, q, page);
	}

	@AdminAllow("ORDER_MANAGE")
	@PostMapping("/orders/{orderNo}/view")
	public AdminOrderView.Detail view(@RequestAttribute(USER) AdminPrincipal me, @PathVariable String orderNo) {
		return service.view(me, orderNo);
	}

	@AdminAllow("PERSONAL_UNMASK")
	@PostMapping("/orders/{orderNo}/unmask")
	public AdminOrderView.Unmasked unmask(@RequestAttribute(USER) AdminPrincipal me, @PathVariable String orderNo, @RequestBody ReasonBody b) {
		return service.unmask(me, orderNo, b.reason());
	}

	@AdminAllow("ORDER_MANAGE")
	@PostMapping("/orders/{orderNo}/address")
	public AdminOrderView.Done changeAddress(@RequestAttribute(USER) AdminPrincipal me, @PathVariable String orderNo,
			@RequestBody AdminOrderView.AddressBody b) {
		return service.changeAddress(me, orderNo, b);
	}

	@AdminAllow("ORDER_MANAGE")
	@PostMapping("/orders/{orderNo}/cancel-unpaid")
	public AdminOrderView.Done cancelUnpaid(@RequestAttribute(USER) AdminPrincipal me, @PathVariable String orderNo, @RequestBody ReasonBody b) {
		return service.cancelUnpaid(me, orderNo, b.reason());
	}

	@AdminAllow("ORDER_MANAGE")
	@PostMapping("/orders/{orderNo}/cancel/estimate")
	public CancelView.Estimate estimate(@PathVariable String orderNo, @RequestBody AdminOrderView.CancelBody b) {
		return service.estimate(orderNo, b);
	}

	@AdminAllow("ORDER_MANAGE")
	@PostMapping("/orders/{orderNo}/cancel")
	public AdminOrderView.Done cancel(@RequestAttribute(USER) AdminPrincipal me, @PathVariable String orderNo,
			@RequestBody AdminOrderView.CancelBody b) {
		return service.cancel(me, orderNo, b);
	}

	@AdminAllow("ORDER_MANAGE")
	@GetMapping("/cancels")
	public PartnerView.CancelPage cancels(@RequestAttribute(USER) AdminPrincipal me, @RequestParam(required = false) String status) {
		return service.cancels(me, status);
	}

	@AdminAllow("ORDER_MANAGE")
	@PostMapping("/cancels/{orderNo}/{requestNo}/approve")
	public AdminOrderView.Done approve(@RequestAttribute(USER) AdminPrincipal me, @PathVariable String orderNo, @PathVariable int requestNo,
			@RequestBody ReasonBody b) {
		return service.approveCancel(me, orderNo, requestNo, b.reason());
	}

	@AdminAllow("ORDER_MANAGE")
	@PostMapping("/cancels/{orderNo}/{requestNo}/reject")
	public AdminOrderView.Done reject(@RequestAttribute(USER) AdminPrincipal me, @PathVariable String orderNo, @PathVariable int requestNo,
			@RequestBody ReasonBody b) {
		return service.rejectCancel(me, orderNo, requestNo, b.reason());
	}

	@AdminAllow("ORDER_MANAGE")
	@GetMapping("/claims")
	public PartnerClaimView.Page claims(@RequestAttribute(USER) AdminPrincipal me, @RequestParam(required = false) String type,
			@RequestParam(required = false) String status, @RequestParam(defaultValue = "false") boolean closed,
			@RequestParam(defaultValue = "1") int page) {
		return service.claims(me, type, status, closed, page);
	}

	@AdminAllow("PERSONAL_UNMASK")
	@PostMapping("/claims/{orderNo}/{claimNo}/pickup")
	public PartnerClaimView.Pickup pickup(@RequestAttribute(USER) AdminPrincipal me, @PathVariable String orderNo, @PathVariable int claimNo,
			@RequestBody ReasonBody b) {
		return service.pickup(me, orderNo, claimNo, b.reason());
	}

	@AdminAllow("ORDER_MANAGE")
	@PostMapping("/claims/{orderNo}/{claimNo}/estimate")
	public PartnerClaimView.Refund claimEstimate(@RequestAttribute(USER) AdminPrincipal me, @PathVariable String orderNo,
			@PathVariable int claimNo, @RequestBody AdminOrderView.ClaimBody b) {
		return service.claimEstimate(me, orderNo, claimNo, b);
	}

	/** @param action approve/convert/reject/pickup-invoice/collected/inspect/invoice(재배송 송장)/demo-pickup/demo-deliver */
	@AdminAllow("ORDER_MANAGE")
	@PostMapping("/claims/{orderNo}/{claimNo}/{action}")
	public AdminOrderView.Done claim(@RequestAttribute(USER) AdminPrincipal me, @PathVariable String orderNo, @PathVariable int claimNo,
			@PathVariable String action, @RequestBody AdminOrderView.ClaimBody b) {
		return service.claim(me, orderNo, claimNo, action, b);
	}

	@ExceptionHandler({ AdminException.NotFound.class, PartnerException.NotFound.class, OrderNotFoundException.class })
	public ResponseEntity<ApiError> notFound(RuntimeException e) {
		return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiError.of("찾을 수 없습니다."));
	}

	@ExceptionHandler({ AdminException.class, PartnerException.class, OrderException.class })
	public ResponseEntity<ApiError> badRequest(RuntimeException e) {
		return ResponseEntity.badRequest().body(ApiError.of(e.getMessage()));
	}
}
