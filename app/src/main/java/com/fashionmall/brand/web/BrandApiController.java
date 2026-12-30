package com.fashionmall.brand.web;

import java.nio.file.Path;
import java.time.Duration;

import org.springframework.core.io.FileSystemResource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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

import com.fashionmall.brand.service.BrandService;
import com.fashionmall.common.upload.BrandLogoStore;
import com.fashionmall.common.web.PageData;
import com.fashionmall.member.web.LoginMember;
import com.fashionmall.product.dto.ProductSearch;

/** 브랜드 목록·브랜드관 API (화면 frontend/src/pages/Brands.jsx·BrandHome.jsx). 브랜드 찜은 BenefitApiController */
@RestController
public class BrandApiController {

	private final BrandService brandService;
	private final BrandLogoStore logos;

	public BrandApiController(BrandService brandService, BrandLogoStore logos) {
		this.brandService = brandService;
		this.logos = logos;
	}

	@InitBinder("cond")
	void allowedFields(WebDataBinder binder) {
		binder.setAllowedFields("category", "sort", "page");
	}

	/** 브랜드 목록: /api/brands?type=DESIGNER */
	@GetMapping("/api/brands")
	public PageData<BrandService.BrandList> list(@RequestParam(required = false) String type,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		return PageData.of(brandService.list(type, login == null ? null : login.getMemberId()));
	}

	/** 브랜드관: /api/brands/atelier-noon?category=COAT&sort=low&page=2. 운영 중이 아니면 404 */
	@GetMapping("/api/brands/{brandId}")
	public PageData<BrandService.BrandPage> page(@PathVariable String brandId, @ModelAttribute("cond") ProductSearch cond,
			BindingResult ignored, @SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		return PageData.of(brandService.page(brandId, cond, login == null ? null : login.getMemberId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "운영하지 않는 브랜드입니다.")));
	}

	/** 운영자가 올린 브랜드 로고 파일 */
	@GetMapping("/api/files/brands/{folder}/{name}")
	public ResponseEntity<?> logo(@PathVariable String folder, @PathVariable String name) {
		Path p = logos.find(folder, name).orElse(null);
		if (p == null) {
			return ResponseEntity.notFound().build();
		}
		return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG).cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic())
				.header("X-Content-Type-Options", "nosniff").body(new FileSystemResource(p));
	}

}
