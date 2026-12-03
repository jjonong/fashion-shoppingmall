package com.fashionmall.product;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.fashionmall.product.dto.ProductCard;
import com.fashionmall.product.dto.ProductDetailView;
import com.fashionmall.product.dto.ProductListPage;
import com.fashionmall.product.dto.ProductSearch;
import com.fashionmall.product.service.ProductService;

/** 상품 목록 검색·상품 상세 (기초 데이터: 상품 14개, 코트 1000123 = 컬러 2 × 사이즈 3) */
@SpringBootTest
class ProductServiceTest {

	@Autowired
	ProductService productService;

	@Test
	void 상위_카테고리는_하위_카테고리_상품까지() {
		ProductSearch c = new ProductSearch();
		c.setCategory("CLOTHING");
		ProductListPage page = productService.list(c);
		assertThat(page.getTotal()).isEqualTo(7);
		assertThat(page.getPath()).extracting("categoryCode").containsExactly("CLOTHING");
	}

	@Test
	void 낮은_가격순() {
		ProductSearch c = new ProductSearch();
		c.setSort("low");
		List<Long> prices = productService.list(c).getItems().stream().map(ProductCard::getSalePrice).toList();
		assertThat(prices).isSortedAccordingTo(Long::compare);
	}

	@Test
	void 색상_가격대_거르기() {
		ProductSearch c = new ProductSearch();
		c.setColor(List.of("BLACK"));
		c.setPrice(List.of("300000-"));
		assertThat(productService.list(c).getItems()).extracting("productCode").containsExactly("1000123");
	}

	@Test
	void 성별_거르기는_남녀공용_포함() {
		ProductSearch c = new ProductSearch();
		c.setGender("MEN");
		assertThat(productService.list(c).getItems()).isNotEmpty();
	}

	@Test
	void 상품_상세() {
		ProductDetailView v = productService.detail("1000123", false, false, null).orElseThrow();
		assertThat(v.getColors()).hasSize(2);
		assertThat(v.getSizes()).hasSize(3);
		assertThat(v.getCells()).hasSize(6);
		assertThat(v.getDiscountRate()).isEqualTo(20);
		assertThat(v.getPath()).extracting("categoryCode").containsExactly("CLOTHING", "OUTER", "COAT");
		assertThat(v.getDetailHtml()).contains("<h3>").contains("<img").doesNotContain("cdn.example.com");
		assertThat(v.getNoticeRows()).extracting("label").contains("제조연월", "세탁 방법 및 취급 시 주의사항");
	}

	@Test
	void 로그인_회원은_등급_적립률로_적립_예정_포인트() {
		ProductDetailView v = productService.detail("1000123", false, false, "jiwoo01").orElseThrow();
		assertThat(v.getPointAmount()).isPositive();
		assertThat(productService.detail("1000123", false, false, null).orElseThrow().getPointAmount()).isNull();
	}

	@Test
	void 없는_상품은_빈_값() {
		assertThat(productService.detail("9999999", false, false, null)).isEmpty();
	}
}
