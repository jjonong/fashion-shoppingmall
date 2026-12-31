package com.fashionmall.product;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.common.web.Row;
import com.fashionmall.product.dto.OptionCell;
import com.fashionmall.product.dto.ProductCard;
import com.fashionmall.product.dto.ProductDetailView;
import com.fashionmall.product.dto.ProductListPage;
import com.fashionmall.product.dto.ProductSearch;
import com.fashionmall.product.mapper.ProductMapper;
import com.fashionmall.product.service.ProductService;

/**
 * 상품 목록·상세: 테스트 DB의 기초 데이터(상품 66개, 모두 검수 승인·판매 중)로 확인하고 롤백.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ProductServiceTest {

	@Autowired
	ProductService productService;

	@Autowired
	JdbcTemplate jdbc;
	@Autowired
	SqlSessionFactory sessions;

	private static ProductSearch search() {
		ProductSearch s = new ProductSearch();
		s.setSize(100); // 한 쪽에 모두
		return s;
	}

	private List<String> codes(ProductSearch cond) {
		return productService.list(cond).getItems().stream().map(ProductCard::getProductCode).toList();
	}

	@Test
	void 검색어는_바인딩하고_목록에_없는_정렬은_기본_SQL을_쓴다() {
		var statement = sessions.getConfiguration().getMappedStatement(ProductMapper.class.getName() + ".searchProducts");
		ProductSearch c = search();
		c.setQ("코트");
		var params = Map.of("c", c, "now", LocalDateTime.now());
		var baseline = statement.getBoundSql(params);

		String name = "O'Neil_100%";
		jdbc.update("UPDATE product SET product_name = ? WHERE product_code = '1000123'", name);
		jdbc.update("UPDATE product SET product_name = ? WHERE product_code = '1000126'", "O'NeilA1000");
		c.setQ(name);
		c.setSort("unlistedSort");
		var bound = statement.getBoundSql(params);
		assertThat(bound.getSql()).isEqualTo(baseline.getSql()).doesNotContain(name, c.getSort());
		assertThat(bound.getParameterMappings()).hasSameSizeAs(baseline.getParameterMappings());
		assertThat(codes(c)).containsExactly("1000123");
	}

	@Test
	void 전체_목록은_신상품순() {
		ProductListPage page = productService.list(search());
		assertThat(page.getTotal()).isEqualTo(66);
		assertThat(page.getItems()).hasSize(66);
		assertThat(page.getItems().get(0).getProductCode()).isEqualTo("1000133"); // 롱 원피스, 판매 시작 2026-12-12
		assertThat(page.getItems().get(65).getProductCode()).isEqualTo("1000123"); // 2026-09-01, 같은 시각이면 상품 코드 큰 순이라 1000124 다음
		ProductCard coat = page.getItems().stream().filter(c -> c.getProductCode().equals("1000123")).findFirst().orElseThrow();
		assertThat(coat.getBrandNameEn()).isNotBlank();
		assertThat(coat.getDiscountRate()).isEqualTo(20); // 498,000 → 398,000
		assertThat(coat.isExclusive()).isTrue();
		assertThat(coat.getReviewCount()).isEqualTo(11);
		assertThat(coat.getBgColor()).startsWith("#");
		assertThat(coat.getRootCategory()).isEqualTo("CLOTHING");
		assertThat(coat.getImageUrl()).startsWith("https://images.unsplash.com/");
	}

	@Test
	void 카테고리_메뉴는_전체_트리이고_지금_카테고리의_상위만_펼쳐_둔다() {
		ProductSearch c = search();
		c.setCategory("OUTER");
		c.setColor(java.util.List.of("BLACK"));
		var nav = productService.list(c).getCategoryNav();
		assertThat(nav).extracting("label").containsExactly("전체", "의류", "신발", "가방", "잡화");
		var clothing = nav.get(1);
		assertThat(clothing.open()).isTrue();
		assertThat(clothing.on()).isFalse();
		var outer = clothing.children().stream().filter(n -> n.code().equals("OUTER")).findFirst().orElseThrow();
		assertThat(outer.on()).isTrue();
		assertThat(outer.open()).isTrue();
		assertThat(outer.children()).extracting("code").containsExactly("COAT", "TRENCH_COAT", "JACKET", "JUMPER", "PADDING", "VEST"); // 정렬 순서
		assertThat(outer.children().get(0).open()).isFalse(); // 3단계는 하위가 없어 펼칠 것 없음
		assertThat(nav.get(2).open()).isFalse(); // 신발은 접혀 있지만 하위는 담겨 있음
		assertThat(nav.get(2).children()).extracting("code").contains("SNEAKERS", "BOOTS");
		// 다른 거르기 조건은 주소에 그대로
		assertThat(outer.children().get(0).url()).contains("color=BLACK").contains("category=");
	}

	@Test
	void 가격_슬라이더_양_끝은_가격을_뺀_조건의_최저_최고가를_만원_단위로() {
		ProductSearch c = search();
		var all = productService.list(c).getPriceBounds();
		assertThat(all.min()).isEqualTo(30000L); // 티셔츠 35,000 내림
		assertThat(all.max()).isEqualTo(400000L); // 398,000 올림

		c.setCategory("OUTER"); // 베스트 149,000 ~ 코트 398,000
		c.setPrice("300000-");
		var page = productService.list(c);
		assertThat(page.getTotal()).isEqualTo(1);
		assertThat(page.getPriceBounds().min()).isEqualTo(140000L); // 가격 조건을 걸어도 범위는 그대로
		assertThat(page.getPriceBounds().max()).isEqualTo(400000L);
		assertThat(page.getCond().isFiltered()).isTrue();

		c = search();
		c.setMaterial(List.of("NOPE"));
		assertThat(productService.list(c).getPriceBounds().min()).isNull(); // 맞는 상품이 없으면 비움
	}

	@Test
	void 카테고리는_하위_카테고리까지_포함한다() {
		ProductSearch c = search();
		c.setCategory("CLOTHING");
		ProductListPage page = productService.list(c);
		assertThat(page.getTotal()).isEqualTo(24);
		assertThat(page.getTitle()).isEqualTo("의류");

		c = search();
		c.setCategory("OUTER");
		assertThat(codes(c)).containsExactlyInAnyOrder("1000123", "1000125", "1000127", "1000128", "1000404", "1000602");
		assertThat(productService.list(c).getPath()).extracting("categoryCode").containsExactly("CLOTHING", "OUTER");

		c = search();
		c.setCategory("NOPE");
		assertThat(productService.list(c).getCategoryNav().get(0).on()).isTrue(); // "전체"
		c.setCategory("NOPE");
		assertThat(productService.list(c).getTotal()).isEqualTo(66); // 없는 카테고리는 전체로
	}

	@Test
	void 성별은_남녀공용을_양쪽에_보여준다() {
		ProductSearch c = search();
		c.setGender("MEN");
		assertThat(productService.list(c).getTotal()).isEqualTo(31); // 남성 7 + 남녀공용 24
		assertThat(codes(c)).contains("1000502", "1000403", "1000202", "1000126", "1000201", "1000404").doesNotContain("1000123");
		c.setGender("WOMEN");
		assertThat(productService.list(c).getTotal()).isEqualTo(58); // 여성 34 + 남녀공용 24
	}

	@Test
	void 색상_소재_가격대_단독으로_거른다() {
		ProductSearch c = search();
		c.setColor(List.of("BLACK"));
		assertThat(productService.list(c).getTotal()).isEqualTo(43);

		c = search();
		c.setMaterial(List.of("CASHMERE"));
		assertThat(codes(c)).containsExactlyInAnyOrder("1000123", "1000130", "1000137"); // 코트·가디건·머플러

		c = search();
		c.setPrice("-100000");
		assertThat(productService.list(c).getTotal()).isEqualTo(21);
		assertThat(codes(c)).contains("1000124", "1000126", "1000603").allMatch(x -> !x.equals("1000123"));
		c.setPrice("239000-269000"); // 양 끝 포함
		assertThat(codes(c)).containsExactlyInAnyOrder("1000501", "1000125", "1000502", "1000127", "1000504");
		c.setPrice("269000-239000"); // 최소가 더 크면 바꿈
		assertThat(codes(c)).containsExactlyInAnyOrder("1000501", "1000125", "1000502", "1000127", "1000504");
		c.setPrice("300000-");
		assertThat(codes(c)).containsExactlyInAnyOrder("1000123", "1000305", "1000503");
		for (String wrong : new String[] { "abc", "1-2-3", "-", "" }) { // 틀린 형식은 버림
			c.setPrice(wrong);
			assertThat(productService.list(c).getTotal()).isEqualTo(66);
		}

		c = search();
		c.setExclusive("Y");
		assertThat(codes(c)).containsExactlyInAnyOrder("1000123", "1000132", "1000304", "1000307", "1000505", "1000603", "1000613");

		c = search();
		c.setColor(List.of("BLACK"));
		c.setCategory("BAG");
		assertThat(codes(c)).containsExactlyInAnyOrder("1000301", "1000302", "1000303", "1000304", "1000305", "1000306", "1000601", "1000604", "1000606");
	}

	@Test
	void 정렬과_쪽_나누기() {
		ProductSearch c = search();
		c.setSort("low");
		assertThat(codes(c).get(0)).isEqualTo("1000603"); // 티셔츠 35,000
		c.setSort("high");
		assertThat(codes(c).get(0)).isEqualTo("1000123");
		c.setSort("review");
		assertThat(codes(c).get(0)).isEqualTo("1000123");
		c.setSort("popular"); // 찜 2개 중 판매 시작이 늦은 순, 같으면 상품 코드 큰 순
		assertThat(codes(c).get(0)).isEqualTo("1000501");
		c.setSort("DROP TABLE");
		assertThat(productService.list(c).getCond().getSort()).isEqualTo("new");

		c = search();
		c.setSize(20);
		c.setPage(4);
		ProductListPage page = productService.list(c);
		assertThat(page.getItems()).hasSize(6); // 66 = 20 × 3 + 6
		assertThat(page.getPageLinks()).hasSize(4);
		c.setPage(99); // 마지막 쪽으로
		assertThat(productService.list(c).getCond().getPage()).isEqualTo(4);
		c.setSize(100000);
		assertThat(productService.list(c).getCond().getSize()).isEqualTo(100);
	}

	@Test
	void 고객에게_보이지_않는_상품은_목록과_상세에서_빠진다() {
		// 검수 대기
		jdbc.update("UPDATE product SET inspect_status = 'PENDING', inspect_approved_at = NULL WHERE product_code = '1000601'");
		// 판매 중지
		jdbc.update("UPDATE product SET status = 'PAUSED' WHERE product_code = '1000302'");
		// 판매 시작 전
		jdbc.update("UPDATE product SET sale_started_at = '2999-01-01' WHERE product_code = '1000202'");
		// 판매 종료: 목록에서는 빠지고 상세는 보임(구매만 막음)
		jdbc.update("UPDATE product SET status = 'ENDED', ended_at = NOW() WHERE product_code = '1000201'");
		// 브랜드 일시 중지: 목록에서 빠짐
		jdbc.update("UPDATE brand SET status = 'PAUSED' WHERE brand_id = 'tread-lab'");

		assertThat(codes(search())).doesNotContain("1000601", "1000302", "1000202", "1000201", "1000501", "1000502", "1000510").hasSize(52); // 66 − 4 − 트레드 랩 10
		assertThat(productService.detail("1000601", false, false, null)).isEmpty();
		assertThat(productService.detail("1000302", false, false, null)).isEmpty();
		assertThat(productService.detail("1000202", false, false, null)).isEmpty();
		assertThat(productService.detail("1000201", false, false, null)).isPresent();
		assertThat(productService.detail("9999999", false, false, null)).isEmpty();
	}

	@Test
	void 상품_상세는_옵션_재고_사이즈_고시_판매자를_모은다() {
		ProductDetailView v = productService.detail("1000123", false, false, null).orElseThrow();
		assertThat(v.getBrand().getBrandId()).isEqualTo("atelier-noon");
		assertThat(v.getPath()).extracting("categoryCode").containsExactly("CLOTHING", "OUTER", "COAT");
		assertThat(v.getColors()).hasSize(2);
		assertThat(v.getSizes()).hasSize(3);
		assertThat(v.getCells()).hasSize(6).allMatch(OptionCell::isOnSale);
		assertThat(v.getGalleryImages()).hasSize(3);
		assertThat(v.getDetailHtml()).isNotBlank().doesNotContain("<script");
		assertThat(v.getMeasureItems()).isNotEmpty();
		assertThat(v.getSizeRows()).hasSize(3);
		assertThat(v.getMaterials()).isNotEmpty();
		assertThat(v.getNoticeRows()).extracting(Row::getLabel).contains("세탁 방법 및 취급 시 주의사항", "제조연월");
		assertThat(v.getSellerRows()).extracting(Row::getLabel).contains("상호", "사업자등록번호");
		assertThat(v.getShippingRows()).extracting(Row::getLabel).contains("배송비", "반품 배송비");
		assertThat(v.getPointAmount()).isNull();
		assertThat(v.getPointNote()).startsWith("회원 등급별");
	}

	@Test
	void 세탁_기호가_없는_가방은_고시의_취급_시_주의사항을_관리_방법으로() {
		ProductDetailView bag = productService.detail("1000301", false, false, null).orElseThrow();
		assertThat(bag.getCares()).isEmpty();
		assertThat(bag.getCareNote()).contains("마른 천");
		assertThat(productService.detail("1000123", false, false, null).orElseThrow().getCares()).hasSize(5);
	}

	@Test
	void 품절_옵션은_고를_수_없고_처음_고른_사이즈는_재고_있는_사이즈() {
		jdbc.update("UPDATE product_option_stock SET stock_qty = 0 WHERE product_code = '1000123' AND option_no = 1");
		ProductDetailView v = productService.detail("1000123", false, false, null).orElseThrow();
		OptionCell first = v.getCells().stream().filter(c -> c.getOptionNo() == 1).findFirst().orElseThrow();
		assertThat(first.isOnSale()).isFalse();
		assertThat(first.getStockQty()).isZero();
		assertThat(v.getSelectedColorNo()).isEqualTo(1);
		assertThat(v.getSelectedSizeNo()).isEqualTo(2);
	}

	@Test
	void 로그인_회원은_등급_적립률로_적립_예정_포인트를_본다() {
		ProductDetailView v = productService.detail("1000123", false, false, "jiwoo01").orElseThrow();
		assertThat(v.getPointAmount()).isEqualTo(3980L); // 398,000원 × BLUE 1%
		assertThat(v.getPointNote()).contains("BLUE");
	}
}
