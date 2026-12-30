package com.fashionmall.chat.web;

import java.util.function.Supplier;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.fashionmall.brand.dto.PartnerProductForm;
import com.fashionmall.brand.service.PartnerException;
import com.fashionmall.brand.web.PartnerInterceptor;
import com.fashionmall.brand.web.PartnerUser;
import com.fashionmall.chat.service.ChatAiException;
import com.fashionmall.chat.service.DraftService;
import com.fashionmall.chat.service.PhotoFillService;
import com.fashionmall.common.security.RateLimiter;
import com.fashionmall.common.web.ApiError;

/** 브랜드 관리자 센터의 AI 초안 API. 초안만 돌려주고 저장은 기존 답변·상품 API로 */
@RestController
@RequestMapping("/api/partner/ai")
public class PartnerDraftApiController {

	private static final String USER = PartnerInterceptor.USER_ATTR;

	private final DraftService drafts;
	private final PhotoFillService photos;
	private final RateLimiter limiter;

	public PartnerDraftApiController(DraftService drafts, PhotoFillService photos, RateLimiter limiter) {
		this.drafts = drafts;
		this.photos = photos;
		this.limiter = limiter;
	}

	public record DescriptionBody(PartnerProductForm form, String points) {
	}

	@PostMapping("/questions/{productCode}/{questionNo}")
	public ResponseEntity<Object> answer(@RequestAttribute(USER) PartnerUser user, @PathVariable String productCode, @PathVariable int questionNo) {
		return limited(user, () -> drafts.answer(user, productCode, questionNo));
	}

	@PostMapping("/reviews/{orderNo}/{itemNo}")
	public ResponseEntity<Object> reply(@RequestAttribute(USER) PartnerUser user, @PathVariable String orderNo, @PathVariable int itemNo) {
		return limited(user, () -> drafts.reply(user, orderNo, itemNo));
	}

	@PostMapping("/description")
	public ResponseEntity<Object> description(@RequestAttribute(USER) PartnerUser user, @RequestBody DescriptionBody body) {
		return limited(user, () -> drafts.description(user, body.form(), body.points()));
	}

	/** 올린 사진으로 상품 등록 칸 채우기 */
	@PostMapping("/photos")
	public ResponseEntity<Object> photos(@RequestAttribute(USER) PartnerUser user, @RequestBody PhotoFillService.Ask body) {
		return limited(user, () -> photos.fill(user, body));
	}

	private ResponseEntity<Object> limited(PartnerUser user, Supplier<?> work) {
		if (limiter.acquire("partner-ai-day", "b:" + user.brandUserId()) > 0 || limiter.acquire("partner-ai-total", "all") > 0) {
			return error(HttpStatus.TOO_MANY_REQUESTS, "오늘 쓸 수 있는 AI 초안 횟수를 모두 썼습니다. 직접 작성해 주세요.");
		}
		return ResponseEntity.ok(work.get());
	}

	@ExceptionHandler(ChatAiException.class)
	public ResponseEntity<Object> noAnswer(ChatAiException e) {
		return error(HttpStatus.SERVICE_UNAVAILABLE, "지금은 AI 초안을 만들지 못했습니다. 잠시 뒤 다시 시도하거나 직접 작성해 주세요.");
	}

	@ExceptionHandler(PartnerException.class)
	public ResponseEntity<Object> failed(PartnerException e) {
		return error(e instanceof PartnerException.NotFound ? HttpStatus.NOT_FOUND : HttpStatus.BAD_REQUEST, e.getMessage());
	}

	private static ResponseEntity<Object> error(HttpStatus status, String message) {
		return ResponseEntity.status(status).body(ApiError.of(message));
	}
}
