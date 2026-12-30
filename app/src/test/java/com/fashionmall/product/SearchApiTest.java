package com.fashionmall.product;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** 검색 API: 방문자 키 쿠키·검색 결과·최근 검색어 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SearchApiTest {

	@Autowired
	MockMvc mvc;

	@Test
	void 검색하면_방문자_키를_주고_최근_검색어에_남음() throws Exception {
		String setCookie = mvc.perform(get("/api/search").param("q", "울").param("in", "TYPED"))
				.andExpect(status().isOk())
				.andExpect(header().string("Set-Cookie", containsString("VISITOR_KEY=")))
				.andExpect(header().string("Set-Cookie", containsString("HttpOnly")))
				.andExpect(jsonPath("$.data.keyword").value("울"))
				.andExpect(jsonPath("$.data.related[0]").value("울 재킷"))
				.andExpect(jsonPath("$.data.page.title").value("‘울’ 검색 결과"))
				.andReturn().getResponse().getHeader("Set-Cookie");
		Cookie visitor = new Cookie("VISITOR_KEY", setCookie.substring("VISITOR_KEY=".length(), setCookie.indexOf(';')));
		mvc.perform(get("/api/search/suggest").cookie(visitor)).andExpect(jsonPath("$.recent[0]").value("울"))
				.andExpect(jsonPath("$.popular[0]").exists());
		mvc.perform(post("/api/search/recent/delete").cookie(visitor).contentType(MediaType.APPLICATION_JSON).content("{}"))
				.andExpect(jsonPath("$.recent.length()").value(0));
	}

	@Test
	void 검색_결과를_거르고_정렬_주소에도_거르기를_유지() throws Exception {
		mvc.perform(get("/api/search").param("q", "울").param("category", "CLOTHING").param("gender", "WOMEN")
				.param("color", "BLACK").param("material", "WOOL").param("price", "100000-"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.page.cond.category").value("CLOTHING"))
				.andExpect(jsonPath("$.data.page.cond.gender").value("WOMEN"))
				.andExpect(jsonPath("$.data.page.cond.color[0]").value("BLACK"))
				.andExpect(jsonPath("$.data.page.cond.material[0]").value("WOOL"))
				.andExpect(jsonPath("$.data.page.sortLinks[2].url").value(org.hamcrest.Matchers.allOf(
						org.hamcrest.Matchers.startsWith("/search?q="), containsString("category=CLOTHING"),
						containsString("color=BLACK"), containsString("price=100000-"))));
	}

	@Test
	void 정렬만_바꾸면_쿠키도_기록도_없음() throws Exception {
		mvc.perform(get("/api/search").param("q", "코트").param("sort", "low"))
				.andExpect(status().isOk()).andExpect(header().doesNotExist("Set-Cookie"))
				.andExpect(jsonPath("$.data.page.cond.sort").value("low"));
		// 인기 검색어는 최근 30일만 세므로, 예시 검색 기록의 날짜에 기대지 않게 오늘 한 번 검색해 둠
		mvc.perform(get("/api/search").param("q", "코트").param("in", "TYPED")).andExpect(status().isOk());
		mvc.perform(get("/api/search")).andExpect(jsonPath("$.data.page").doesNotExist())
				.andExpect(jsonPath("$.data.popular[0]").exists());
	}

}
