package com.fashionmall.brand.web;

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

import com.fashionmall.brand.dto.PartnerClaimView;
import com.fashionmall.brand.service.PartnerClaimService;
import com.fashionmall.brand.service.PartnerException;
import com.fashionmall.common.web.ApiError;

import jakarta.servlet.http.HttpServletRequest;

/** 브랜드 관리자 센터 반품·교환 API (교환 재배송 송장·집하·배송 완료는 {@link PartnerApiController}의 출고 API를 같이 씀) */
@RestController
@RequestMapping("/api/partner/claims")
public class PartnerClaimApiController {

	private static final String USER = PartnerInterceptor.USER_ATTR;

	private final PartnerClaimService service;

	public PartnerClaimApiController(PartnerClaimService service) {
		this.service = service;
	}

	@GetMapping
	public PartnerClaimView.Page claims(@RequestAttribute(USER) PartnerUser user, @RequestParam(required = false) String brand,
			@RequestParam(required = false) String type, @RequestParam(required = false) String status,
			@RequestParam(defaultValue = "1") String page) {
		return service.claims(user, brand, type, status, page.matches("\\d{1,6}") ? Integer.parseInt(page) : 1);
	}

	/** 회수지 연락처·주소 (열람 = 접속 기록이 남아 GET이 아니라 POST) */
	@PostMapping("/{orderNo}/{claimNo}/pickup")
	public PartnerClaimView.Pickup pickup(@RequestAttribute(USER) PartnerUser user, @PathVariable String orderNo, @PathVariable int claimNo,
			HttpServletRequest request) {
		return service.pickup(user, orderNo, claimNo, request.getRemoteAddr(), request.getHeader("User-Agent"));
	}

	@PostMapping("/{orderNo}/{claimNo}/approve")
	public PartnerClaimView.Done approve(@RequestAttribute(USER) PartnerUser user, @PathVariable String orderNo, @PathVariable int claimNo) {
		return service.approve(user, orderNo, claimNo);
	}

	@PostMapping("/{orderNo}/{claimNo}/convert")
	public PartnerClaimView.Done convert(@RequestAttribute(USER) PartnerUser user, @PathVariable String orderNo, @PathVariable int claimNo) {
		return service.convertToReturn(user, orderNo, claimNo);
	}

	@PostMapping("/{orderNo}/{claimNo}/reject")
	public PartnerClaimView.Done reject(@RequestAttribute(USER) PartnerUser user, @PathVariable String orderNo, @PathVariable int claimNo,
			@RequestBody PartnerApiController.RejectBody body) {
		return service.reject(user, orderNo, claimNo, body.reason());
	}

	@PostMapping("/{orderNo}/{claimNo}/pickup-invoice")
	public PartnerClaimView.Done pickupInvoice(@RequestAttribute(USER) PartnerUser user, @PathVariable String orderNo,
			@PathVariable int claimNo, @RequestBody PartnerApiController.InvoiceBody body) {
		return service.pickupInvoice(user, orderNo, claimNo, body.carrierCode(), body.invoiceNo());
	}

	@PostMapping("/{orderNo}/{claimNo}/collected")
	public PartnerClaimView.Done collected(@RequestAttribute(USER) PartnerUser user, @PathVariable String orderNo, @PathVariable int claimNo) {
		return service.collected(user, orderNo, claimNo);
	}

	/** 반품 환불 미리 계산 (저장하지 않음) */
	@PostMapping("/{orderNo}/{claimNo}/estimate")
	public PartnerClaimView.Refund estimate(@RequestAttribute(USER) PartnerUser user, @PathVariable String orderNo, @PathVariable int claimNo,
			@RequestBody PartnerClaimView.Inspect body) {
		return service.estimate(user, orderNo, claimNo, body);
	}

	@PostMapping("/{orderNo}/{claimNo}/inspect")
	public PartnerClaimView.Done inspect(@RequestAttribute(USER) PartnerUser user, @PathVariable String orderNo, @PathVariable int claimNo,
			@RequestBody PartnerClaimView.Inspect body) {
		return service.inspect(user, orderNo, claimNo, body);
	}

	@ExceptionHandler(PartnerException.NotFound.class)
	public ResponseEntity<ApiError> notFound(PartnerException e) {
		return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiError.of(e.getMessage()));
	}

	@ExceptionHandler(PartnerException.class)
	public ResponseEntity<ApiError> badRequest(PartnerException e) {
		return ResponseEntity.badRequest().body(ApiError.of(e.getMessage()));
	}
}
