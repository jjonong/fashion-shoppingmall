package com.fashionmall.admin.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.common.practice.PracticeAccount;

/** 실습용 공용 계정: 아이디·비밀번호 하나로 쇼핑몰·브랜드 관리자 센터·운영자 페이지 (서버가 켜질 때 커밋되지 않게 설정 대신 가짜로 켬) */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PracticeAccountTest {

	private static final String PW = "Together!22";

	@Autowired
	MockMvc mvc;
	@Autowired
	JdbcTemplate jdbc;
	@Autowired
	PracticeAccountSetup setup;
	@MockitoBean
	PracticeAccount practice;

	private final MockHttpSession session = new MockHttpSession();

	@BeforeEach
	void on() {
		use(new PracticeAccount("practice", PW, "noon-company", true));
		setup.prepare();
	}

	private void use(PracticeAccount real) {
		Mockito.when(practice.enabled()).thenReturn(real.enabled());
		Mockito.when(practice.id()).thenReturn(real.id());
		Mockito.when(practice.password()).thenReturn(real.password());
		Mockito.when(practice.sellerId()).thenReturn(real.sellerId());
		Mockito.when(practice.is(any())).thenAnswer(i -> real.is(i.getArgument(0)));
		Mockito.when(practice.skipsOtp(any(), any())).thenAnswer(i -> real.skipsOtp(i.getArgument(0), i.getArgument(1)));
	}

	private ResultActions send(String path, String json) throws Exception {
		return mvc.perform(post("/api" + path).session(session).contentType(MediaType.APPLICATION_JSON).content(json));
	}

	private ResultActions read(String path) throws Exception {
		return mvc.perform(get("/api" + path).session(session));
	}

	private void admin() throws Exception {
		send("/admin/login", "{\"adminId\":\"practice\",\"password\":\"" + PW + "\"}").andExpect(status().isOk())
				.andExpect(jsonPath("$.step").value("DONE")).andExpect(jsonPath("$.user.roleCode").value("PRACTICE"));
	}

	private void partner() throws Exception {
		String body = send("/partner/login", "{\"brandUserId\":\"practice\",\"password\":\"" + PW + "\"}").andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		send("/partner/login/verify", "{\"code\":\"" + body.replaceAll(".*\"demoCode\":\"(\\d{6})\".*", "$1") + "\"}").andExpect(status().isOk())
				.andExpect(jsonPath("$.user.brands.length()").value(2));
	}

	private void shop() throws Exception {
		send("/login", "{\"memberId\":\"practice\",\"password\":\"" + PW + "\"}").andExpect(status().isOk());
	}

	@Test
	void 같은_아이디로_한_브라우저에서_세_곳에_모두_로그인() throws Exception {
		shop();
		partner();
		admin();
		read("/me").andExpect(jsonPath("$.member.memberId").value("practice"));
		read("/partner/dashboard").andExpect(status().isOk());
		for (String path : new String[] { "/admin/dashboard", "/admin/products", "/admin/sellers", "/admin/settlements", "/admin/claims",
				"/admin/reviews", "/admin/coupons" }) {
			read(path).andExpect(status().isOk());
		}
		send("/admin/members/jiwoo01/view", "{}").andExpect(status().isOk());
	}

	@Test
	void 실습_역할이_없는_예전_DB에서도_기초_데이터와_같게_준비() throws Exception {
		String sql = "SELECT GROUP_CONCAT(permission_type ORDER BY permission_type) FROM admin_role_permission WHERE role_code = 'PRACTICE'";
		String seed = jdbc.queryForObject(sql, String.class);
		for (String t : new String[] { "admin_access_log", "admin_role_history", "admin_login", "admin_user" }) {
			jdbc.update("DELETE FROM " + t + " WHERE admin_id = 'practice'");
		}
		jdbc.update("DELETE FROM admin_role_permission WHERE role_code = 'PRACTICE'");
		jdbc.update("DELETE FROM admin_role WHERE role_code = 'PRACTICE'");
		setup.prepare();
		assertThat(jdbc.queryForObject(sql, String.class)).isEqualTo(seed);
		admin();
	}

	@Test
	void 계정_관리와_가림_해제는_못_함() throws Exception {
		admin();
		read("/admin/accounts").andExpect(status().isForbidden());
		send("/admin/members/jiwoo01/unmask", "{\"reason\":\"확인\"}").andExpect(status().isForbidden());
	}

	@Test
	void 다른_사람이_못_들어오게_되는_처리는_막음() throws Exception {
		shop();
		partner();
		admin();
		String change = "{\"current\":\"" + PW + "\",\"password\":\"Changed!33\",\"passwordConfirm\":\"Changed!33\"}";
		for (String path : new String[] { "/my/info/password", "/partner/password", "/admin/password" }) {
			send(path, change).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value(PracticeAccount.BLOCKED));
		}
		send("/my/info/withdraw", "{\"password\":\"" + PW + "\",\"reasonType\":\"ETC\"}").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value(PracticeAccount.BLOCKED));
		send("/password/reset/request", "{\"memberId\":\"practice\",\"email\":\"practice@hmall.example\"}").andExpect(status().isOk())
				.andExpect(jsonPath("$.demoLink").isEmpty());
		send("/admin/members/practice/suspend", "{\"days\":7,\"reason\":\"시험\"}").andExpect(status().isBadRequest());
		send("/admin/sellers/noon-company/users/practice/reset", "{}").andExpect(status().isBadRequest());
		send("/admin/sellers/noon-company/users/practice/retire", "{\"reason\":\"시험\"}").andExpect(status().isBadRequest());
	}

	@Test
	void 역할이_바뀌거나_기능이_꺼지면_OTP가_다시_필요() throws Exception {
		jdbc.update("UPDATE admin_user SET role_code = 'SUPER' WHERE admin_id = 'practice'");
		send("/admin/login", "{\"adminId\":\"practice\",\"password\":\"" + PW + "\"}").andExpect(jsonPath("$.step").value("ENROLL"));
		jdbc.update("UPDATE admin_user SET role_code = 'PRACTICE' WHERE admin_id = 'practice'");
		admin();
		use(new PracticeAccount("practice", PW, "noon-company", false));
		read("/admin/dashboard").andExpect(status().isUnauthorized()); // 로그인해 있던 세션도 끊김
		send("/admin/login", "{\"adminId\":\"practice\",\"password\":\"" + PW + "\"}").andExpect(jsonPath("$.step").value("ENROLL"));
	}

	@Test
	void 다시_준비하면_비밀번호를_맞추고_잠금을_풀며_남의_아이디는_건드리지_않음() throws Exception {
		jdbc.update("UPDATE admin_login SET login_fail_count = 5, locked_at = NOW() WHERE admin_id = 'practice'");
		String next = "Another!44";
		use(new PracticeAccount("practice", next, "noon-company", true));
		setup.prepare();
		send("/admin/login", "{\"adminId\":\"practice\",\"password\":\"" + next + "\"}").andExpect(jsonPath("$.step").value("DONE"));
		send("/login", "{\"memberId\":\"practice\",\"password\":\"" + next + "\"}").andExpect(status().isOk());
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM member_account WHERE member_id = 'practice'", Integer.class)).isEqualTo(1);

		String before = jdbc.queryForObject("SELECT password_hash FROM member_account WHERE member_id = 'jiwoo01'", String.class);
		use(new PracticeAccount("jiwoo01", next, "noon-company", true));
		assertThatThrownBy(setup::prepare).hasMessageContaining("다른 회원");
		assertThat(jdbc.queryForObject("SELECT password_hash FROM member_account WHERE member_id = 'jiwoo01'", String.class)).isEqualTo(before);
	}
}
