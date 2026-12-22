package com.fashionmall.brand;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** 브랜드 목록·브랜드관 API */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class BrandApiTest {

	@Autowired
	MockMvc mvc;

	@Test
	void 목록과_브랜드관() throws Exception {
		mvc.perform(get("/api/brands").param("type", "DESIGNER")).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.brands.length()").value(4))
				.andExpect(jsonPath("$.data.brands[0].brand.brandId").value("atelier-noon"))
				.andExpect(jsonPath("$.data.brands[0].brand.createdBy").doesNotExist());
		mvc.perform(get("/api/brands/haru-bag").param("sort", "high")).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.brand.brandNameKo").value("하루 백"))
				.andExpect(jsonPath("$.data.products.cond.sort").value("high"))
				.andExpect(jsonPath("$.data.sellerName").exists());
		mvc.perform(get("/api/brands/no-such")).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.message").value("운영하지 않는 브랜드입니다."));
	}

}
