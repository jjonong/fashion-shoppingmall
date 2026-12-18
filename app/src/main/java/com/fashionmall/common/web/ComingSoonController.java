package com.fashionmall.common.web;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import jakarta.servlet.http.HttpServletRequest;

/**
 * 아직 구현하지 않은 화면: 머리말 메뉴 링크가 깨지지 않게 안내 + 화면 시안(GitHub Pages) 링크.
 * 화면을 구현하면 그 주소를 여기서 지운다.
 */
@Controller
public class ComingSoonController {

	private static final String MOCKUP = "https://jjonong.github.io/fashion-shoppingmall/mockup/";
	/** 주소 앞부분 → [화면 이름, 화면 시안 파일] (앞에서부터 맞는 것) */
	private static final Map<String, String[]> SCREENS = new LinkedHashMap<>();
	static {
		SCREENS.put("/products/", new String[] { "상품 상세", "product.html" });
		SCREENS.put("/products", new String[] { "상품 목록", "list.html" });
		SCREENS.put("/cart", new String[] { "장바구니", "cart.html" });
		SCREENS.put("/order", new String[] { "주문서", "order.html" });
		SCREENS.put("/search", new String[] { "검색 결과", "search.html" });
		SCREENS.put("/brands/", new String[] { "브랜드관", "brand.html" });
		SCREENS.put("/brands", new String[] { "브랜드 목록", "brands.html" });
		SCREENS.put("/mypage/orders", new String[] { "주문 내역", "mypage-orders.html" });
		SCREENS.put("/mypage/benefit", new String[] { "찜·쿠폰·포인트", "mypage-benefit.html" });
		SCREENS.put("/mypage", new String[] { "회원 정보", "mypage-info.html" });
		SCREENS.put("/partner", new String[] { "브랜드 관리자", "partner-index.html" });
	}

	@GetMapping({ "/products", "/products/**", "/cart", "/order", "/search", "/brands", "/brands/**", "/mypage", "/mypage/**",
			"/partner", "/partner/**" })
	public String comingSoon(HttpServletRequest request, Model model) {
		String path = request.getRequestURI().substring(request.getContextPath().length());
		String[] screen = SCREENS.entrySet().stream().filter(e -> path.startsWith(e.getKey())).map(Map.Entry::getValue)
				.findFirst().orElse(new String[] { "이 화면", "index.html" });
		model.addAttribute("screenName", screen[0]);
		model.addAttribute("mockupUrl", MOCKUP + screen[1]);
		return "common/coming-soon";
	}

}
