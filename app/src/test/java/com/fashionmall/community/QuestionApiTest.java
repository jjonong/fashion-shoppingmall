package com.fashionmall.community;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.TestSessions;
import com.fashionmall.admin.service.AdminLoginService;
import com.fashionmall.admin.web.AdminSession;
import com.fashionmall.common.crypto.PersonalDataCrypto;
import com.fashionmall.member.web.LoginMember;
import com.fashionmall.member.web.LoginSession;

import tools.jackson.databind.json.JsonMapper;

/** 상품 문의: 고객이 묻고 → 브랜드가 답하고 → 운영자가 숨김. 비밀글 내용이 다른 사람에게 나가지 않는지 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class QuestionApiTest {

	private static final String COAT = "/api/products/1000123/questions";
	private static final String SECRET = "선물이라 비밀로 여쭤봅니다";

	@Autowired
	MockMvc mvc;
	@Autowired
	JdbcTemplate jdbc;
	@Autowired
	LoginSession loginSession;
	@Autowired
	PersonalDataCrypto crypto;
	@Autowired
	AdminSession adminSession;
	@Autowired
	AdminLoginService adminLoginService;

	private MockHttpSession as(String memberId) {
		MockHttpSession s = new MockHttpSession();
		TestSessions.login(loginSession, s, new LoginMember(memberId, memberId, "GREEN"));
		return s;
	}

	private MockHttpSession admin(String id) {
		jdbc.update("UPDATE admin_user SET otp_secret_enc = ? WHERE admin_id = ?", crypto.encrypt("GEZDGNBVGY3TQOJQ"), id);
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.setSession(new MockHttpSession());
		adminSession.start(request, adminLoginService.current(id));
		return (MockHttpSession) request.getSession();
	}

	private MockHttpSession partner(String id) throws Exception {
		MockHttpSession s = new MockHttpSession();
		String body = send(s, "/api/partner/login", "{'brandUserId':'" + id + "','password':'partner1234!'}").andReturn().getResponse().getContentAsString();
		String code = JsonMapper.builder().build().readTree(body).get("demoCode").asString();
		send(s, "/api/partner/login/verify", "{'code':'" + code + "'}").andExpect(status().isOk());
		return s;
	}

	private ResultActions send(MockHttpSession s, String path, String json) throws Exception {
		return mvc.perform(post(path).session(s).contentType(MediaType.APPLICATION_JSON).content(json.replace('\'', '"')));
	}

	private int ask(String memberId, boolean secret) throws Exception {
		String body = send(as(memberId), COAT, "{'type':'SIZE','content':'" + SECRET + "','secret':" + secret + "}").andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		return JsonMapper.builder().build().readTree(body).get("questionNo").asInt();
	}

	@Test
	void 비밀글_내용과_답변은_작성자에게만() throws Exception {
		int no = ask("jiwoo01", true);
		assertThat(no).isEqualTo(jdbc.queryForObject("SELECT MAX(question_no) FROM product_question WHERE product_code = '1000123'", Integer.class));
		send(partner("an_admin"), "/api/partner/questions/1000123/" + no + "/answer", "{'content':'비밀 답변입니다'}").andExpect(status().isOk());

		for (MockHttpSession other : new MockHttpSession[] { new MockHttpSession(), as("doha90") }) {
			mvc.perform(get(COAT).session(other)).andExpect(status().isOk()).andExpect(jsonPath("$.items[0].questionNo").value(no))
					.andExpect(jsonPath("$.items[0].secret").value(true)).andExpect(jsonPath("$.items[0].answered").value(true))
					.andExpect(content().string(Matchers.not(containsString(SECRET)))).andExpect(content().string(Matchers.not(containsString("비밀 답변"))))
					.andExpect(content().string(Matchers.not(containsString("jiwoo01"))));
		}
		mvc.perform(get(COAT).session(as("jiwoo01"))).andExpect(jsonPath("$.items[0].content").value(SECRET))
				.andExpect(jsonPath("$.items[0].answer").value("비밀 답변입니다")).andExpect(jsonPath("$.items[0].mine").value(true));
	}

	@Test
	void 쓰기_검사와_유형별_목록() throws Exception {
		mvc.perform(post(COAT).contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
		MockHttpSession s = as("jiwoo01");
		send(s, COAT, "{'content':'유형을 고르지 않은 문의입니다'}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", containsString("유형")));
		send(s, COAT, "{'type':'SIZE','content':'짧아요'}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", containsString("10자")));
		send(s, "/api/products/9999999/questions", "{'type':'SIZE','content':'없는 상품에 묻는 글입니다'}").andExpect(status().isNotFound());
		mvc.perform(get("/api/products/9999999/questions")).andExpect(status().isNotFound());
		int sizes = jdbc.queryForObject("SELECT COUNT(*) FROM product_question WHERE product_code = '1000123' AND question_type = 'SIZE'", Integer.class);
		mvc.perform(get(COAT + "?type=SIZE&page=99")).andExpect(jsonPath("$.total").value(sizes)).andExpect(jsonPath("$.page").value(1))
				.andExpect(jsonPath("$.items.length()").value(sizes)).andExpect(jsonPath("$.types.length()").value(5));
	}

	@Test
	void 답변_전까지만_고치고_지우기는_언제든_남의_문의는_404() throws Exception {
		int no = ask("jiwoo01", false);
		String mine = "/api/my/questions/1000123/" + no;
		String edit = "{'type':'ETC','content':'내용을 이렇게 고쳤습니다','secret':true}";
		send(as("doha90"), mine, edit).andExpect(status().isNotFound());
		send(as("doha90"), mine + "/delete", "{}").andExpect(status().isNotFound());
		send(as("jiwoo01"), mine, edit).andExpect(status().isOk());
		mvc.perform(get("/api/my/questions").session(as("jiwoo01"))).andExpect(jsonPath("$.data.items[0].content").value("내용을 이렇게 고쳤습니다"))
				.andExpect(jsonPath("$.data.items[0].secret").value(true)).andExpect(jsonPath("$.data.items[0].editable").value(true));

		send(partner("an_admin"), "/api/partner/questions/1000123/" + no + "/answer", "{'content':'답변'}").andExpect(status().isOk());
		send(as("jiwoo01"), mine, edit).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", containsString("답변이 등록된")));
		send(as("jiwoo01"), mine + "/delete", "{}").andExpect(status().isOk());
		send(as("jiwoo01"), mine + "/delete", "{}").andExpect(status().isNotFound());
		assertThat(ask("jiwoo01", false)).isEqualTo(no + 1); // 지운 번호는 다시 쓰지 않음
	}

	@Test
	void 브랜드는_맡은_상품의_문의만_답하고_대시보드에_미답변_수() throws Exception {
		MockHttpSession s = partner("an_admin");
		String unanswered = "SELECT COUNT(*) FROM product_question q JOIN product p USING (product_code) JOIN brand b USING (brand_id)"
				+ " LEFT JOIN product_question_answer a USING (product_code, question_no)"
				+ " WHERE b.seller_id = 'noon-company' AND q.status = 'ACTIVE' AND a.question_no IS NULL";
		int before = jdbc.queryForObject(unanswered, Integer.class);
		int no = ask("jiwoo01", true);
		mvc.perform(get("/api/partner/dashboard").session(s)).andExpect(jsonPath("$.counts.unansweredQuestions").value(before + 1));
		mvc.perform(get("/api/partner/questions?reply=N").session(s)).andExpect(jsonPath("$.total").value(before + 1))
				.andExpect(jsonPath("$.questions[0].content").value(SECRET)).andExpect(jsonPath("$.questions[0].writer").value("jiw***"));

		String path = "/api/partner/questions/1000123/" + no + "/answer";
		send(partner("hb_admin"), path, "{'content':'남의 상품'}").andExpect(status().isNotFound());
		send(s, path, "{'content':' '}").andExpect(status().isBadRequest());
		send(s, path, "{'content':'처음 답변'}").andExpect(status().isOk());
		send(s, path, "{'content':'고친 답변'}").andExpect(status().isOk()).andExpect(jsonPath("$.message").value("답변을 수정했습니다."));
		assertThat(jdbc.queryForObject("SELECT CONCAT_WS('|', answer_content, created_by) FROM product_question_answer WHERE product_code = '1000123' AND question_no = ?",
				String.class, no)).isEqualTo("고친 답변|B:an_admin");
		mvc.perform(get("/api/partner/dashboard").session(s)).andExpect(jsonPath("$.counts.unansweredQuestions").value(before));
		send(s, path + "/delete", "{}").andExpect(status().isOk());
		send(s, path + "/delete", "{}").andExpect(status().isBadRequest());
	}

	@Test
	void 운영자가_숨기면_상품과_브랜드_화면에서_빠지고_작성자에게_사유() throws Exception {
		int no = ask("jiwoo01", false);
		String path = "/api/admin/questions/1000123/" + no;
		send(admin("md_admin"), path + "/hide", "{'reason':'광고'}").andExpect(status().isForbidden());
		MockHttpSession cs = admin("cs_admin");
		send(cs, path + "/hide", "{'reason':' '}").andExpect(status().isBadRequest());
		send(cs, path + "/hide", "{'reason':'광고·도배'}").andExpect(status().isOk());
		send(cs, path + "/hide", "{'reason':'또'}").andExpect(status().isBadRequest());
		mvc.perform(get(COAT)).andExpect(content().string(Matchers.not(containsString(SECRET))));
		send(partner("an_admin"), "/api/partner/questions/1000123/" + no + "/answer", "{'content':'답변'}").andExpect(status().isNotFound());
		mvc.perform(get("/api/my/questions").session(as("jiwoo01"))).andExpect(jsonPath("$.data.items[0].hideReason").value("광고·도배"))
				.andExpect(jsonPath("$.data.items[0].editable").value(false));
		mvc.perform(get("/api/admin/questions?status=HIDDEN").session(cs)).andExpect(jsonPath("$.questions[0].memberId").value("jiwoo01"))
				.andExpect(jsonPath("$.questions[0].hiddenBy").value("A:cs_admin"));
		assertThat(jdbc.queryForObject("SELECT access_detail FROM admin_access_log WHERE admin_id = 'cs_admin' ORDER BY log_no DESC LIMIT 1", String.class))
				.isEqualTo("상품 문의 숨김(상품 1000123, 문의 " + no + "). 사유: 광고·도배");

		send(cs, path + "/show", "{'reason':'잘못 숨김'}").andExpect(status().isOk());
		mvc.perform(get(COAT)).andExpect(jsonPath("$.items[0].content").value(SECRET));
		send(cs, path + "/hide", "{'reason':'다시 숨김'}").andExpect(status().isOk());
		send(as("jiwoo01"), "/api/my/questions/1000123/" + no + "/delete", "{}").andExpect(status().isOk()); // 숨긴 문의도 작성자는 지울 수 있음
	}
}
