package com.fashionmall.admin.web;

import java.util.List;

import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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

import com.fashionmall.admin.dto.AdminCouponView;
import com.fashionmall.admin.dto.AdminQuestionView;
import com.fashionmall.admin.dto.AdminReviewView;
import com.fashionmall.admin.service.AdminCouponService;
import com.fashionmall.admin.service.AdminException;
import com.fashionmall.admin.service.AdminPointService;
import com.fashionmall.admin.service.AdminQuestionService;
import com.fashionmall.admin.service.AdminReviewService;
import com.fashionmall.common.web.ApiError;

/** 운영자 리뷰·상품 문의 관리(REVIEW_HIDE)와 쿠폰·포인트 관리(BENEFIT_MANAGE) API */
@RestController
@RequestMapping("/api/admin")
public class AdminContentApiController {

	private static final String USER = AdminInterceptor.USER_ATTR;

	private final AdminReviewService reviews;
	private final AdminQuestionService questions;
	private final AdminCouponService coupons;
	private final AdminPointService points;

	public AdminContentApiController(AdminReviewService reviews, AdminQuestionService questions, AdminCouponService coupons, AdminPointService points) {
		this.reviews = reviews;
		this.questions = questions;
		this.coupons = coupons;
		this.points = points;
	}

	public record ReasonBody(String reason) {
	}

	public record ActionBody(String action) {
	}

	public record GiveBody(List<String> memberIds, String reason) {
	}

	public record HeldBody(String memberId, Integer memberCouponNo, String reason) {
	}

	/** 지급은 memberIds, 조회·회수는 memberId */
	public record PointBody(List<String> memberIds, String memberId, Integer amount, String reason, Integer page) {
	}

	public record Done(String message) {
	}

	public record Created(String couponCode, String message) {
	}

	@AdminAllow("REVIEW_HIDE")
	@GetMapping("/reviews")
	public AdminReviewView.Page reviews(@RequestAttribute(USER) AdminPrincipal me, @RequestParam(required = false) String status,
			@RequestParam(required = false) Integer rating, @RequestParam(defaultValue = "false") boolean photo, @RequestParam(required = false) String q,
			@RequestParam(defaultValue = "1") int page) {
		return reviews.reviews(me, status, rating, photo, q, page);
	}

	@AdminAllow("REVIEW_HIDE")
	@PostMapping("/reviews/{orderNo}/{itemNo}/hide")
	public Done hide(@RequestAttribute(USER) AdminPrincipal me, @PathVariable String orderNo, @PathVariable int itemNo, @RequestBody ReasonBody b) {
		return new Done(reviews.hide(me, orderNo, itemNo, b.reason()));
	}

	@AdminAllow("REVIEW_HIDE")
	@PostMapping("/reviews/{orderNo}/{itemNo}/show")
	public Done show(@RequestAttribute(USER) AdminPrincipal me, @PathVariable String orderNo, @PathVariable int itemNo, @RequestBody ReasonBody b) {
		return new Done(reviews.show(me, orderNo, itemNo, b.reason()));
	}

	@AdminAllow("REVIEW_HIDE")
	@GetMapping("/reviews/photos/{folder}/{name}")
	public ResponseEntity<FileSystemResource> photo(@PathVariable String folder, @PathVariable String name) {
		return reviews.photo(folder, name).map(p -> ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG).body(new FileSystemResource(p)))
				.orElseGet(() -> ResponseEntity.notFound().build());
	}

	@AdminAllow("REVIEW_HIDE")
	@GetMapping("/questions")
	public AdminQuestionView.Page questions(@RequestAttribute(USER) AdminPrincipal me, @RequestParam(required = false) String status,
			@RequestParam(required = false) String type, @RequestParam(required = false) String q, @RequestParam(defaultValue = "1") int page) {
		return questions.questions(me, status, type, q, page);
	}

	@AdminAllow("REVIEW_HIDE")
	@PostMapping("/questions/{productCode}/{questionNo}/hide")
	public Done hideQuestion(@RequestAttribute(USER) AdminPrincipal me, @PathVariable String productCode, @PathVariable int questionNo,
			@RequestBody ReasonBody b) {
		return new Done(questions.hide(me, productCode, questionNo, b.reason()));
	}

	@AdminAllow("REVIEW_HIDE")
	@PostMapping("/questions/{productCode}/{questionNo}/show")
	public Done showQuestion(@RequestAttribute(USER) AdminPrincipal me, @PathVariable String productCode, @PathVariable int questionNo,
			@RequestBody ReasonBody b) {
		return new Done(questions.show(me, productCode, questionNo, b.reason()));
	}

	@AdminAllow("BENEFIT_MANAGE")
	@GetMapping("/coupons")
	public AdminCouponView.Page coupons(@RequestParam(required = false) String state, @RequestParam(required = false) String issueType,
			@RequestParam(required = false) String q, @RequestParam(defaultValue = "1") int page) {
		return coupons.coupons(state, issueType, q, page);
	}

	@AdminAllow("BENEFIT_MANAGE")
	@GetMapping("/coupons/form")
	public AdminCouponView.Refs refs() {
		return coupons.refs();
	}

	@AdminAllow("BENEFIT_MANAGE")
	@GetMapping("/coupons/{code}")
	public AdminCouponView.Detail coupon(@PathVariable String code) {
		return coupons.coupon(code);
	}

	@AdminAllow("BENEFIT_MANAGE")
	@PostMapping("/coupons")
	public Created create(@RequestAttribute(USER) AdminPrincipal me, @RequestBody AdminCouponView.CouponInput b) {
		return new Created(coupons.create(me, b), "쿠폰을 만들었습니다.");
	}

	@AdminAllow("BENEFIT_MANAGE")
	@PostMapping("/coupons/{code}")
	public Done edit(@RequestAttribute(USER) AdminPrincipal me, @PathVariable String code, @RequestBody AdminCouponView.CouponInput b) {
		return new Done(coupons.edit(me, code, b));
	}

	@AdminAllow("BENEFIT_MANAGE")
	@PostMapping("/coupons/{code}/state")
	public Done state(@RequestAttribute(USER) AdminPrincipal me, @PathVariable String code, @RequestBody ActionBody b) {
		return new Done(coupons.changeState(me, code, b.action()));
	}

	@AdminAllow("BENEFIT_MANAGE")
	@PostMapping("/coupons/{code}/give")
	public AdminCouponView.Given give(@RequestAttribute(USER) AdminPrincipal me, @PathVariable String code, @RequestBody GiveBody b) {
		return coupons.give(me, code, b.memberIds(), b.reason());
	}

	/** 회원 아이디가 주소에 남지 않게 POST */
	@AdminAllow("BENEFIT_MANAGE")
	@PostMapping("/coupons/{code}/held")
	public AdminCouponView.HeldBy held(@PathVariable String code, @RequestBody HeldBody b) {
		return coupons.held(code, b.memberId());
	}

	@AdminAllow("BENEFIT_MANAGE")
	@PostMapping("/coupons/{code}/revoke")
	public Done revoke(@RequestAttribute(USER) AdminPrincipal me, @PathVariable String code, @RequestBody HeldBody b) {
		return new Done(coupons.revoke(me, code, b.memberId(), b.memberCouponNo(), b.reason()));
	}

	@AdminAllow("BENEFIT_MANAGE")
	@PostMapping("/points/view")
	public AdminPointService.MemberPoints points(@RequestAttribute(USER) AdminPrincipal me, @RequestBody PointBody b) {
		return points.view(me, b.memberId(), b.page() == null ? 1 : b.page());
	}

	@AdminAllow("BENEFIT_MANAGE")
	@PostMapping("/points/give")
	public AdminCouponView.Given givePoints(@RequestAttribute(USER) AdminPrincipal me, @RequestBody PointBody b) {
		return points.give(me, b.memberIds(), b.amount(), b.reason());
	}

	@AdminAllow("BENEFIT_MANAGE")
	@PostMapping("/points/take")
	public Done takePoints(@RequestAttribute(USER) AdminPrincipal me, @RequestBody PointBody b) {
		return new Done(points.take(me, b.memberId(), b.amount(), b.reason()));
	}

	@ExceptionHandler(AdminException.NotFound.class)
	ResponseEntity<ApiError> notFound(AdminException.NotFound e) {
		return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiError.of(e.getMessage()));
	}

	@ExceptionHandler(AdminException.class)
	ResponseEntity<ApiError> bad(AdminException e) {
		return ResponseEntity.badRequest().body(ApiError.of(e.getMessage()));
	}
}
