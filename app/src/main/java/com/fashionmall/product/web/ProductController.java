package com.fashionmall.product.web;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.SessionAttribute;
import org.springframework.web.server.ResponseStatusException;

import com.fashionmall.product.dto.ProductSearch;
import com.fashionmall.product.service.ProductService;

/** 상품 목록·상품 상세 */
@Controller
public class ProductController {

	/** 로그인 회원 아이디를 담는 세션 속성 이름 (로그인을 만들면 채움) */
	public static final String LOGIN_MEMBER = "loginMemberId";

	private final ProductService productService;

	public ProductController(ProductService productService) {
		this.productService = productService;
	}

	/** 상품 목록: /products?category=OUTER&gender=WOMEN&color=BLACK&price=50000-100000&sort=low */
	@GetMapping("/products")
	public String list(@ModelAttribute("cond") ProductSearch cond, Model model) {
		model.addAttribute("page", productService.list(cond));
		return "product/list";
	}

	/** 상품 상세: /products/1000123?photo=Y&similar=Y#review (리뷰 거르기) */
	@GetMapping("/products/{productCode}")
	public String detail(@PathVariable String productCode, @RequestParam(defaultValue = "N") String photo,
			@RequestParam(defaultValue = "N") String similar, @SessionAttribute(name = LOGIN_MEMBER, required = false) String memberId, Model model) {
		model.addAttribute("v", productService.detail(productCode, "Y".equals(photo), "Y".equals(similar), memberId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "판매하지 않는 상품입니다.")));
		model.addAttribute("loginMemberId", memberId);
		return "product/detail";
	}
}
