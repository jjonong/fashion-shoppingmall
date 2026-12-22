package com.fashionmall.brand.web;

import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;

import org.springframework.core.io.FileSystemResource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.fashionmall.brand.dto.PartnerProductForm;
import com.fashionmall.brand.dto.PartnerProductView;
import com.fashionmall.brand.service.PartnerException;
import com.fashionmall.brand.service.PartnerProductService;
import com.fashionmall.common.upload.ImageFileStore;
import com.fashionmall.common.upload.ProductPhotoStore;
import com.fashionmall.common.web.ApiError;

/**
 * 브랜드 관리자 센터 상품 관리·등록·수정 API. 사진 올리기는 multipart라 다른 사이트의 폼이 보내지 못하게 X-Requested-With 머리글을 요구한다.
 * 올린 상품 사진 파일 주소(/api/files/products/...)는 고객 화면에서도 쓰여 로그인 없이 읽는다.
 */
@RestController
public class PartnerProductApiController {

	private final PartnerProductService service;
	private final ProductPhotoStore store;

	public PartnerProductApiController(PartnerProductService service, ProductPhotoStore store) {
		this.service = service;
		this.store = store;
	}

	public record StatusBody(String status) {
	}

	public record InspectBody(Boolean approve, String reason) {
	}

	@GetMapping("/api/partner/products")
	public PartnerProductView.Page products(@RequestAttribute(PartnerInterceptor.USER_ATTR) PartnerUser user,
			@RequestParam(required = false) String brand, @RequestParam(required = false) String inspect,
			@RequestParam(required = false) String q, @RequestParam(defaultValue = "1") String page) {
		int p;
		try {
			p = Integer.parseInt(page);
		} catch (NumberFormatException e) {
			p = 1;
		}
		return service.products(user, brand, inspect, q, p);
	}

	@GetMapping("/api/partner/products/form")
	public PartnerProductView.FormRefs form(@RequestAttribute(PartnerInterceptor.USER_ATTR) PartnerUser user) {
		return service.refs(user);
	}

	@GetMapping("/api/partner/products/{productCode}")
	public PartnerProductView.Edit edit(@RequestAttribute(PartnerInterceptor.USER_ATTR) PartnerUser user, @PathVariable String productCode) {
		return service.edit(user, productCode);
	}

	@PostMapping("/api/partner/products")
	public PartnerProductView.Saved create(@RequestAttribute(PartnerInterceptor.USER_ATTR) PartnerUser user,
			@RequestBody PartnerProductForm form) {
		return service.create(user, form);
	}

	@PostMapping("/api/partner/products/{productCode}")
	public PartnerProductView.Saved update(@RequestAttribute(PartnerInterceptor.USER_ATTR) PartnerUser user, @PathVariable String productCode,
			@RequestBody PartnerProductForm form) {
		return service.update(user, productCode, form);
	}

	@PostMapping("/api/partner/products/{productCode}/status")
	public Map<String, Object> status(@RequestAttribute(PartnerInterceptor.USER_ATTR) PartnerUser user, @PathVariable String productCode,
			@RequestBody StatusBody body) {
		service.setStatus(user, productCode, body == null ? null : body.status());
		return Map.of("ok", true);
	}

	/** 연습용 운영자 검수 (운영자 페이지를 만들면 그쪽으로 옮김) */
	@PostMapping("/api/partner/products/{productCode}/demo-inspect")
	public Map<String, Object> demoInspect(@RequestAttribute(PartnerInterceptor.USER_ATTR) PartnerUser user, @PathVariable String productCode,
			@RequestBody InspectBody body) {
		service.demoInspect(user, productCode, body != null && Boolean.TRUE.equals(body.approve()), body == null ? null : body.reason());
		return Map.of("ok", true);
	}

	@PostMapping("/api/partner/images")
	public ResponseEntity<?> upload(@RequestAttribute(PartnerInterceptor.USER_ATTR) PartnerUser user,
			@RequestHeader(name = "X-Requested-With", required = false) String requestedWith,
			@RequestPart(name = "file", required = false) MultipartFile file) {
		if (!"fetch".equals(requestedWith)) {
			return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiError.of("허용하지 않은 요청입니다."));
		}
		try {
			return ResponseEntity.ok(Map.of("url", service.upload(file)));
		} catch (ImageFileStore.PhotoException e) {
			return ResponseEntity.badRequest().body(ApiError.of(e.getMessage()));
		}
	}

	@GetMapping("/api/files/products/{folder}/{name}")
	public ResponseEntity<?> photo(@PathVariable String folder, @PathVariable String name) {
		Path p = store.find(folder, name).orElse(null);
		if (p == null) {
			return ResponseEntity.notFound().build();
		}
		return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG).cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic())
				.header("X-Content-Type-Options", "nosniff").body(new FileSystemResource(p));
	}

	@ExceptionHandler(PartnerException.NotFound.class)
	public ResponseEntity<ApiError> notFound(PartnerException e) {
		return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiError.of(e.getMessage()));
	}

	@ExceptionHandler(PartnerException.class)
	public ResponseEntity<ApiError> badRequest(PartnerException e) {
		return ResponseEntity.badRequest().body(ApiError.of(e.getMessage()));
	}
}
