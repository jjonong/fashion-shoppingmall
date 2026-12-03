package com.fashionmall.main;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.fashionmall.brand.domain.Brand;
import com.fashionmall.brand.repository.BrandRepository;
import com.fashionmall.common.photo.DemoPhotos;
import com.fashionmall.product.domain.ProductCategory;
import com.fashionmall.product.dto.ProductCard;
import com.fashionmall.product.service.CategoryTree;
import com.fashionmall.product.service.ProductService;

/** 메인: 브랜드 슬라이드, 신상품, BEST(품목 탭), 브랜드 */
@Controller
public class MainController {

	private static final Map<String, String> BRAND_TYPE = Map.of("DESIGNER", "DESIGNER BRAND", "OWN", "OWN BRAND", "IMPORT", "IMPORT BRAND");

	private final ProductService productService;
	private final BrandRepository brandRepository;
	private final DemoPhotos photos;

	public MainController(ProductService productService, BrandRepository brandRepository, DemoPhotos photos) {
		this.productService = productService;
		this.brandRepository = brandRepository;
		this.photos = photos;
	}

	@GetMapping("/")
	public String main(Model model) {
		List<Brand> brands = brandRepository.findActiveOrderByLike();
		List<MainSlide> slides = new ArrayList<>();
		for (Brand b : brands) {
			if (b.getBannerImageUrl() != null && slides.size() < 3) {
				slides.add(new MainSlide(b.getBrandId(), BRAND_TYPE.get(b.getBrandType()), b.getBrandNameEn(), b.getDescription(), photos.hero(slides.size(), 1920, 720)));
			}
		}
		List<ProductCard> best = productService.best();
		// BEST 탭: 상품이 있는 최상위 카테고리(품목)만
		CategoryTree tree = productService.categoryTree();
		Set<String> used = new LinkedHashSet<>(best.stream().map(ProductCard::getRootCategory).toList());
		List<ProductCategory> tabs = tree.roots().stream().filter(c -> used.contains(c.getCategoryCode())).toList();

		model.addAttribute("slides", slides);
		model.addAttribute("newArrivals", productService.newArrivals(5));
		model.addAttribute("best", best);
		model.addAttribute("bestTabs", tabs);
		model.addAttribute("brands", brands);
		return "main";
	}
}
