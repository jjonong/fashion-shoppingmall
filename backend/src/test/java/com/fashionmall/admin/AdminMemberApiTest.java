package com.fashionmall.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

/** 운영자 회원 관리: 찾기·가림·가림 해제 기록·정지·등급 조정 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminMemberApiTest {

	@Autowired
	MockMvc mvc;
	@Autowired
	JdbcTemplate jdbc;
	@Autowired
	PersonalDataCrypto crypto;
	@Autowired
	AdminSession adminSession;
	@Autowired
	AdminLoginService adminLoginService;
	@Autowired
	LoginSession loginSession;

	private MockHttpSession admin(String id) {
		MockHttpServletRequest request = new MockHttpServletRequest();
		MockHttpSession s = new MockHttpSession();
		request.setSession(s);
		jdbc.update("UPDATE admin_user SET otp_secret_enc = ? WHERE admin_id = ?", crypto.encrypt("GEZDGNBVGY3TQOJQ"), id);
		adminSession.start(request, adminLoginService.current(id));
		return (MockHttpSession) request.getSession();
	}

	private ResultActions send(MockHttpSession s, String path, String json) throws Exception {
		return mvc.perform(post("/api/admin/members" + path).session(s).contentType(MediaType.APPLICATION_JSON).content(json));
	}

	private String one(String sql) {
		return jdbc.queryForObject(sql, String.class);
	}

	private String lastLog(String adminId) {
		return one("SELECT CONCAT_WS('|', access_type, member_id, access_detail) FROM admin_access_log WHERE admin_id = '" + adminId
				+ "' ORDER BY log_no DESC LIMIT 1");
	}

	@Test
	void 아이디는_앞부분_이름_이메일_휴대폰은_전부_맞아야_찾고_결과는_가림() throws Exception {
		jdbc.update("UPDATE member_account SET phone_hash = ?, phone_enc = ? WHERE member_id = 'jiwoo01'", crypto.hmac("01055556666"),
				crypto.encrypt("01055556666"));
		String name = one("SELECT member_name FROM member_account WHERE member_id = 'jiwoo01'");
		String email = one("SELECT email FROM member_account WHERE member_id = 'jiwoo01'");
		MockHttpSession s = admin("cs_admin");
		for (String q : new String[] { "jiwoo", name, email, "010-5555-6666" }) {
			String body = send(s, "/search", "{\"q\":\"" + q + "\"}").andExpect(status().isOk())
					.andExpect(jsonPath("$.rows[?(@.memberId == 'jiwoo01')]").isNotEmpty()).andReturn().getResponse().getContentAsString();
			assertThat(body).doesNotContain(name).doesNotContain(email);
		}
		for (String q : new String[] { email.substring(0, email.length() - 1), "0105555", "%", name.substring(0, 1) }) {
			send(s, "/search", "{\"q\":\"" + q + "\"}").andExpect(jsonPath("$.rows[?(@.memberId == 'jiwoo01')]").isEmpty());
		}
		send(s, "/search", "{\"status\":\"SUSPENDED\"}").andExpect(jsonPath("$.total").value(1)).andExpect(jsonPath("$.rows[0].memberId").value("minjae5"));
		send(s, "/search", "{\"grade\":\"BLACK\"}").andExpect(jsonPath("$.rows[0].memberId").value("doha90"));
	}

	@Test
	void 상세는_가려서_보이고_열면_기록이_남음() throws Exception {
		MockHttpSession s = admin("cs_admin");
		String name = one("SELECT member_name FROM member_account WHERE member_id = 'jiwoo01'");
		String body = send(s, "/jiwoo01/view", "{}").andExpect(status().isOk()).andExpect(jsonPath("$.gradeCode").value("BLUE"))
				.andExpect(jsonPath("$.summary.orderCount").value(Integer.valueOf(one("SELECT COUNT(*) FROM orders WHERE member_id = 'jiwoo01' AND paid_at IS NOT NULL"))))
				.andExpect(jsonPath("$.statuses").isNotEmpty()).andExpect(jsonPath("$.gradeHistories[0].gradeName").isNotEmpty())
				.andReturn().getResponse().getContentAsString();
		assertThat(body).doesNotContain("\"" + name + "\"").doesNotContain("birthDate").doesNotContain("Enc").doesNotContain("Hash");
		assertThat(lastLog("cs_admin")).isEqualTo("VIEW|jiwoo01|회원 상세 조회");
		send(s, "/olduser9/view", "{}").andExpect(status().isOk()).andExpect(jsonPath("$.member.status").value("WITHDRAWN"));
		send(s, "/nobody99/view", "{}").andExpect(status().isNotFound());
	}

	@Test
	void 가림_해제는_권한과_사유가_있어야() throws Exception {
		jdbc.update("UPDATE member_account SET phone_enc = ? WHERE member_id = 'jiwoo01'", crypto.encrypt("01055556666"));
		MockHttpSession s = admin("admin01");
		send(s, "/jiwoo01/unmask", "{\"reason\":\" \"}").andExpect(status().isBadRequest());
		send(s, "/jiwoo01/unmask", "{\"reason\":\"배송 문의 본인 확인\"}").andExpect(status().isOk()).andExpect(jsonPath("$.phone").value("01055556666"));
		assertThat(lastLog("admin01")).startsWith("UNMASK|jiwoo01|").endsWith("사유: 배송 문의 본인 확인");
		send(s, "/olduser9/unmask", "{\"reason\":\"확인\"}").andExpect(status().isBadRequest());

		jdbc.update("DELETE FROM admin_role_permission WHERE role_code = 'CS' AND permission_type = 'PERSONAL_UNMASK'");
		send(admin("cs_admin"), "/jiwoo01/unmask", "{\"reason\":\"확인\"}").andExpect(status().isForbidden());
		send(admin("md_admin"), "/search", "{}").andExpect(status().isForbidden());
	}

	@Test
	void 정지하면_바로_로그아웃되고_풀면_다시_이용() throws Exception {
		MockHttpSession member = new MockHttpSession();
		TestSessions.login(loginSession, member, new LoginMember("jiwoo01", "지우", "BLUE"));
		mvc.perform(get("/api/me").session(member)).andExpect(jsonPath("$.member.memberId").value("jiwoo01"));

		MockHttpSession s = admin("admin01");
		send(s, "/jiwoo01/suspend", "{\"days\":7}").andExpect(status().isBadRequest()); // 사유 없음
		send(s, "/jiwoo01/suspend", "{\"days\":0,\"reason\":\"도배\"}").andExpect(status().isBadRequest());
		send(s, "/jiwoo01/suspend", "{\"days\":7,\"reason\":\"리뷰 도배\"}").andExpect(status().isNoContent());
		mvc.perform(get("/api/me").session(member)).andExpect(jsonPath("$.member").doesNotExist());
		assertThat(one("SELECT COUNT(*) FROM member_session WHERE member_id = 'jiwoo01' AND revoked_at IS NULL")).isEqualTo("0");
		assertThat(one("SELECT CONCAT_WS('|', prev_status, status, suspended_until IS NOT NULL, actor_type, reason, created_by) FROM member_status_history"
				+ " WHERE member_id = 'jiwoo01' ORDER BY history_no DESC LIMIT 1")).isEqualTo("ACTIVE|SUSPENDED|1|ADMIN|리뷰 도배|A:admin01");

		send(s, "/jiwoo01/suspend", "{\"reason\":\"기한 없이 연장\"}").andExpect(status().isNoContent()); // 기간 변경
		assertThat(one("SELECT suspended_until FROM member_account WHERE member_id = 'jiwoo01'")).isNull();
		send(s, "/jiwoo01/lift", "{\"reason\":\"소명 확인\"}").andExpect(status().isNoContent());
		assertThat(one("SELECT status FROM member_account WHERE member_id = 'jiwoo01'")).isEqualTo("ACTIVE");
		assertThat(lastLog("admin01")).isEqualTo("UPDATE|jiwoo01|이용 정지 해제");
		send(s, "/jiwoo01/lift", "{\"reason\":\"또\"}").andExpect(status().isBadRequest());
		send(s, "/olduser9/suspend", "{\"days\":7,\"reason\":\"탈퇴 회원\"}").andExpect(status().isBadRequest());
	}

	@Test
	void 등급을_올리면_이력과_이번_달_쿠폰은_한_번만() throws Exception {
		String count = "SELECT COUNT(*) FROM member_coupon m JOIN coupon c ON c.coupon_code = m.coupon_code"
				+ " WHERE m.member_id = 'jiwoo01' AND c.auto_issue_type = 'GRADE' AND c.grade_code = 'GOLD'";
		int before = Integer.parseInt(one(count));
		MockHttpSession s = admin("admin01");
		send(s, "/jiwoo01/grade", "{\"gradeCode\":\"BLUE\",\"reason\":\"같은 등급\"}").andExpect(status().isBadRequest());
		send(s, "/jiwoo01/grade", "{\"gradeCode\":\"PLATINUM\",\"reason\":\"없는 등급\"}").andExpect(status().isBadRequest());
		for (String g : new String[] { "GOLD", "BLUE", "GOLD" }) {
			send(s, "/jiwoo01/grade", "{\"gradeCode\":\"" + g + "\",\"reason\":\"배송 지연 보상\"}").andExpect(status().isNoContent());
		}
		assertThat(Integer.parseInt(one(count))).isEqualTo(before + 1);
		assertThat(one("SELECT CONCAT_WS('|', prev_grade_code, grade_code, change_type, reason, created_by) FROM member_grade_history"
				+ " WHERE member_id = 'jiwoo01' ORDER BY history_no DESC LIMIT 1")).isEqualTo("BLUE|GOLD|ADMIN|배송 지연 보상|A:admin01");
		assertThat(one("SELECT CONCAT_WS('|', grade_code, updated_by) FROM member_account WHERE member_id = 'jiwoo01'")).isEqualTo("GOLD|A:admin01");
	}
}
