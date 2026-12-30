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
import com.fashionmall.brand.dto.PartnerQuestionView;
import com.fashionmall.brand.dto.PartnerReviewView;
import com.fashionmall.brand.dto.SettlementView;
import com.fashionmall.brand.service.PartnerException;
import com.fashionmall.brand.service.PartnerQuestionService;
import com.fashionmall.brand.service.PartnerReviewService;
import com.fashionmall.brand.service.SettlementService;
import com.fashionmall.common.desk.SalesGoalService;
import com.fashionmall.common.desk.SalesGoalView;
import com.fashionmall.common.web.ApiError;
import com.fashionmall.visit.StayService;
import com.fashionmall.visit.StayView;

/** 브랜드 관리자 센터 리뷰·문의 관리와 정산 API */
@RestController
@RequestMapping("/api/partner")
public class PartnerDeskApiController {

	private static final String USER = PartnerInterceptor.USER_ATTR;

	private final PartnerReviewService reviews;
	private final PartnerQuestionService questions;
	private final SettlementService settlements;
	private final SalesGoalService goals;
	private final StayService stays;

	public PartnerDeskApiController(PartnerReviewService reviews, PartnerQuestionService questions, SettlementService settlements,
			SalesGoalService goals, StayService stays) {
		this.stays = stays;
		this.goals = goals;
		this.reviews = reviews;
		this.questions = questions;
		this.settlements = settlements;
	}

	public record ReplyBody(String content) {
	}

	/** @param month 2026-12  @param goals 브랜드마다 목표 금액 (금액이 없으면 목표를 없앰) */
	public record GoalBody(String month, java.util.List<SalesGoalService.Change> goals) {
	}

	/** 브랜드 매출 목표를 정하는 칸 (대표 관리자만) */
	@GetMapping("/sales-goals")
	public SalesGoalView.Form goalForm(@RequestAttribute(USER) PartnerUser user, @RequestParam(required = false) String brand) {
		return goals.brandForm(user, brand);
	}

	@PostMapping("/sales-goals")
	public SalesGoalView saveGoals(@RequestAttribute(USER) PartnerUser user, @RequestParam(required = false) String brand, @RequestBody GoalBody body) {
		goals.saveBrands(user, body.month(), body.goals());
		return goals.brands(user, brand);
	}

	/** 상품 관심도: 맡은(고른) 브랜드 상품만, 평균도 그 안에서 */
	@GetMapping("/stay")
	public StayView.Products stay(@RequestAttribute(USER) PartnerUser user, @RequestParam(required = false) String brand,
			@RequestParam(required = false) String group, @RequestParam(defaultValue = "30") int days, @RequestParam(required = false) String sort) {
		return stays.products(user.scope(brand), group, days, sort);
	}

	@GetMapping("/reviews")
	public PartnerReviewView.Page reviews(@RequestAttribute(USER) PartnerUser user, @RequestParam(required = false) String brand,
			@RequestParam(required = false) String reply, @RequestParam(defaultValue = "") String rating,
			@RequestParam(required = false) String q, @RequestParam(defaultValue = "1") String page) {
		return reviews.reviews(user, brand, reply, rating.matches("[1-5]") ? Integer.valueOf(rating) : null, q,
				page.matches("\\d{1,6}") ? Integer.parseInt(page) : 1);
	}

	@PostMapping("/reviews/{orderNo}/{itemNo}/reply")
	public PartnerClaimView.Done reply(@RequestAttribute(USER) PartnerUser user, @PathVariable String orderNo, @PathVariable int itemNo,
			@RequestBody ReplyBody body) {
		return reviews.saveReply(user, orderNo, itemNo, body.content());
	}

	@PostMapping("/reviews/{orderNo}/{itemNo}/reply/delete")
	public PartnerClaimView.Done deleteReply(@RequestAttribute(USER) PartnerUser user, @PathVariable String orderNo, @PathVariable int itemNo) {
		return reviews.deleteReply(user, orderNo, itemNo);
	}

	@GetMapping("/questions")
	public PartnerQuestionView.Page questions(@RequestAttribute(USER) PartnerUser user, @RequestParam(required = false) String brand,
			@RequestParam(required = false) String reply, @RequestParam(required = false) String type, @RequestParam(required = false) String q,
			@RequestParam(defaultValue = "1") String page) {
		return questions.questions(user, brand, reply, type, q, page.matches("\\d{1,6}") ? Integer.parseInt(page) : 1);
	}

	@PostMapping("/questions/{productCode}/{questionNo}/answer")
	public PartnerClaimView.Done answer(@RequestAttribute(USER) PartnerUser user, @PathVariable String productCode, @PathVariable int questionNo,
			@RequestBody ReplyBody body) {
		return questions.saveAnswer(user, productCode, questionNo, body.content());
	}

	@PostMapping("/questions/{productCode}/{questionNo}/answer/delete")
	public PartnerClaimView.Done deleteAnswer(@RequestAttribute(USER) PartnerUser user, @PathVariable String productCode, @PathVariable int questionNo) {
		return questions.deleteAnswer(user, productCode, questionNo);
	}

	@GetMapping("/settlements")
	public SettlementView.Page settlements(@RequestAttribute(USER) PartnerUser user, @RequestParam(required = false) String ym) {
		return settlements.page(user, ym);
	}

	@PostMapping("/settlements/{ym}/confirm")
	public PartnerClaimView.Done confirm(@RequestAttribute(USER) PartnerUser user, @PathVariable String ym) {
		return settlements.confirm(user, ym);
	}

	@ExceptionHandler(PartnerException.class)
	public ResponseEntity<ApiError> failed(PartnerException e) {
		HttpStatus status = e instanceof PartnerException.NotFound ? HttpStatus.NOT_FOUND
				: e instanceof PartnerException.Forbidden ? HttpStatus.FORBIDDEN : HttpStatus.BAD_REQUEST;
		return ResponseEntity.status(status).body(ApiError.of(e.getMessage()));
	}
}
