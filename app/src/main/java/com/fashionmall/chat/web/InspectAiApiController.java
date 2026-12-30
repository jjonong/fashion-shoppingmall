package com.fashionmall.chat.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;

import com.fashionmall.admin.web.AdminAllow;
import com.fashionmall.admin.web.AdminInterceptor;
import com.fashionmall.admin.web.AdminPrincipal;
import com.fashionmall.brand.service.PartnerException;
import com.fashionmall.chat.service.ChatAiException;
import com.fashionmall.chat.service.InspectAiService;
import com.fashionmall.common.web.ApiError;

/** 상품 검수 화면의 AI 확인. 확인할 점만 돌려주고 승인·반려는 기존 검수 API로 */
@RestController
public class InspectAiApiController {

	private final InspectAiService service;

	public InspectAiApiController(InspectAiService service) {
		this.service = service;
	}

	@AdminAllow("PRODUCT_INSPECT")
	@PostMapping("/api/admin/products/{productCode}/ai-check")
	public ResponseEntity<Object> check(@RequestAttribute(AdminInterceptor.USER_ATTR) AdminPrincipal me, @PathVariable String productCode) {
		try {
			return ResponseEntity.ok(service.report(productCode, me.adminId()));
		} catch (InspectAiService.LimitException e) {
			return error(HttpStatus.TOO_MANY_REQUESTS, "오늘 쓸 수 있는 AI 확인 횟수를 모두 썼습니다.");
		} catch (ChatAiException e) {
			return error(HttpStatus.SERVICE_UNAVAILABLE, "지금은 AI가 확인하지 못했습니다. 사진은 직접 확인해 주세요.");
		} catch (PartnerException.NotFound e) {
			return error(HttpStatus.NOT_FOUND, e.getMessage());
		}
	}

	private static ResponseEntity<Object> error(HttpStatus status, String message) {
		return ResponseEntity.status(status).body(ApiError.of(message));
	}
}
