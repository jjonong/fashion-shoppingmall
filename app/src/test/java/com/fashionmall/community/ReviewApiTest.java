package com.fashionmall.community;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.TestSessions;
import com.fashionmall.member.web.LoginMember;
import com.fashionmall.member.web.LoginSession;

/** 리뷰 쓰기 API: 로그인 회원 본인, multipart는 X-Requested-With 머리글 필요, 사진은 게시 중인 리뷰만 보임 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ReviewApiTest {

	static final MockMultipartFile DATA = new MockMultipartFile("data", "", "application/json", """
			{"orderNo":"20261104000001","itemNo":1,"rating":5,"content":"어깨선이 자연스럽고 소매 길이도 딱 맞아요. 추천합니다.",
			 "sizeFitType":"TRUE_TO_SIZE","bodyPublic":true}""".getBytes(java.nio.charset.StandardCharsets.UTF_8));

	@Autowired
	MockMvc mvc;
	@Autowired
	LoginSession loginSession;
	@Autowired
	JdbcTemplate jdbc;

	private MockHttpSession as(String memberId) {
		MockHttpSession s = new MockHttpSession();
		TestSessions.login(loginSession, s, new LoginMember(memberId, memberId, "GREEN"));
		return s;
	}

	@Test
	void 쓰기_사진_보기_지우기() throws Exception {
		MockHttpSession s = as("hyunwoo88");
		mvc.perform(get("/api/my/reviews/form").param("order", "20261104000001").param("item", "1")).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/my/reviews/form").param("order", "20261104000001").param("item", "1").session(as("doha90")))
				.andExpect(status().isNotFound());
		mvc.perform(get("/api/my/reviews/form").param("order", "20261104000001").param("item", "1").session(s)).andExpect(status().isOk())
				.andExpect(jsonPath("$.data.sizeFits.length()").value(3));

		MockMultipartFile photo = ReviewWriteServiceTest.png(300, 400);
		mvc.perform(multipart("/api/my/reviews").file(DATA).file(photo).session(s)).andExpect(status().isForbidden()); // 머리글 없음
		mvc.perform(multipart("/api/my/reviews").file(DATA).file(photo).header("X-Requested-With", "fetch").session(s))
				.andExpect(status().isOk()).andExpect(jsonPath("$.productCode").value("1000126"));
		mvc.perform(multipart("/api/my/reviews").file(DATA).header("X-Requested-With", "fetch").session(s))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("이미 리뷰를 쓴 상품입니다."));

		String url = jdbc.queryForObject("SELECT image_url FROM product_review_image WHERE order_no = '20261104000001'", String.class);
		mvc.perform(get(url)).andExpect(status().isOk()).andExpect(content().contentType(MediaType.IMAGE_JPEG)); // 게시 중이면 누구나
		mvc.perform(get("/api/my/reviews").session(s)).andExpect(status().isOk()).andExpect(jsonPath("$.data.written[0].imageUrls[0]").value(url));

		mvc.perform(post("/api/my/reviews/20261104000001/1/delete").session(s).contentType(MediaType.APPLICATION_JSON).content("{}"))
				.andExpect(status().isOk());
		mvc.perform(get(url).session(s)).andExpect(status().isNotFound()); // 지운 리뷰 사진은 본인도
		mvc.perform(get("/api/files/reviews/202612/..%2F..%2Fsecret.jpg")).andExpect(status().isNotFound());
	}
}
