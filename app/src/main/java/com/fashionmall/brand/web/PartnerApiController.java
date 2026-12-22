package com.fashionmall.brand.web;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.fashionmall.brand.dto.PartnerView;
import com.fashionmall.brand.service.PartnerException;
import com.fashionmall.brand.service.PartnerOrderService;
import com.fashionmall.common.web.ApiError;
import com.fashionmall.order.dto.CancelView;

import jakarta.servlet.http.HttpServletRequest;

/**
 * 브랜드 관리자 센터 API. 로그인한 브랜드 관리자는 {@link PartnerInterceptor}가 요청 속성에 둔다.
 * {@code brand} 파라미터는 화면의 브랜드 고르기(맡은 브랜드가 아니면 전체).
 */
@RestController
public class PartnerApiController {

	private final PartnerOrderService service;

	public PartnerApiController(PartnerOrderService service) {
		this.service = service;
	}

	public record InvoiceBody(String carrierCode, String invoiceNo) {
	}

	public record RejectBody(String reason) {
	}

	@GetMapping("/api/partner/dashboard")
	public PartnerView.Dashboard dashboard(@RequestAttribute(PartnerInterceptor.USER_ATTR) PartnerUser user,
			@RequestParam(required = false) String brand) {
		return service.dashboard(user, brand);
	}

	@GetMapping("/api/partner/orders")
	public PartnerView.OrderPage orders(@RequestAttribute(PartnerInterceptor.USER_ATTR) PartnerUser user,
			@RequestParam(required = false) String brand, @RequestParam(required = false) String status,
			@RequestParam(required = false) String q, @RequestParam(defaultValue = "1") String page) {
		return service.orders(user, brand, status, q, toInt(page, 1));
	}

	/** 받는 분 연락처·주소 (열람 = 접속 기록이 남아 GET이 아니라 POST) */
	@PostMapping("/api/partner/orders/{orderNo}/receiver")
	public PartnerView.Receiver receiver(@RequestAttribute(PartnerInterceptor.USER_ATTR) PartnerUser user, @PathVariable String orderNo,
			HttpServletRequest request) {
		return service.receiver(user, orderNo, request.getRemoteAddr(), request.getHeader("User-Agent"));
	}

	@PostMapping("/api/partner/orders/{orderNo}/brands/{brandId}/prepare")
	public Map<String, Object> prepare(@RequestAttribute(PartnerInterceptor.USER_ATTR) PartnerUser user, @PathVariable String orderNo,
			@PathVariable String brandId) {
		return Map.of("shipmentNo", service.prepare(user, orderNo, brandId));
	}

	@PostMapping("/api/partner/shipments/{orderNo}/{shipmentNo}/invoice")
	public ResponseEntity<Void> invoice(@RequestAttribute(PartnerInterceptor.USER_ATTR) PartnerUser user, @PathVariable String orderNo,
			@PathVariable int shipmentNo, @RequestBody InvoiceBody body) {
		service.invoice(user, orderNo, shipmentNo, body.carrierCode(), body.invoiceNo());
		return ResponseEntity.noContent().build();
	}

	/** 연습용: 택배사 집하 웹훅 대신 */
	@PostMapping("/api/partner/shipments/{orderNo}/{shipmentNo}/demo-pickup")
	public ResponseEntity<Void> pickup(@RequestAttribute(PartnerInterceptor.USER_ATTR) PartnerUser user, @PathVariable String orderNo,
			@PathVariable int shipmentNo) {
		service.demoPickup(user, orderNo, shipmentNo);
		return ResponseEntity.noContent().build();
	}

	/** 연습용: 택배사 배송 완료 웹훅 대신 */
	@PostMapping("/api/partner/shipments/{orderNo}/{shipmentNo}/demo-deliver")
	public ResponseEntity<Void> deliver(@RequestAttribute(PartnerInterceptor.USER_ATTR) PartnerUser user, @PathVariable String orderNo,
			@PathVariable int shipmentNo) {
		service.demoDeliver(user, orderNo, shipmentNo);
		return ResponseEntity.noContent().build();
	}

	@GetMapping("/api/partner/cancels")
	public PartnerView.CancelPage cancels(@RequestAttribute(PartnerInterceptor.USER_ATTR) PartnerUser user,
			@RequestParam(required = false) String brand, @RequestParam(required = false) String status) {
		return service.cancels(user, brand, status);
	}

	@PostMapping("/api/partner/cancels/{orderNo}/{requestNo}/approve")
	public CancelView.Part approve(@RequestAttribute(PartnerInterceptor.USER_ATTR) PartnerUser user, @PathVariable String orderNo,
			@PathVariable int requestNo) {
		return service.approveCancel(user, orderNo, requestNo);
	}

	@PostMapping("/api/partner/cancels/{orderNo}/{requestNo}/reject")
	public ResponseEntity<Void> reject(@RequestAttribute(PartnerInterceptor.USER_ATTR) PartnerUser user, @PathVariable String orderNo,
			@PathVariable int requestNo, @RequestBody RejectBody body) {
		service.rejectCancel(user, orderNo, requestNo, body.reason());
		return ResponseEntity.noContent().build();
	}

	@ExceptionHandler(PartnerException.NotFound.class)
	public ResponseEntity<ApiError> notFound(PartnerException e) {
		return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiError.of(e.getMessage()));
	}

	@ExceptionHandler(PartnerException.class)
	public ResponseEntity<ApiError> badRequest(PartnerException e) {
		return ResponseEntity.badRequest().body(ApiError.of(e.getMessage()));
	}

	private static int toInt(String s, int fallback) {
		try {
			return Integer.parseInt(s);
		} catch (NumberFormatException e) {
			return fallback;
		}
	}
}
