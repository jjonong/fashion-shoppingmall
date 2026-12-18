package com.fashionmall.product;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.member.web.LoginMember;

/** 메인·상품 목록·상품 상세 화면 흐름 (MockMvc라 JSP는 그리지 않고 화면 이름·모델만) */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ProductWebTest {

	@Autowired
	MockMvc mvc;

	@Test
	void 메인은_신상품_10개() throws Exception {
		mvc.perform(get("/")).andExpect(view().name("main"))
				.andExpect(model().attribute("newArrivals", Matchers.hasSize(10)));
	}

	@Test
	void 목록은_주소_파라미터로_거르고_틀린_값은_기본값으로() throws Exception {
		mvc.perform(get("/products").param("category", "OUTER").param("color", "BLACK"))
				.andExpect(view().name("product/list"))
				.andExpect(model().attribute("page", Matchers.hasProperty("total", Matchers.is(1))));
		mvc.perform(get("/products").param("page", "abc").param("size", "100000")).andExpect(status().isOk())
				.andExpect(model().attribute("page", Matchers.hasProperty("total", Matchers.is(14))))
				.andExpect(model().attribute("page", Matchers.hasProperty("cond", Matchers.hasProperty("size", Matchers.is(40)))));
	}

	@Test
	void 상세는_보이지_않는_상품이면_404() throws Exception {
		mvc.perform(get("/products/1000123")).andExpect(view().name("product/detail"))
				.andExpect(model().attribute("loginMemberId", Matchers.nullValue()));
		mvc.perform(get("/products/9999999")).andExpect(status().isNotFound());
	}

	@Test
	void 로그인_회원은_나와_비슷한_체형으로_리뷰를_거른다() throws Exception {
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(LoginMember.SESSION_KEY, new LoginMember("jiwoo01", "지우", "BLUE"));
		mvc.perform(get("/products/1000123").session(session).param("similar", "Y"))
				.andExpect(model().attribute("loginMemberId", "jiwoo01"))
				.andExpect(model().attribute("v", Matchers.hasProperty("reviews",
						Matchers.hasProperty("shownCount", Matchers.is(5)))));
	}
}
