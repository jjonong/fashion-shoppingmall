package com.fashionmall.common.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** 메인. 상품 백엔드를 만들기 전이라 지금은 안내만 (메인 화면 시안: docs/mockup/index.html) */
@Controller
public class MainController {

	@GetMapping("/")
	public String main() {
		return "main";
	}

}
