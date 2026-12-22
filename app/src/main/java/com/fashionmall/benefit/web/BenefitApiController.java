package com.fashionmall.benefit.web;

import java.util.function.Supplier;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.SessionAttribute;

import com.fashionmall.benefit.service.BenefitException;
import com.fashionmall.benefit.service.BenefitService;
import com.fashionmall.benefit.service.CouponIssueService;
import com.fashionmall.brand.service.BrandLikeService;
import com.fashionmall.common.web.ApiError;
import com.fashionmall.common.web.PageData;
import com.fashionmall.member.web.LoginMember;
import com.fashionmall.product.service.RestockAlertService;

/**
 * 찜 · 재입고 알림 · 쿠폰 · 포인트 (로그인 회원만, POST는 JSON 본문만 받음)
 * <ul>
 * <li>GET /api/my/benefit: 마이페이지 전체, GET /api/my/benefit/points?page=: 포인트 내역 쪽</li>
 * <li>POST /api/coupons/{쿠폰 코드}/download, POST /api/my/coupons/register {promoCode}</li>
 * <li>POST /api/products/{상품 코드}/restock-alert {optionNo, on}</li>
 * <li>POST /api/brands/{브랜드 아이디}/like {liked}</li>
 * </ul>
 */
@RestController
public class BenefitApiController {

	public record PromoBody(String promoCode) {
	}

	public record AlertBody(Integer optionNo, Boolean on) {
	}

	public record LikeBody(Boolean liked) {
	}

	public record AlertResult(int optionNo, boolean alerted) {
	}

	private final BenefitService benefitService;
	private final CouponIssueService couponService;
	private final RestockAlertService restockService;
	private final BrandLikeService brandLikeService;

	public BenefitApiController(BenefitService benefitService, CouponIssueService couponService, RestockAlertService restockService,
			BrandLikeService brandLikeService) {
		this.benefitService = benefitService;
		this.couponService = couponService;
		this.restockService = restockService;
		this.brandLikeService = brandLikeService;
	}

	@GetMapping("/api/my/benefit")
	public ResponseEntity<?> view(@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		return login == null ? needLogin() : ResponseEntity.ok(PageData.of(benefitService.view(login.getMemberId())));
	}

	@GetMapping("/api/my/benefit/points")
	public ResponseEntity<?> points(@RequestParam(defaultValue = "1") String page,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		if (login == null) {
			return needLogin();
		}
		int p;
		try {
			p = Integer.parseInt(page);
		} catch (NumberFormatException e) {
			p = 1;
		}
		return ResponseEntity.ok(benefitService.points(login.getMemberId(), p));
	}

	@PostMapping("/api/coupons/{couponCode}/download")
	public ResponseEntity<?> download(@PathVariable String couponCode,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		return run(login, () -> couponService.download(login.getMemberId(), couponCode));
	}

	@PostMapping("/api/my/coupons/register")
	public ResponseEntity<?> register(@RequestBody PromoBody body,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		return run(login, () -> couponService.register(login.getMemberId(), body.promoCode()));
	}

	@PostMapping("/api/products/{productCode}/restock-alert")
	public ResponseEntity<?> restockAlert(@PathVariable String productCode, @RequestBody AlertBody body,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		if (login != null && body.optionNo() == null) {
			return ResponseEntity.badRequest().body(ApiError.of("옵션을 골라 주세요."));
		}
		return run(login, () -> new AlertResult(body.optionNo(),
				restockService.set(login.getMemberId(), productCode, body.optionNo(), !Boolean.FALSE.equals(body.on()))));
	}

	@PostMapping("/api/brands/{brandId}/like")
	public ResponseEntity<?> brandLike(@PathVariable String brandId, @RequestBody LikeBody body,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		return run(login, () -> brandLikeService.setLike(login.getMemberId(), brandId, Boolean.TRUE.equals(body.liked())));
	}

	private static ResponseEntity<?> run(LoginMember login, Supplier<Object> action) {
		if (login == null) {
			return needLogin();
		}
		try {
			return ResponseEntity.ok(action.get());
		} catch (BenefitException e) {
			return ResponseEntity.badRequest().body(ApiError.of(e.getMessage()));
		}
	}

	private static ResponseEntity<ApiError> needLogin() {
		return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiError.of("로그인이 필요합니다."));
	}
}
