package com.fashionmall.product;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.product.dto.LikeResult;
import com.fashionmall.product.service.ProductLikeService;
import com.fashionmall.product.service.ProductService;

/** 상품 찜: 기초 데이터에서 코트(1000123)는 jiwoo01·minseo22가 찜해 찜 수 2 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ProductLikeServiceTest {

	@Autowired
	ProductLikeService likeService;

	@Autowired
	ProductService productService;

	@Autowired
	JdbcTemplate jdbc;

	@Test
	void 찜하면_찜_행과_찜_수가_함께_바뀌고_두_번_눌러도_한_번() {
		assertThat(likeService.setLike("hyunwoo88", "1000123", true)).contains(new LikeResult(true, 3));
		assertThat(likeService.setLike("hyunwoo88", "1000123", true)).contains(new LikeResult(true, 3)); // 이미 찜함
		assertThat(jdbc.queryForObject("SELECT liked_price = (SELECT sale_price FROM product WHERE product_code = '1000123') "
				+ "FROM product_like WHERE member_id = 'hyunwoo88' AND product_code = '1000123'", Boolean.class)).isTrue();
		assertThat(productService.detail("1000123", false, false, "hyunwoo88").orElseThrow().isLiked()).isTrue();
		assertThat(productService.detail("1000123", false, false, null).orElseThrow().isLiked()).isFalse();

		assertThat(likeService.setLike("hyunwoo88", "1000123", false)).contains(new LikeResult(false, 2));
		assertThat(likeService.setLike("hyunwoo88", "1000123", false)).contains(new LikeResult(false, 2)); // 이미 해제
		assertThat(productService.detail("1000123", false, false, "hyunwoo88").orElseThrow().isLiked()).isFalse();
	}

	@Test
	void 고객에게_보이지_않는_상품은_찜할_수_없다() {
		jdbc.update("UPDATE product SET status = 'PAUSED' WHERE product_code = '1000601'"); // 판매 일시 중지(롤백됨)
		assertThat(likeService.setLike("hyunwoo88", "1000601", true)).isEmpty();
		assertThat(likeService.setLike("hyunwoo88", "9999999", true)).isEmpty();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM product_like WHERE member_id = 'hyunwoo88' AND product_code = '1000601'",
				Integer.class)).isZero();
	}

	@Test
	void 목록과_메인_카드에_내가_찜한_상품이_표시된다() {
		// 기초 데이터: jiwoo01은 1000123·1000125를 찜함
		var all = new com.fashionmall.product.dto.ProductSearch();
		all.setSize(100);
		var cards = productService.list(all, "jiwoo01").getItems();
		assertThat(cards).filteredOn(c -> c.isLiked()).extracting(c -> c.getProductCode()).containsExactlyInAnyOrder("1000123", "1000125");
		assertThat(productService.list(new com.fashionmall.product.dto.ProductSearch(), null).getItems()).noneMatch(c -> c.isLiked());
		likeService.setLike("jiwoo01", "1000309", true); // 최근 상품(레더 스트랩 시계)
		assertThat(productService.newArrivals(10, "jiwoo01")).filteredOn(c -> c.isLiked()).extracting(c -> c.getProductCode()).containsExactly("1000309");
	}
}
