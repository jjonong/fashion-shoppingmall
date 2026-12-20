package com.fashionmall.product.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.SessionAttribute;
import org.springframework.web.server.ResponseStatusException;

import com.fashionmall.common.web.ApiError;
import com.fashionmall.common.web.PageData;
import com.fashionmall.community.service.ReviewHelpfulException;
import com.fashionmall.community.service.ReviewService;
import com.fashionmall.member.web.LoginMember;
import com.fashionmall.product.dto.ProductDetailView;
import com.fashionmall.product.dto.ProductListPage;
import com.fashionmall.product.dto.ProductSearch;
import com.fashionmall.product.service.ProductLikeService;
import com.fashionmall.product.service.ProductService;

/** 상품 목록·상품 상세·찜·리뷰 도움돼요 API (화면은 React: frontend/src/pages/ProductList.jsx·ProductDetail.jsx) */
@RestController
public class ProductApiController {

	private final ProductService productService;
	private final ProductLikeService likeService;
	private final ReviewService reviewService;

	public ProductApiController(ProductService productService, ProductLikeService likeService,
			ReviewService reviewService) {
		this.productService = productService;
		this.likeService = likeService;
		this.reviewService = reviewService;
	}

	/** 찜하기 입력: true = 찜, false = 해제 (누를 때마다 뒤집지 않고 원하는 상태를 보냄) */
	public record LikeBody(boolean liked) {
	}

	/** 도움돼요 입력: true = 누름, false = 취소 */
	public record HelpfulBody(boolean helpful) {
	}

	/** 주소로 받는 검색 조건 (한 쪽 상품 수 size는 서버가 정함) */
	@InitBinder("cond")
	void allowedFields(WebDataBinder binder) {
		binder.setAllowedFields("category", "gender", "color", "material", "price", "exclusive", "sort", "page");
	}

	/**
	 * 상품 목록: /api/products?category=OUTER&gender=WOMEN&color=BLACK&price=50000-100000&sort=low&page=2.
	 * 값이 틀리면(page=abc 등) 그 값만 기본값으로 두고 목록을 돌려줌.
	 */
	@GetMapping("/api/products")
	public PageData<ProductListPage> list(@ModelAttribute("cond") ProductSearch cond, BindingResult ignored,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		return PageData.of(productService.list(cond, login == null ? null : login.getMemberId()));
	}

	/** 상품 상세: /api/products/1000123?photo=Y&similar=Y (리뷰 거르기). 판매하지 않는 상품은 404 */
	@GetMapping("/api/products/{productCode}")
	public PageData<ProductDetailView> detail(@PathVariable String productCode,
			@RequestParam(defaultValue = "N") String photo, @RequestParam(defaultValue = "N") String similar,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		String memberId = login == null ? null : login.getMemberId();
		return PageData.of(productService.detail(productCode, "Y".equals(photo), "Y".equals(similar), memberId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "판매하지 않는 상품입니다.")));
	}

	/** 찜하기·해제 (로그인 회원만, JSON 본문만 받음: 다른 사이트의 폼이 대신 보내지 못하게) */
	@PostMapping("/api/products/{productCode}/like")
	public ResponseEntity<?> like(@PathVariable String productCode, @RequestBody LikeBody body,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		if (login == null) {
			return needLogin();
		}
		return likeService.setLike(login.getMemberId(), productCode, body.liked())
				.<ResponseEntity<?>>map(ResponseEntity::ok)
				.orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiError.of("판매하지 않는 상품입니다.")));
	}

	/** 리뷰 도움돼요 누름·취소 (로그인 회원만, 내가 쓴 리뷰는 안 됨). 리뷰는 상세 응답의 리뷰 키로 가리킴 */
	@PostMapping("/api/products/{productCode}/reviews/{reviewKey}/helpful")
	public ResponseEntity<?> helpful(@PathVariable String productCode, @PathVariable String reviewKey,
			@RequestBody HelpfulBody body,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		if (login == null) {
			return needLogin();
		}
		try {
			return reviewService.setHelpful(login.getMemberId(), productCode, reviewKey, body.helpful())
					.<ResponseEntity<?>>map(ResponseEntity::ok)
					.orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiError.of("리뷰를 찾을 수 없습니다.")));
		} catch (ReviewHelpfulException e) {
			return ResponseEntity.badRequest().body(ApiError.of(e.getMessage()));
		}
	}

	private static ResponseEntity<ApiError> needLogin() {
		return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiError.of("로그인이 필요합니다."));
	}
}
