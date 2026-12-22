package com.fashionmall.brand;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.json.JsonMapper;

/** 브랜드 관리자 센터 상품 API: 목록·기준 데이터, 사진 올리기(머리글 필수)와 공개 사진 주소, 맡지 않은 상품 404 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PartnerProductApiTest {

	@Autowired
	MockMvc mvc;

	private MockHttpSession login(String id) throws Exception {
		MockHttpSession s = new MockHttpSession();
		String body = mvc.perform(post("/api/partner/login").session(s).contentType(MediaType.APPLICATION_JSON)
				.content("{\"brandUserId\":\"" + id + "\",\"password\":\"partner1234!\"}")).andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		String code = JsonMapper.builder().build().readTree(body).get("demoCode").asString();
		mvc.perform(post("/api/partner/login/verify").session(s).contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"" + code + "\"}"))
				.andExpect(status().isOk());
		return s;
	}

	@Test
	void 목록과_기준_데이터_맡지_않은_상품은_404() throws Exception {
		MockHttpSession s = login("an_admin");
		mvc.perform(get("/api/partner/products").session(s).param("brand", "atelier-noon")).andExpect(status().isOk())
				.andExpect(jsonPath("$.total").value(15)).andExpect(jsonPath("$.products[0].history[0].actionText").value("검수 요청"));
		mvc.perform(get("/api/partner/products/form").session(s)).andExpect(status().isOk())
				.andExpect(jsonPath("$.noticeTypes[0].code").value("CLOTHING"));
		mvc.perform(get("/api/partner/products/1000201").session(s)).andExpect(status().isNotFound());
		mvc.perform(post("/api/partner/products/1000201/status").session(s).contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"PAUSED\"}"))
				.andExpect(status().isNotFound());
	}

	@Test
	void 사진은_머리글이_있어야_올리고_주소는_로그인_없이_읽음() throws Exception {
		MockHttpSession s = login("ms_admin");
		BufferedImage img = new BufferedImage(300, 400, BufferedImage.TYPE_INT_RGB);
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ImageIO.write(img, "png", out);
		MockMultipartFile file = new MockMultipartFile("file", "a.png", "image/png", out.toByteArray());
		mvc.perform(multipart("/api/partner/images").file(file).session(s)).andExpect(status().isForbidden());
		mvc.perform(multipart("/api/partner/images").file(new MockMultipartFile("file", "a.txt", "text/plain", "hello".getBytes()))
				.session(s).header("X-Requested-With", "fetch")).andExpect(status().isBadRequest());
		String body = mvc.perform(multipart("/api/partner/images").file(file).session(s).header("X-Requested-With", "fetch"))
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		String url = JsonMapper.builder().build().readTree(body).get("url").asString();
		mvc.perform(get(url)).andExpect(status().isOk()).andExpect(content().contentType(MediaType.IMAGE_JPEG));
		mvc.perform(get("/api/files/products/202612/" + "0".repeat(32) + ".jpg")).andExpect(status().isNotFound());
		mvc.perform(multipart("/api/partner/images").file(file).header("X-Requested-With", "fetch")).andExpect(status().isUnauthorized());
	}
}
