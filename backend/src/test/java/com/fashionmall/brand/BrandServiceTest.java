package com.fashionmall.brand;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.brand.service.BrandService;
import com.fashionmall.brand.service.BrandService.BrandList;
import com.fashionmall.brand.service.BrandService.BrandPage;
import com.fashionmall.product.dto.CategoryCount;
import com.fashionmall.product.dto.ProductCard;
import com.fashionmall.product.dto.ProductSearch;

/** 브랜드 목록·브랜드관 (테스트 DB 기초 데이터: 운영 중 브랜드 6곳) */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class BrandServiceTest {

	@Autowired
	BrandService brandService;

	@Autowired
	JdbcTemplate jdbc;

	@Test
	void 브랜드_목록_유형_거르기와_미리_보기() {
		BrandList all = brandService.list(null, null);
		assertThat(all.total()).isEqualTo(6);
		assertThat(all.brands()).extracting(r -> r.brand().brandNameEn())
				.containsExactly("ATELIER NOON", "HARU BAG", "MAISON PORI", "MONO SHOES", "SORA STUDIO", "TREAD LAB");
		var noon = all.brands().get(0);
		assertThat(noon.productCount()).isEqualTo(15);
		assertThat(noon.preview()).hasSize(4).allMatch(p -> p.getImageUrl() != null);
		assertThat(noon.brand().initials()).isEqualTo("AN");
		assertThat(all.brands()).allMatch(r -> r.brand().logoUrl().equals("/brand/" + r.brand().brandId() + ".svg"));
		jdbc.update("UPDATE brand SET logo_url = 'https://cdn.example.com/x.png' WHERE brand_id = 'atelier-noon'");
		assertThat(brandService.list(null, null).brands().get(0).brand().logoUrl()).isNull(); // 다른 사이트 주소면 글자 로고
		assertThat(noon.brand().typeName()).isEqualTo("디자이너");

		BrandList imports = brandService.list("IMPORT", null);
		assertThat(imports.type()).isEqualTo("IMPORT");
		assertThat(imports.total()).isEqualTo(6);
		assertThat(imports.brands()).extracting(r -> r.brand().brandId()).containsExactly("haru-bag");
		assertThat(brandService.list("WRONG", null).type()).isNull();
		// 찜 표시
		assertThat(brandService.list(null, "haeun21").brands()).anyMatch(r -> r.brand().liked());
	}

	@Test
	void 일시_중지_브랜드는_목록에서_빠지고_브랜드관_없음() {
		jdbc.update("UPDATE brand SET status = 'PAUSED' WHERE brand_id = 'tread-lab'");
		assertThat(brandService.list(null, null).brands()).noneMatch(r -> r.brand().brandId().equals("tread-lab"));
		assertThat(brandService.page("tread-lab", new ProductSearch(), null)).isEmpty();
		assertThat(brandService.page("no-such", new ProductSearch(), null)).isEmpty();
	}

	@Test
	void 브랜드관_카테고리_정렬_배너() {
		BrandPage p = brandService.page("atelier-noon", new ProductSearch(), null).orElseThrow();
		assertThat(p.productTotal()).isEqualTo(15);
		assertThat(p.categories()).extracting(CategoryCount::productCount).allMatch(n -> n > 0);
		assertThat(p.products().getItems()).hasSize(15).allMatch(c -> "atelier-noon".equals(c.getBrandId()));
		assertThat(p.bannerUrl()).startsWith("https://images.unsplash.com/");
		assertThat(p.shipping().baseShippingFee()).isEqualTo(3000L);
		assertThat(p.products().getSortLinks().get(0).getUrl()).startsWith("/brands/atelier-noon");

		String coat = p.categories().stream().filter(x -> x.categoryName().equals("코트")).findFirst().orElseThrow().categoryCode();
		ProductSearch c = new ProductSearch();
		c.setCategory(coat);
		c.setSort("low");
		BrandPage coats = brandService.page("atelier-noon", c, null).orElseThrow();
		assertThat(coats.productTotal()).isEqualTo(15);
		assertThat(coats.products().getItems()).extracting(ProductCard::getProductCode).containsExactly("1000123");
		// 이 브랜드에 상품이 없는 카테고리는 전체로
		ProductSearch other = new ProductSearch();
		other.setCategory("SNEAKERS");
		assertThat(brandService.page("atelier-noon", other, null).orElseThrow().products().getTotal()).isEqualTo(15);
		// 배너 이미지가 없는 브랜드는 배너 없음
		assertThat(brandService.page("tread-lab", new ProductSearch(), null).orElseThrow().bannerUrl()).isNull();
	}

}
