package com.fashionmall.admin.web;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.fashionmall.admin.dto.AdminCatalogView;
import com.fashionmall.admin.dto.AdminStatView;
import com.fashionmall.admin.service.AdminCatalogService;
import com.fashionmall.admin.service.AdminException;
import com.fashionmall.admin.service.AdminStatService;
import com.fashionmall.visit.StayService;
import com.fashionmall.visit.StayView;
import com.fashionmall.common.web.ApiError;

/** 운영자 상품 관리(목록·카테고리·재고·재입고 신청)와 통계 API */
@RestController
@RequestMapping("/api/admin")
public class AdminCatalogApiController {

	private static final String USER = AdminInterceptor.USER_ATTR;

	private final AdminCatalogService catalog;
	private final AdminStatService stats;
	private final StayService stays;

	public AdminCatalogApiController(AdminCatalogService catalog, AdminStatService stats, StayService stays) {
		this.stays = stays;
		this.catalog = catalog;
		this.stats = stats;
	}

	public record Done(String message) {
	}

	@AdminAllow("PRODUCT_INSPECT")
	@GetMapping("/goods")
	public AdminCatalogView.GoodsPage goods(@RequestParam(required = false) String state, @RequestParam(required = false) String q,
			@RequestParam(required = false) String brand, @RequestParam(required = false) String category, @RequestParam(defaultValue = "1") int page) {
		return catalog.goods(state, q, brand, category, page);
	}

	@AdminAllow("PRODUCT_INSPECT")
	@GetMapping("/stocks")
	public AdminCatalogView.StockPage stocks(@RequestParam(required = false) String state, @RequestParam(required = false) String q,
			@RequestParam(required = false) String brand, @RequestParam(defaultValue = "1") int page) {
		return catalog.stocks(state, q, brand, page);
	}

	@AdminAllow("PRODUCT_INSPECT")
	@GetMapping("/stocks/{productCode}/{optionNo}")
	public List<AdminCatalogView.StockHistory> stockHistories(@RequestAttribute(USER) AdminPrincipal me, @PathVariable String productCode,
			@PathVariable int optionNo) {
		return catalog.stockHistories(me, productCode, optionNo);
	}

	@AdminAllow("PRODUCT_INSPECT")
	@GetMapping("/restocks")
	public AdminCatalogView.RestockPage restocks(@RequestParam(required = false) String state, @RequestParam(required = false) String q,
			@RequestParam(defaultValue = "1") int page) {
		return catalog.restocks(state, q, page);
	}

	@AdminAllow("PRODUCT_INSPECT")
	@GetMapping("/categories")
	public AdminCatalogView.CategoryPage categories() {
		return catalog.categories();
	}

	@AdminAllow("PRODUCT_INSPECT")
	@PostMapping("/categories")
	public Done addCategory(@RequestAttribute(USER) AdminPrincipal me, @RequestBody AdminCatalogView.CategoryBody b) {
		return new Done(catalog.addCategory(me, b));
	}

	@AdminAllow("PRODUCT_INSPECT")
	@PostMapping("/categories/{code}")
	public Done editCategory(@RequestAttribute(USER) AdminPrincipal me, @PathVariable String code, @RequestBody AdminCatalogView.CategoryBody b) {
		return new Done(catalog.editCategory(me, code, b));
	}

	// ===== 통계 =====

	@AdminAllow("ORDER_MANAGE")
	@GetMapping("/stats/sales")
	public AdminStatView.Sales sales(@RequestParam(required = false) String ym) {
		return stats.sales(ym);
	}

	@AdminAllow("ORDER_MANAGE")
	@GetMapping("/stats/ranking")
	public AdminStatView.Ranking ranking(@RequestParam(required = false) String group, @RequestParam(defaultValue = "30") int days,
			@RequestParam(required = false) String sort) {
		return stats.ranking(group, days, sort);
	}

	/** 오래 본 상품(STAY)·관심은 높지만 판매가 적은 상품(MISS) */
	@AdminAllow("ORDER_MANAGE")
	@GetMapping("/stats/stay")
	public StayView.Products stay(@RequestParam(required = false) String group, @RequestParam(defaultValue = "30") int days,
			@RequestParam(required = false) String sort) {
		return stays.products(null, group, days, sort);
	}

	/** 사람을 알 수 없는 개수라 모든 운영자에게 (대시보드 그래프와 같음) */
	@AdminAllow(AdminAllow.ANY)
	@GetMapping("/stats/visits")
	public AdminStatView.Visits visits(@RequestParam(required = false) String ym) {
		return stats.visits(ym);
	}

	@AdminAllow(AdminAllow.ANY)
	@GetMapping("/stats/keywords")
	public AdminStatView.Keywords keywords(@RequestParam(defaultValue = "30") int days) {
		return stats.keywords(days);
	}

	@ExceptionHandler(AdminException.NotFound.class)
	public ResponseEntity<ApiError> notFound(AdminException.NotFound e) {
		return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiError.of(e.getMessage()));
	}

	@ExceptionHandler(AdminException.class)
	public ResponseEntity<ApiError> badRequest(AdminException e) {
		return ResponseEntity.badRequest().body(ApiError.of(e.getMessage()));
	}
}
