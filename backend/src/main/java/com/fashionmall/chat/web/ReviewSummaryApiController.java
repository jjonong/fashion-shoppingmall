package com.fashionmall.chat.web;

import java.util.Collections;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import com.fashionmall.chat.service.ReviewSummaryService;

/** 상품 상세의 AI 리뷰 요약. 만드는 데 몇 초 걸릴 수 있어 상품 상세와 따로 부름 */
@RestController
public class ReviewSummaryApiController {

	private final ReviewSummaryService service;

	public ReviewSummaryApiController(ReviewSummaryService service) {
		this.service = service;
	}

	/** @return {summary} 요약이 없으면 null */
	@GetMapping("/api/products/{productCode}/review-summary")
	public Map<String, ReviewSummaryService.Summary> summary(@PathVariable String productCode) {
		return Collections.singletonMap("summary", service.summary(productCode));
	}
}
