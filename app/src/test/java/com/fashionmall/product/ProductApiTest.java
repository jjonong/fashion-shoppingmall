package com.fashionmall.product;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.member.web.LoginMember;

/** 메인·상품 목록·상품 상세 API: 화면(React)이 받는 JSON */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ProductApiTest {

	@Autowired
	MockMvc mvc;

	@Test
	void 메인은_신상품_10개와_사진_작가() throws Exception {
		mvc.perform(get("/api/main")).andExpect(jsonPath("$.data.newArrivals.length()").value(10))
				.andExpect(jsonPath("$.photoCredits.length()").isNumber());
	}

	@Test
	void 목록은_주소_파라미터로_거르고_틀린_값은_기본값으로() throws Exception {
		mvc.perform(get("/api/products").param("category", "OUTER").param("color", "BLACK"))
				.andExpect(jsonPath("$.data.total").value(1))
				.andExpect(jsonPath("$.data.items[0].productCode").value("1000123"))
				.andExpect(jsonPath("$.data.categoryNav[1].open").value(true))
				.andExpect(jsonPath("$.data.priceBounds.min").isNumber())
				.andExpect(jsonPath("$.data.prices[0][1]").value("~5만"))
				.andExpect(jsonPath("$.data.categoryNav[1].children[0].label").isString());
		mvc.perform(get("/api/products").param("page", "abc").param("size", "100000")).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.total").value(14)).andExpect(jsonPath("$.data.cond.size").value(40));
	}

	@Test
	void 상세는_보이지_않는_상품이면_404() throws Exception {
		mvc.perform(get("/api/products/1000123")).andExpect(jsonPath("$.data.product.productName").isString())
				.andExpect(jsonPath("$.data.cells.length()").value(6));
		mvc.perform(get("/api/products/9999999")).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.message").value("판매하지 않는 상품입니다."));
	}

	@Test
	void 상세_JSON에는_작성자_아이디_비공개_체형_관리자_아이디를_보내지_않는다() throws Exception {
		mvc.perform(get("/api/products/1000123")).andExpect(jsonPath("$.data.product.createdBy").doesNotExist())
				.andExpect(jsonPath("$.data.reviews.reviews[0].review.memberId").doesNotExist())
				.andExpect(jsonPath("$.data.reviews.reviews[0].review.orderNo").doesNotExist())
				.andExpect(jsonPath("$.data.reviews.reviews[0].writer").value(org.hamcrest.Matchers.endsWith("***")))
				// 체형 비공개 리뷰(seo***)는 체형 값이 비어 있음
				.andExpect(jsonPath("$.data.reviews.reviews[?(@.review.isBodyPublic == 'N')].review.heightCm",
						hasItem(org.hamcrest.Matchers.nullValue())));
	}

	@Test
	void 로그인_회원은_나와_비슷한_체형으로_리뷰를_거른다() throws Exception {
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(LoginMember.SESSION_KEY, new LoginMember("jiwoo01", "지우", "BLUE"));
		mvc.perform(get("/api/products/1000123").session(session).param("similar", "Y"))
				.andExpect(jsonPath("$.data.reviews.similar").value(true))
				.andExpect(jsonPath("$.data.reviews.shownCount").value(5))
				.andExpect(jsonPath("$.data.pointAmount").value(3980));
	}
}
