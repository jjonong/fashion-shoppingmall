package com.fashionmall.common.web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.fashionmall.product.service.ProductService;

/** 메인: 신상품 (슬라이드·BEST·브랜드는 브랜드관·기획 기능과 함께) */
@Controller
public class MainController {

	private final ProductService productService;

	public MainController(ProductService productService) {
		this.productService = productService;
	}

	@GetMapping("/")
	public String main(Model model) {
		model.addAttribute("newArrivals", productService.newArrivals(10));
		return "main";
	}

}
