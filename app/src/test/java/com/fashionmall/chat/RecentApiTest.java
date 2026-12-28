package com.fashionmall.chat;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** 최근 본 상품·추천 API (연습용 설정이라 규칙으로 고름) */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RecentApiTest {

	@Autowired
	MockMvc mvc;

	private ResultActions send(String path, String body) throws Exception {
		return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk());
	}

	@Test
	void 본_순서대로_판매_중인_상품만() throws Exception {
		send("/api/recent", "{\"codes\":[\"1000124\",\"9999999\",\"x' OR 1\",\"1000123\",\"1000124\"]}")
				.andExpect(jsonPath("$.data[*].productCode", contains("1000124", "1000123")))
				.andExpect(jsonPath("$.data[0].imageUrl").exists());
		send("/api/recent", "{}").andExpect(jsonPath("$.data.length()").value(0));
	}

	@Test
	void AI가_아니면_규칙으로_고르고_본_상품은_빼며_본_것이_없으면_인기_상품() throws Exception {
		send("/api/recent/picks", "{\"codes\":[\"1000123\"]}").andExpect(jsonPath("$.data.ai").value(false))
				.andExpect(jsonPath("$.data.items.length()").value(3))
				.andExpect(jsonPath("$.data.items[*].product.productCode", everyItem(not(is("1000123")))));
		send("/api/recent/picks", "{\"codes\":[]}").andExpect(jsonPath("$.data.ai").value(false)).andExpect(jsonPath("$.data.items.length()").value(3));
	}
}
