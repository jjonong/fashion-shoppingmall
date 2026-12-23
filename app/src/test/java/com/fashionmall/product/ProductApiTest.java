package com.fashionmall.product;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.TestSessions;
import com.fashionmall.member.web.LoginMember;
import com.fashionmall.member.web.LoginSession;

/** 메인·상품 목록·상품 상세 API: 화면(React)이 받는 JSON */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ProductApiTest {

	@Autowired
	MockMvc mvc;
	@Autowired
	LoginSession loginSession;

	@Test
	void 메인은_신상품_10개와_사진_작가() throws Exception {
		mvc.perform(get("/api/main")).andExpect(jsonPath("$.data.newArrivals.length()").value(10))
				.andExpect(jsonPath("$.photoCredits.length()").isNumber());
	}

	@Test
	void 목록은_주소_파라미터로_거르고_틀린_값은_기본값으로() throws Exception {
		mvc.perform(get("/api/products").param("category", "OUTER").param("color", "BLACK"))
				.andExpect(jsonPath("$.data.total").value(5)) // 코트·트렌치코트·점퍼·패딩·베스트의 블랙
				.andExpect(jsonPath("$.data.items[0].productCode").value("1000128")) // 판매 시작이 가장 늦은 베스트
				.andExpect(jsonPath("$.data.categoryNav[1].open").value(true))
				.andExpect(jsonPath("$.data.priceBounds.min").isNumber())
				.andExpect(jsonPath("$.data.prices[0][1]").value("~5만"))
				.andExpect(jsonPath("$.data.categoryNav[1].children[0].label").isString());
		mvc.perform(get("/api/products").param("page", "abc").param("size", "100000")).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.total").value(66)).andExpect(jsonPath("$.data.cond.size").value(40));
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
		TestSessions.login(loginSession, session, new LoginMember("jiwoo01", "지우", "BLUE"));
		mvc.perform(get("/api/products/1000123").session(session).param("similar", "Y"))
				.andExpect(jsonPath("$.data.reviews.similar").value(true))
				.andExpect(jsonPath("$.data.reviews.shownCount").value(5))
				.andExpect(jsonPath("$.data.pointAmount").value(3980));
	}

	// ---------------------------------------------------------------- 찜 · 도움돼요

	private MockHttpSession loggedIn(String memberId) {
		MockHttpSession session = new MockHttpSession();
		TestSessions.login(loginSession, session, new LoginMember(memberId, memberId, "GREEN"));
		return session;
	}

	@Test
	void 찜은_로그인_회원만_JSON으로() throws Exception {
		mvc.perform(post("/api/products/1000123/like").contentType(MediaType.APPLICATION_JSON).content("{\"liked\":true}"))
				.andExpect(status().isUnauthorized()).andExpect(jsonPath("$.message").value("로그인이 필요합니다."));
		MockHttpSession s = loggedIn("hyunwoo88");
		mvc.perform(post("/api/products/1000123/like").session(s).contentType(MediaType.TEXT_PLAIN).content("{\"liked\":true}"))
				.andExpect(status().isUnsupportedMediaType());
		mvc.perform(post("/api/products/1000123/like").session(s).contentType(MediaType.APPLICATION_JSON).content("{\"liked\":true}"))
				.andExpect(status().isOk()).andExpect(jsonPath("$.liked").value(true)).andExpect(jsonPath("$.likeCount").value(3));
		mvc.perform(get("/api/products/1000123").session(s)).andExpect(jsonPath("$.data.liked").value(true));
		mvc.perform(post("/api/products/9999999/like").session(s).contentType(MediaType.APPLICATION_JSON).content("{\"liked\":true}"))
				.andExpect(status().isNotFound());
	}

	@Test
	void 도움돼요는_리뷰_키로_누르고_내_리뷰는_안_된다() throws Exception {
		MockHttpSession s = loggedIn("jiwoo01");
		String body = mvc.perform(get("/api/products/1000123").session(s)).andReturn().getResponse().getContentAsString();
		var reviews = tools.jackson.databind.json.JsonMapper.builder().build().readTree(body).get("data").get("reviews").get("reviews");
		String mine = null, other = null;
		for (var r : reviews) {
			if (r.get("mine").asBoolean()) mine = r.get("reviewKey").asString();
			else if (other == null) other = r.get("reviewKey").asString();
		}
		mvc.perform(post("/api/products/1000123/reviews/" + mine + "/helpful").session(s).contentType(MediaType.APPLICATION_JSON)
				.content("{\"helpful\":true}")).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("내가 쓴 리뷰에는 도움돼요를 누를 수 없습니다."));
		mvc.perform(post("/api/products/1000123/reviews/" + other + "/helpful").session(s).contentType(MediaType.APPLICATION_JSON)
				.content("{\"helpful\":true}")).andExpect(status().isOk()).andExpect(jsonPath("$.helpful").value(true));
		mvc.perform(post("/api/products/1000123/reviews/" + other + "/helpful").contentType(MediaType.APPLICATION_JSON)
				.content("{\"helpful\":true}")).andExpect(status().isUnauthorized());
	}
}
