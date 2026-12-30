package com.fashionmall.product;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.product.dto.ProductCard;
import com.fashionmall.product.dto.ProductSearch;
import com.fashionmall.product.service.SearchService;
import com.fashionmall.product.service.SearchService.Result;
import com.fashionmall.product.service.SearchService.Who;

/** 검색: 상품 찾기·검색 기록·최근·인기·연관 검색어 (테스트 DB 기초 데이터) */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SearchServiceTest {

	private static final String VISITOR = "11111111-2222-4333-8444-555555555555";

	@Autowired
	SearchService searchService;

	@Autowired
	JdbcTemplate jdbc;

	private static ProductSearch q(String q) {
		ProductSearch c = new ProductSearch();
		c.setQ(q);
		return c;
	}

	private static Who guest() {
		return new Who(null, VISITOR, "PC_WEB");
	}

	private int logs(String visitor) {
		return jdbc.queryForObject("SELECT COUNT(*) FROM search_log WHERE visitor_key = ?", Integer.class, visitor);
	}

	@Test
	void 검색어_정규화() {
		assertThat(SearchService.normalize("  Wool   Coat ")).isEqualTo("wool coat");
		assertThat(SearchService.normalize("   ")).isNull();
		assertThat(SearchService.normalize("가".repeat(80))).hasSize(SearchService.MAX_KEYWORD);
	}

	@Test
	void 상품_이름과_소재로_찾고_연관_검색어와_검색_기록() {
		Result r = searchService.search(q(" 울 "), guest(), "TYPED");
		assertThat(r.keyword()).isEqualTo("울");
		assertThat(r.page().getTotal()).isPositive();
		// 이름에 울이 없어도 소재가 울이면 나옴
		List<String> codes = r.page().getItems().stream().map(ProductCard::getProductCode).toList();
		List<String> woolByMaterial = jdbc.queryForList("""
				SELECT DISTINCT p.product_code FROM product p JOIN product_material pm ON pm.product_code = p.product_code
				  JOIN product_std_material sm ON sm.material_code = pm.material_code
				 WHERE sm.material_name LIKE '%울%' AND p.inspect_status = 'APPROVED' AND p.status = 'ACTIVE'""", String.class);
		assertThat(codes).containsAll(woolByMaterial);
		// 운영자 지정 먼저, 함께 검색 수 5 이상만 (울 슬랙스 3은 빠짐)
		assertThat(r.related()).containsExactly("울 재킷", "울 코트", "울 니트", "캐시미어");
		assertThat(r.popular()).isEmpty();

		Map<String, Object> row = jdbc.queryForMap("SELECT * FROM search_log WHERE visitor_key = ?", VISITOR);
		assertThat(row.get("keyword")).isEqualTo("울");
		assertThat(row.get("search_no")).isEqualTo(1);
		assertThat(row.get("result_count")).isEqualTo(r.page().getTotal());
		assertThat(row.get("member_id")).isNull();
		assertThat(row.get("created_by")).isEqualTo("GUEST");
		// 정렬·쪽만 바꾸면(in 없음) 남기지 않음
		ProductSearch sorted = q("울");
		sorted.setSort("low");
		searchService.search(sorted, guest(), null);
		assertThat(logs(VISITOR)).isEqualTo(1);
		// 쪽 주소는 검색 화면 주소
		assertThat(r.page().getSortLinks().get(1).getUrl()).startsWith("/search?q=");
	}

	@Test
	void 거르기를_걸면_결과가_줄고_카테고리_수는_검색어_기준() {
		Result all = searchService.search(q("블랙"), guest(), null);
		assertThat(all.categories()).isNotEmpty();
		assertThat(all.categories().stream().mapToInt(c -> c.productCount()).sum()).isEqualTo(all.page().getTotal());
		for (var c : all.categories()) {
			ProductSearch cond = q("블랙");
			cond.setCategory(c.categoryCode());
			Result r = searchService.search(cond, guest(), null);
			assertThat(r.page().getTotal()).isEqualTo(c.productCount());
			assertThat(r.categories()).isEqualTo(all.categories());
		}
		// 거르기 때문에 0개면 인기 검색어를 보여 주지 않음
		ProductSearch none = q("블랙");
		none.setPrice("90000000-");
		Result r = searchService.search(none, guest(), null);
		assertThat(r.page().getTotal()).isZero();
		assertThat(r.popular()).isEmpty();
	}

	@Test
	void 낱말마다_어딘가에_있어야_함() {
		Result both = searchService.search(q("블랙 코트"), guest(), "TYPED");
		assertThat(both.page().getItems()).extracting(ProductCard::getProductCode).contains("1000123");
		Result brand = searchService.search(q("ATELIER noon"), guest(), "TYPED");
		assertThat(brand.page().getItems()).isNotEmpty().allMatch(p -> "atelier-noon".equals(p.getBrandId()));
		// 와일드카드 문자는 글자 그대로
		assertThat(searchService.search(q("%"), guest(), "TYPED").page().getTotal()).isZero();
		assertThat(searchService.search(q("_"), guest(), "TYPED").page().getTotal()).isZero();
	}

	@Test
	void 결과가_없으면_인기_검색어() {
		Result r = searchService.search(q("없는검색어zz"), guest(), "TYPED");
		assertThat(r.page().getTotal()).isZero();
		assertThat(r.related()).isEmpty();
		assertThat(jdbc.queryForObject("SELECT result_count FROM search_log WHERE visitor_key = ?", Integer.class, VISITOR)).isZero();
		// 검색어가 비면 결과 없이 인기 검색어만, 기록 없음
		Result empty = searchService.search(q("  "), guest(), "TYPED");
		assertThat(empty.page()).isNull();
		assertThat(logs(VISITOR)).isEqualTo(1);
	}

	@Test
	void 최근_검색어_회원과_비회원() {
		searchService.search(q("코트"), guest(), "TYPED");
		searchService.search(q("니트"), guest(), "TYPED");
		searchService.search(q("코트"), guest(), "POPULAR");
		assertThat(searchService.suggest(null, VISITOR).recent()).containsExactly("코트", "니트");
		// 같은 브라우저에서 로그인한 회원의 검색은 비회원 최근 검색어에 보이지 않음
		searchService.search(q("가방"), new Who("hyunwoo88", VISITOR, "PC_WEB"), "TYPED");
		assertThat(searchService.suggest(null, VISITOR).recent()).containsExactly("코트", "니트");
		assertThat(searchService.suggest("hyunwoo88", VISITOR).recent()).first().isEqualTo("가방");
		assertThat(jdbc.queryForObject("SELECT MAX(search_no) FROM search_log WHERE visitor_key = ?", Integer.class, VISITOR)).isEqualTo(4);

		assertThat(searchService.deleteRecent(null, VISITOR, "코트").recent()).containsExactly("니트");
		assertThat(searchService.deleteRecent(null, VISITOR, null).recent()).isEmpty();
		assertThat(searchService.suggest("hyunwoo88", VISITOR).recent()).contains("가방");
		assertThat(searchService.suggest(null, null).recent()).isEmpty();
	}

	@Test
	void 연관_검색어_다시_계산() {
		String sql = "SELECT CONCAT(keyword, '>', related_keyword, '=', co_search_count, is_pinned, is_active) FROM search_related_keyword ORDER BY 1";
		List<String> seed = jdbc.queryForList(sql, String.class);
		// 기초 데이터 = 2026-12-01 기준 최근 30일 검색 기록에서 센 값
		searchService.recomputeRelated(LocalDateTime.of(2026, 12, 1, 0, 0));
		assertThat(jdbc.queryForList(sql, String.class)).isEqualTo(seed);

		// 연관 검색어를 눌러 이어진 검색은 세지 않음
		LocalDateTime t = LocalDateTime.of(2026, 11, 30, 20, 0);
		for (int i = 0; i < 3; i++) {
			String v = "aaaaaaaa-0000-4000-8000-00000000000" + i;
			jdbc.update("INSERT INTO search_log (visitor_key, search_no, keyword, result_count, search_input_type, search_channel, created_by, updated_by, created_at, updated_at) VALUES (?, 1, '트렌치', 1, 'TYPED', 'PC_WEB', 'GUEST', 'GUEST', ?, ?)", v, t, t);
			jdbc.update("INSERT INTO search_log (visitor_key, search_no, keyword, result_count, search_input_type, search_channel, created_by, updated_by, created_at, updated_at) VALUES (?, 2, '울 코트', 1, ?, 'PC_WEB', 'GUEST', 'GUEST', ?, ?)",
					v, i == 0 ? "RELATED" : "TYPED", t.plusMinutes(10), t.plusMinutes(10));
		}
		searchService.recomputeRelated(LocalDateTime.of(2026, 12, 1, 0, 0));
		assertThat(jdbc.queryForObject("SELECT co_search_count FROM search_related_keyword WHERE keyword = '트렌치' AND related_keyword = '울 코트'", Integer.class))
				.isEqualTo(3); // 기초 데이터 1 + 새로 2

		// 30일이 지나면 쌍이 사라짐: 운영자 지정·숨김 행만 수 0으로 남음
		searchService.recomputeRelated(LocalDateTime.of(2027, 1, 15, 0, 0));
		assertThat(jdbc.queryForList(sql, String.class)).containsExactly("스니커즈>나이키 스니커즈=0NN", "울>울 재킷=0YY");
	}

}
