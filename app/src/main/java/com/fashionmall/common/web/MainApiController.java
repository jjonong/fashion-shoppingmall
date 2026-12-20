package com.fashionmall.common.web;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.SessionAttribute;

import com.fashionmall.member.web.LoginMember;
import com.fashionmall.product.dto.ProductCard;
import com.fashionmall.product.service.ProductService;

/** 메인: 신상품 (슬라이드·BEST·브랜드는 브랜드관·기획 기능과 함께) */
@RestController
public class MainApiController {

	private final ProductService productService;

	public MainApiController(ProductService productService) {
		this.productService = productService;
	}

	@GetMapping("/api/main")
	public PageData<Map<String, List<ProductCard>>> main(
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		return PageData.of(Map.of("newArrivals", productService.newArrivals(10, login == null ? null : login.getMemberId())));
	}
}
