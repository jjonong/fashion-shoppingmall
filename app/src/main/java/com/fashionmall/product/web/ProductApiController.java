package com.fashionmall.product.web;

import org.springframework.http.HttpStatus;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.SessionAttribute;
import org.springframework.web.server.ResponseStatusException;

import com.fashionmall.common.web.PageData;
import com.fashionmall.member.web.LoginMember;
import com.fashionmall.product.dto.ProductDetailView;
import com.fashionmall.product.dto.ProductListPage;
import com.fashionmall.product.dto.ProductSearch;
import com.fashionmall.product.service.ProductService;

/** 상품 목록·상품 상세 API (화면은 React: frontend/src/pages/ProductList.jsx·ProductDetail.jsx) */
@RestController
public class ProductApiController {

	private final ProductService productService;

	public ProductApiController(ProductService productService) {
		this.productService = productService;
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
	public PageData<ProductListPage> list(@ModelAttribute("cond") ProductSearch cond, BindingResult ignored) {
		return PageData.of(productService.list(cond));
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
}
