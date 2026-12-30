package com.fashionmall.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import com.fashionmall.MovingClock;
import com.fashionmall.admin.web.AdminAllow;
import com.fashionmall.common.crypto.PersonalDataCrypto;
import com.fashionmall.common.security.Totp;

import jakarta.servlet.http.Cookie;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 운영자 페이지 API: OTP 로그인, 권한, 상품 검수, 계정·역할 권한 관리 (기초 데이터 비밀번호 admin1234!) */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminApiTest {

	private static final String SECRET = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ";
	private static final String PW = "admin1234!";
	private static long time = 1_798_000_000L; // 테스트끼리 같은 OTP 시간 칸을 다시 쓰지 않게 계속 앞으로

	@Autowired
	MockMvc mvc;
	@Autowired
	JdbcTemplate jdbc;
	@Autowired
	PersonalDataCrypto crypto;
	@Autowired
	List<RequestMappingHandlerMapping> mappings;
	@Autowired
	Clock clock;

	@TestConfiguration
	static class ClockConfig {
		@Bean
		@Primary
		Clock movingClock() {
			return new MovingClock();
		}
	}

	@BeforeEach
	void clock() {
		forward(300);
	}

	private void forward(long seconds) {
		time += seconds;
		((MovingClock) clock).set(Instant.ofEpochSecond(time));
	}

	private String otp(String secret) {
		return Totp.code(secret, Instant.ofEpochSecond(time));
	}

	private ResultActions send(MockHttpSession s, String path, String json) throws Exception {
		return mvc.perform(post("/api/admin" + path).session(s).contentType(MediaType.APPLICATION_JSON).content(json));
	}

	private ResultActions password(MockHttpSession s, String id, String pw) throws Exception {
		return send(s, "/login", "{\"adminId\":\"" + id + "\",\"password\":\"" + pw + "\"}");
	}

	private ResultActions code(MockHttpSession s, String code) throws Exception {
		return send(s, "/login/verify", "{\"code\":\"" + code + "\"}");
	}

	private static JsonNode body(ResultActions r) throws Exception {
		return JsonMapper.builder().build().readTree(r.andReturn().getResponse().getContentAsString());
	}

	/** OTP를 이미 등록한 계정으로 만들어 로그인 */
	private MockHttpSession login(String id) throws Exception {
		jdbc.update("UPDATE admin_user SET otp_secret_enc = ? WHERE admin_id = ? AND otp_secret_enc IS NULL", crypto.encrypt(SECRET), id);
		MockHttpSession s = new MockHttpSession();
		password(s, id, PW).andExpect(status().isOk()).andExpect(jsonPath("$.step").value("OTP")).andExpect(jsonPath("$.secret").doesNotExist());
		forward(60);
		code(s, otp(SECRET)).andExpect(status().isOk()).andExpect(jsonPath("$.step").value("DONE"));
		return s;
	}

	private String one(String sql, Object... args) {
		return jdbc.queryForObject(sql, String.class, args);
	}

	@Test
	void 처음_로그인하면_OTP_등록_번호는_한_번만() throws Exception {
		MockHttpSession s = new MockHttpSession();
		JsonNode r = body(password(s, "admin01", PW).andExpect(status().isOk()).andExpect(jsonPath("$.step").value("ENROLL"))
				.andExpect(header().string("Cache-Control", "no-store")));
		String secret = r.get("secret").asString();
		assertThat(r.get("uri").asString()).startsWith("otpauth://totp/").contains("secret=" + secret);
		mvc.perform(get("/api/admin/dashboard").session(s)).andExpect(status().isUnauthorized()); // 아직 로그인 전
		String code = otp(secret);
		code(s, code).andExpect(status().isOk()).andExpect(jsonPath("$.user.roleCode").value("SUPER"));
		mvc.perform(get("/api/admin/dashboard").session(s)).andExpect(status().isOk());
		String enc = one("SELECT otp_secret_enc FROM admin_user WHERE admin_id = 'admin01'");
		assertThat(enc).doesNotContain(secret);
		assertThat(crypto.decrypt(enc)).isEqualTo(secret);

		MockHttpSession other = new MockHttpSession();
		password(other, "admin01", PW).andExpect(jsonPath("$.step").value("OTP"));
		code(other, code).andExpect(status().isBadRequest()); // 방금 쓴 번호
		forward(30);
		code(other, otp(secret)).andExpect(status().isOk());
		assertThat(one("SELECT access_type FROM admin_access_log WHERE admin_id = 'admin01' ORDER BY log_no DESC LIMIT 1")).isEqualTo("LOGIN");
	}

	@Test
	void 등록_전에_처음부터_다시_로그인해도_같은_QR() throws Exception {
		MockHttpSession s = new MockHttpSession();
		String first = body(password(s, "op_admin", PW).andExpect(jsonPath("$.step").value("ENROLL"))).get("secret").asString();
		code(s, "000000"); // 앱에 찍은 뒤 번호를 잘못 넣음
		String again = body(password(s, "op_admin", PW).andExpect(jsonPath("$.step").value("ENROLL"))).get("secret").asString();
		assertThat(again).isEqualTo(first); // 앱에 등록해 둔 키가 그대로 맞음
		String other = body(password(new MockHttpSession(), "op_admin", PW)).get("secret").asString();
		assertThat(other).isNotEqualTo(first); // 다른 브라우저는 새 키
		code(s, otp(first)).andExpect(status().isOk());
		assertThat(crypto.decrypt(one("SELECT otp_secret_enc FROM admin_user WHERE admin_id = 'op_admin'"))).isEqualTo(first);
	}

	@Test
	void 비밀번호와_OTP를_합쳐_5번_틀리면_잠기고_최고관리자가_풂() throws Exception {
		jdbc.update("UPDATE admin_user SET otp_secret_enc = ? WHERE admin_id = 'cs_admin'", crypto.encrypt(SECRET));
		jdbc.update("UPDATE admin_login SET login_fail_count = 0, locked_at = NULL WHERE admin_id = 'cs_admin'");
		MockHttpSession s = new MockHttpSession();
		for (int i = 0; i < 2; i++) {
			password(s, "cs_admin", "wrong").andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.message").value("아이디 또는 비밀번호가 일치하지 않습니다."));
		}
		for (int i = 0; i < 2; i++) { // 비밀번호를 맞혀도 횟수는 그대로
			password(s, "cs_admin", PW).andExpect(status().isOk());
			code(s, "000000x").andExpect(status().isBadRequest());
		}
		password(s, "cs_admin", PW).andExpect(status().isOk());
		code(s, "abc").andExpect(jsonPath("$.message").value("5회 인증 실패로 잠긴 계정입니다. 최고관리자에게 잠금 해제를 요청해 주십시오."));
		forward(86400 * 30);
		password(s, "cs_admin", PW).andExpect(status().isBadRequest()); // 시간이 지나도 안 풀림

		MockHttpSession admin = login("admin01");
		mvc.perform(get("/api/admin/dashboard").session(admin)).andExpect(jsonPath("$.todos[?(@.code == 'LOCKED')].count").value(1));
		send(admin, "/accounts/cs_admin/unlock", "{}").andExpect(status().isNoContent());
		login("cs_admin");
		assertThat(one("SELECT login_fail_count FROM admin_login WHERE admin_id = 'cs_admin'")).isEqualTo("0");
	}

	@Test
	void 없는_아이디는_틀린_비밀번호와_같은_문장() throws Exception {
		password(new MockHttpSession(), "nobody", "x").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("아이디 또는 비밀번호가 일치하지 않습니다."));
	}

	@Test
	void 모든_운영자_주소에_권한_표시가_있음() {
		int n = 0;
		for (RequestMappingHandlerMapping m : mappings) {
			for (var e : m.getHandlerMethods().entrySet()) {
				if (e.getKey().getPatternValues().stream().anyMatch(p -> p.startsWith("/api/admin"))) {
					HandlerMethod h = e.getValue();
					assertThat(h.getMethodAnnotation(AdminAllow.class)).as(e.getKey().toString()).isNotNull();
					n++;
				}
			}
		}
		assertThat(n).isGreaterThan(15);
	}

	@Test
	void 역할마다_할_수_있는_일만() throws Exception {
		mvc.perform(get("/api/admin/products")).andExpect(status().isUnauthorized());
		MockHttpSession md = login("md_admin");
		mvc.perform(get("/api/admin/products").session(md).param("status", "ALL")).andExpect(status().isOk());
		mvc.perform(get("/api/admin/accounts").session(md)).andExpect(status().isForbidden());
		send(md, "/roles/MD/permissions", "{\"permissions\":[\"MEMBER_VIEW\"],\"reason\":\"x\"}").andExpect(status().isForbidden());
		mvc.perform(get("/api/admin/dashboard").session(md)).andExpect(jsonPath("$.todos.length()").value(1));
		MockHttpSession cs = login("cs_admin");
		mvc.perform(get("/api/admin/products").session(cs)).andExpect(status().isForbidden());
		mvc.perform(get("/api/admin/dashboard").session(cs)).andExpect(jsonPath("$.inspects.length()").value(0));

		// 권한을 빼면 로그인해 있던 사람에게도 바로
		MockHttpSession admin = login("admin01");
		send(admin, "/roles/MD/permissions", "{\"permissions\":[\"SELLER_MANAGE\"],\"reason\":\"검수 담당 변경\"}").andExpect(status().isNoContent());
		mvc.perform(get("/api/admin/products").session(md)).andExpect(status().isForbidden());
		assertThat(jdbc.queryForMap("SELECT action_type, prev_role_code, role_code, reason FROM admin_role_history WHERE admin_id = 'md_admin'"
				+ " ORDER BY history_no DESC LIMIT 1")).containsEntry("action_type", "CHANGE").containsEntry("prev_role_code", "MD")
				.containsEntry("role_code", "MD").containsEntry("reason", "역할 권한 변경: −상품 검수 / 검수 담당 변경");
		assertThat(one("SELECT access_type FROM admin_access_log WHERE admin_id = 'admin01' ORDER BY log_no DESC LIMIT 1")).isEqualTo("UPDATE");
		send(admin, "/roles/SUPER/permissions", "{\"permissions\":[],\"reason\":\"x\"}").andExpect(status().isBadRequest());
		send(admin, "/roles/CS/permissions", "{\"permissions\":[\"ADMIN_MANAGE\"],\"reason\":\"x\"}").andExpect(status().isBadRequest());
		send(admin, "/roles/CS/permissions", "{\"permissions\":[\"NOPE\"],\"reason\":\"x\"}").andExpect(status().isBadRequest());
	}

	@Test
	void 대시보드_그래프는_날마다_방문자_페이지뷰_가입자_결제완료() throws Exception {
		MockHttpSession md = login("md_admin");
		// 방문: 한 브라우저가 두 화면, 다른 브라우저가 한 화면, 검색 로봇은 세지 않음
		var first = mvc.perform(post("/api/visits")).andExpect(status().isNoContent()).andReturn().getResponse().getCookie("VISITOR_KEY");
		assertThat(first).isNotNull();
		mvc.perform(post("/api/visits").cookie(first)).andExpect(status().isNoContent());
		mvc.perform(post("/api/visits")).andExpect(status().isNoContent());
		mvc.perform(post("/api/visits").header("User-Agent", "Mozilla/5.0 (compatible; Googlebot/2.1)")).andExpect(status().isNoContent());
		assertThat(jdbc.queryForList("SELECT DISTINCT created_by FROM visit_daily", String.class)).containsExactly("SYSTEM");

		String today = one("SELECT visit_date FROM visit_daily LIMIT 1");
		// 오늘로 옮긴 가입 1명·결제 1건
		jdbc.update("UPDATE member_account SET created_at = ? WHERE member_id = 'doha90'", today + " 00:00:00");
		jdbc.update("UPDATE orders SET paid_at = ? WHERE order_no = '20261128000001'", today + " 23:59:59");
		int members = Integer.parseInt(one("SELECT COUNT(*) FROM member_account WHERE status <> 'WITHDRAWN'"));
		mvc.perform(get("/api/admin/dashboard").session(md)).andExpect(status().isOk())
				.andExpect(jsonPath("$.stats.days.length()").value(30))
				.andExpect(jsonPath("$.stats.days[29].date").value(today))
				.andExpect(jsonPath("$.stats.days[29].visitors").value(2))
				.andExpect(jsonPath("$.stats.days[29].pageViews").value(3))
				.andExpect(jsonPath("$.stats.days[29].joins").value(1))
				.andExpect(jsonPath("$.stats.days[29].paidOrders").value(1))
				.andExpect(jsonPath("$.stats.days[28].visitors").value(0))
				.andExpect(jsonPath("$.stats.memberTotal").value(members))
				.andExpect(jsonPath("$.stats.sales").value(org.hamcrest.Matchers.nullValue())); // 상품 담당은 매출을 볼 수 없음
		// 오늘 매출 = 오늘 결제 − 오늘 환불
		jdbc.update("UPDATE payment SET completed_at = ? WHERE status = 'COMPLETED' AND order_no = (SELECT order_no FROM (SELECT order_no FROM payment WHERE tx_type = 'CANCEL' AND status = 'COMPLETED' AND amount < 0 LIMIT 1) p)", today + " 23:59:59");
		int sales = Integer.parseInt(one("SELECT SUM(amount) FROM payment WHERE status = 'COMPLETED' AND DATE(completed_at) = '" + today + "'"));
		int past = Integer.parseInt(one("SELECT COALESCE(SUM(amount), 0) FROM payment WHERE status = 'COMPLETED' AND DATE(completed_at) = DATE('" + today + "') - INTERVAL 29 DAY"));
		mvc.perform(get("/api/admin/dashboard").session(login("admin01"))).andExpect(status().isOk())
				.andExpect(jsonPath("$.stats.sales.length()").value(30))
				.andExpect(jsonPath("$.stats.sales[29]").value(sales))
				.andExpect(jsonPath("$.stats.sales[0]").value(past));
	}

	@Test
	void 쓰지_않으면_로그아웃() throws Exception {
		MockHttpSession s = login("admin01");
		forward(29 * 60);
		mvc.perform(get("/api/admin/dashboard").session(s)).andExpect(status().isOk());
		forward(29 * 60);
		mvc.perform(get("/api/admin/dashboard").session(s)).andExpect(status().isOk());
		forward(31 * 60);
		mvc.perform(get("/api/admin/dashboard").session(s)).andExpect(status().isUnauthorized());
	}

	@Test
	void 상품_검수_승인_반려() throws Exception {
		String code = "1000123";
		jdbc.update("UPDATE product SET inspect_status = 'PENDING', inspect_approved_at = NULL WHERE product_code = ?", code);
		MockHttpSession md = login("md_admin");
		mvc.perform(get("/api/admin/products").session(md)).andExpect(jsonPath("$.status").value("PENDING"))
				.andExpect(jsonPath("$.rows[0].row.productCode").value(code)).andExpect(jsonPath("$.rows[0].row.sellerName").isNotEmpty());
		mvc.perform(get("/api/admin/products/" + code).session(md)).andExpect(status().isOk())
				.andExpect(jsonPath("$.product.form.notice.madeIn").isNotEmpty()).andExpect(jsonPath("$.categoryPath").isNotEmpty());
		jdbc.update("UPDATE brand b JOIN product p ON p.brand_id = b.brand_id SET b.status = 'PAUSED' WHERE p.product_code = ?", code);
		mvc.perform(get("/api/admin/products/" + code).session(md)).andExpect(jsonPath("$.row.status").value("ACTIVE"))
				.andExpect(jsonPath("$.row.brandStatus").value("PAUSED"));
		mvc.perform(get("/api/admin/products/9").session(md)).andExpect(status().isNotFound());
		send(md, "/products/" + code + "/inspect", "{\"approve\":false,\"reason\":\" \"}").andExpect(status().isBadRequest());
		send(md, "/products/" + code + "/inspect", "{\"reason\":\"x\"}").andExpect(status().isBadRequest());
		send(md, "/products/" + code + "/inspect", "{\"approve\":true}").andExpect(status().isNoContent());
		assertThat(one("SELECT CONCAT(action_type, ':', actor_type, ':', created_by) FROM product_inspect_history WHERE product_code = ?"
				+ " ORDER BY history_no DESC LIMIT 1", code)).isEqualTo("APPROVE:ADMIN:A:md_admin");
		send(md, "/products/" + code + "/inspect", "{\"approve\":true}").andExpect(status().isBadRequest()); // 이미 승인
		send(md, "/products/" + code + "/inspect", "{\"approve\":false,\"reason\":\"상표권 확인 필요\"}").andExpect(status().isNoContent());
		assertThat(one("SELECT inspect_status FROM product WHERE product_code = ?", code)).isEqualTo("REJECTED");
	}

	@Test
	void 계정_발급_임시_비밀번호는_바꿔야_로그인() throws Exception {
		MockHttpSession admin = login("admin01");
		String b = "{\"adminId\":\"cs_two\",\"name\":\"김새별\",\"email\":\"cs2@hmall.example\",\"roleCode\":\"CS\",\"reason\":\"상담 인원 충원\"}";
		String temp = body(send(admin, "/accounts", b).andExpect(status().isOk())).get("tempPassword").asString();
		send(admin, "/accounts", b).andExpect(status().isBadRequest());
		assertThat(one("SELECT CONCAT(action_type, ':', role_code) FROM admin_role_history WHERE admin_id = 'cs_two'")).isEqualTo("GRANT:CS");

		MockHttpSession s = new MockHttpSession();
		String secret = body(password(s, "cs_two", temp)).get("secret").asString();
		send(s, "/login/password", "{\"password\":\"newpass12!\",\"passwordConfirm\":\"newpass12!\"}").andExpect(status().isBadRequest()); // OTP 전
		password(s, "cs_two", temp);
		secret = body(password(s, "cs_two", temp)).get("secret").asString();
		code(s, otp(secret)).andExpect(jsonPath("$.step").value("PASSWORD"));
		mvc.perform(get("/api/admin/dashboard").session(s)).andExpect(status().isUnauthorized());
		send(s, "/login/password", "{\"password\":\"short\",\"passwordConfirm\":\"short\"}").andExpect(status().isBadRequest());
		send(s, "/login/password", "{\"password\":\"" + temp + "\",\"passwordConfirm\":\"" + temp + "\"}").andExpect(status().isBadRequest());
		send(s, "/login/password", "{\"password\":\"newpass12!\",\"passwordConfirm\":\"newpass12!\"}").andExpect(status().isOk())
				.andExpect(jsonPath("$.step").value("DONE"));
		mvc.perform(get("/api/admin/dashboard").session(s)).andExpect(status().isOk());

		// 초기화하면 바로 로그아웃되고 OTP부터 다시
		send(admin, "/accounts/cs_two/reset", "{}").andExpect(status().isOk()).andExpect(jsonPath("$.tempPassword").isNotEmpty());
		mvc.perform(get("/api/admin/dashboard").session(s)).andExpect(status().isUnauthorized());
		assertThat(one("SELECT otp_secret_enc FROM admin_user WHERE admin_id = 'cs_two'")).isNull();
	}

	@Test
	void 역할_변경_정지_퇴사와_이력() throws Exception {
		MockHttpSession admin = login("admin01");
		MockHttpSession mk = login("mk_admin");
		send(admin, "/accounts/admin01/status", "{\"status\":\"RETIRED\",\"reason\":\"x\"}").andExpect(status().isBadRequest()); // 자기 계정
		send(admin, "/accounts/mk_admin/role", "{\"roleCode\":\"MD\",\"reason\":\"\"}").andExpect(status().isBadRequest());
		send(admin, "/accounts/mk_admin/role", "{\"roleCode\":\"MD\",\"reason\":\"부서 이동\"}").andExpect(status().isNoContent());
		mvc.perform(get("/api/admin/products").session(mk)).andExpect(status().isOk());
		send(admin, "/accounts/mk_admin/status", "{\"status\":\"SUSPENDED\",\"reason\":\"휴직\"}").andExpect(status().isNoContent());
		mvc.perform(get("/api/admin/products").session(mk)).andExpect(status().isUnauthorized());
		password(new MockHttpSession(), "mk_admin", PW).andExpect(status().isForbidden());
		send(admin, "/accounts/mk_admin/status", "{\"status\":\"RETIRED\",\"reason\":\"퇴사\"}").andExpect(status().isNoContent());
		assertThat(jdbc.queryForMap("SELECT password_hash, otp_secret_enc FROM admin_user WHERE admin_id = 'mk_admin'"))
				.containsEntry("password_hash", null).containsEntry("otp_secret_enc", null);
		send(admin, "/accounts/mk_admin/reset", "{}").andExpect(status().isBadRequest());
		assertThat(jdbc.queryForList("SELECT action_type FROM admin_role_history WHERE admin_id = 'mk_admin' ORDER BY history_no DESC LIMIT 2",
				String.class)).containsExactly("REVOKE", "CHANGE");
		mvc.perform(get("/api/admin/accounts").session(admin)).andExpect(status().isOk()).andExpect(jsonPath("$.accounts.length()").value(5))
				.andExpect(jsonPath("$.permissions.length()").value(11))
				.andExpect(jsonPath("$.histories[?(@.adminId == 'mk_admin' && @.reason == '부서 이동')].prevRoleName").value("마케팅"))
				.andExpect(jsonPath("$.histories[?(@.adminId == 'mk_admin' && @.reason == '부서 이동')].roleName").value("상품 MD"));
		mvc.perform(get("/api/admin/access-logs").session(admin).param("type", "LOGIN")).andExpect(jsonPath("$.rows[0].accessType").value("LOGIN"));
	}

	@Test
	void 비밀번호_변경() throws Exception {
		MockHttpSession a = login("admin01");
		MockHttpSession b = login("admin01");
		send(a, "/password", "{\"current\":\"x\",\"password\":\"another12!\",\"passwordConfirm\":\"another12!\"}").andExpect(status().isBadRequest());
		send(a, "/password", "{\"current\":\"" + PW + "\",\"password\":\"another12!\",\"passwordConfirm\":\"another12!\"}")
				.andExpect(status().isNoContent());
		mvc.perform(get("/api/admin/dashboard").session(a)).andExpect(status().isOk());
		mvc.perform(get("/api/admin/dashboard").session(b)).andExpect(status().isUnauthorized());
	}

	/** 아이디 저장·자동 로그인을 켜고 로그인한 뒤 받은 쿠키 [아이디, 자동 로그인] */
	private Cookie[] remember(String id) throws Exception {
		jdbc.update("UPDATE admin_user SET otp_secret_enc = ? WHERE admin_id = ? AND otp_secret_enc IS NULL", crypto.encrypt(SECRET), id);
		MockHttpSession s = new MockHttpSession();
		var first = send(s, "/login", "{\"adminId\":\"" + id + "\",\"password\":\"" + PW + "\",\"saveId\":true,\"autoLogin\":true}")
				.andExpect(status().isOk()).andReturn().getResponse();
		assertThat(first.getCookie("ADMIN_AUTO")).isNull(); // 2차 인증 전에는 주지 않음
		forward(60);
		var r = code(s, otp(SECRET)).andExpect(status().isOk()).andReturn().getResponse();
		assertThat(r.getCookie("ADMIN_AUTO").isHttpOnly()).isTrue();
		assertThat(r.getCookie("ADMIN_AUTO").getPath()).isEqualTo("/api/admin");
		return new Cookie[] { r.getCookie("ADMIN_ID"), r.getCookie("ADMIN_AUTO") };
	}

	private ResultActions dashboard(Cookie... cookies) throws Exception {
		return mvc.perform(get("/api/admin/dashboard").session(new MockHttpSession()).cookie(cookies));
	}

	@Test
	void 자동_로그인과_아이디_저장() throws Exception {
		Cookie[] c = remember("admin01");
		mvc.perform(get("/api/admin/me").cookie(c[0])).andExpect(jsonPath("$.savedId").value("admin01")).andExpect(jsonPath("$.user").doesNotExist())
				.andExpect(jsonPath("$.autoLoginDays").value(14));
		MockHttpSession s = new MockHttpSession();
		Cookie now = mvc.perform(get("/api/admin/me").session(s).cookie(c)).andExpect(jsonPath("$.user.adminId").value("admin01"))
				.andExpect(jsonPath("$.autoLogin").value(true)).andReturn().getResponse().getCookie("ADMIN_AUTO");
		assertThat(now.getValue()).isNotEqualTo(c[1].getValue()); // 쓸 때마다 새 토큰
		assertThat(dashboard(c[1]).andExpect(status().isOk()).andReturn().getResponse().getCookie("ADMIN_AUTO")).isNull(); // 동시에 온 요청
		assertThat(one("SELECT access_detail FROM admin_access_log WHERE admin_id = 'admin01' ORDER BY log_no DESC LIMIT 1")).isEqualTo("자동 로그인");
		forward(31 * 60); // 쓰지 않아 끝난 세션도 이 기기에서는 이어짐
		dashboard(c[1]).andExpect(status().isUnauthorized()); // 바꾸기 전 토큰은 1분만
		now = mvc.perform(get("/api/admin/dashboard").session(s).cookie(now)).andExpect(status().isOk()).andReturn().getResponse().getCookie("ADMIN_AUTO");

		// 꾸민 쿠키, 다른 페이지의 쿠키
		dashboard(new Cookie("ADMIN_AUTO", "A" + now.getValue().substring(1) + "x")).andExpect(status().isUnauthorized());
		dashboard(new Cookie("PARTNER_AUTO", now.getValue())).andExpect(status().isUnauthorized());
		assertThat(one("SELECT COUNT(*) FROM admin_session WHERE refresh_token_hash = '" + now.getValue() + "'")).isEqualTo("0"); // 원문은 저장하지 않음

		var out = mvc.perform(post("/api/admin/logout").session(s).cookie(c[0], now)).andExpect(status().isNoContent()).andReturn().getResponse();
		assertThat(out.getCookie("ADMIN_AUTO").getMaxAge()).isZero();
		assertThat(out.getCookie("ADMIN_ID")).isNull(); // 저장한 아이디는 남음
		dashboard(now).andExpect(status().isUnauthorized()); // 로그아웃한 기기

		Cookie auto = remember("admin01")[1];
		forward(13 * 86400);
		auto = dashboard(auto).andExpect(status().isOk()).andReturn().getResponse().getCookie("ADMIN_AUTO");
		assertThat(auto.getMaxAge()).isLessThanOrEqualTo(86400);
		forward(2 * 86400);
		dashboard(auto).andExpect(status().isUnauthorized()); // 써도 기한은 늘어나지 않음
	}

	@Test
	void 비밀번호가_바뀌거나_정지되거나_잠기면_자동_로그인도_막힘() throws Exception {
		Cookie[] mine = remember("admin01");
		Cookie[] other = remember("admin01");
		MockHttpSession s = new MockHttpSession();
		mvc.perform(post("/api/admin/password").session(s).cookie(mine).contentType(MediaType.APPLICATION_JSON)
				.content("{\"current\":\"" + PW + "\",\"password\":\"another12!\",\"passwordConfirm\":\"another12!\"}"))
				.andExpect(status().isNoContent());
		dashboard(mine).andExpect(status().isOk()); // 바꾼 기기는 그대로
		assertThat(dashboard(other).andExpect(status().isUnauthorized()).andReturn().getResponse().getCookie("ADMIN_AUTO").getMaxAge()).isZero();

		Cookie[] mk = remember("mk_admin");
		jdbc.update("UPDATE admin_login SET locked_at = NOW() WHERE admin_id = 'mk_admin'");
		dashboard(mk).andExpect(status().isUnauthorized());
		jdbc.update("UPDATE admin_login SET locked_at = NULL WHERE admin_id = 'mk_admin'");
		dashboard(mk).andExpect(status().isUnauthorized()); // 잠겼을 때 끊은 기기는 풀려도 다시 로그인
		mk = remember("mk_admin");
		jdbc.update("UPDATE admin_login SET login_fail_count = 3 WHERE admin_id = 'mk_admin'");
		dashboard(mk).andExpect(status().isOk());
		assertThat(one("SELECT login_fail_count FROM admin_login WHERE admin_id = 'mk_admin'")).isEqualTo("3"); // 틀린 횟수는 그대로
		jdbc.update("UPDATE admin_user SET status = 'SUSPENDED' WHERE admin_id = 'mk_admin'");
		dashboard(mk).andExpect(status().isUnauthorized());
	}

	@Test
	void 로그인_기기_목록과_기기_로그아웃() throws Exception {
		jdbc.update("DELETE FROM admin_session");
		Cookie[] pc = remember("op_admin");
		Cookie[] home = remember("op_admin");
		MockHttpSession s = new MockHttpSession();
		mvc.perform(get("/api/admin/devices").session(s).cookie(pc)).andExpect(jsonPath("$.length()").value(2))
				.andExpect(jsonPath("$[?(@.current == true)].sessionNo").value(1)).andExpect(jsonPath("$[0].ipAddress").value("127.0.0.1"))
				.andExpect(jsonPath("$[0].refreshTokenHash").doesNotExist());
		MockHttpSession h = new MockHttpSession();
		mvc.perform(get("/api/admin/dashboard").session(h).cookie(home)).andExpect(status().isOk());
		send(s, "/devices/2/revoke", "{}").andExpect(status().isNoContent());
		mvc.perform(get("/api/admin/dashboard").session(h)).andExpect(status().isUnauthorized()); // 로그인해 있던 화면도 끊김
		dashboard(home).andExpect(status().isUnauthorized());

		remember("op_admin");
		send(s, "/devices/revoke-others", "{}").andExpect(status().isNoContent());
		mvc.perform(get("/api/admin/devices").session(s)).andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].current").value(true));

		// 최고관리자가 다른 운영자의 기기를 끊음, 다른 역할은 볼 수 없음
		send(s, "/accounts/admin01/devices/1/revoke", "{}").andExpect(status().isForbidden());
		MockHttpSession admin = login("admin01");
		mvc.perform(get("/api/admin/accounts/op_admin/devices").session(admin)).andExpect(jsonPath("$[0].ipAddress").value("127.0.0.***"));
		send(admin, "/accounts/op_admin/devices/1/revoke", "{}").andExpect(status().isNoContent());
		mvc.perform(get("/api/admin/dashboard").session(s)).andExpect(status().isUnauthorized());
		assertThat(one("SELECT updated_by FROM admin_session WHERE admin_id = 'op_admin' AND session_no = 1")).isEqualTo("A:admin01");

		// 이용 정지·초기화하면 모두 끊김
		remember("op_admin");
		send(admin, "/accounts/op_admin/status", "{\"status\":\"SUSPENDED\",\"reason\":\"휴직\"}").andExpect(status().isNoContent());
		assertThat(one("SELECT COUNT(*) FROM admin_session WHERE admin_id = 'op_admin' AND revoked_at IS NULL")).isEqualTo("0");
	}

	@Test
	void 대시보드_그림은_권한에_맞게() throws Exception {
		jdbc.update("UPDATE orders SET paid_at = ? WHERE order_no = (SELECT * FROM (SELECT MIN(order_no) FROM orders WHERE status = 'PAID') x)",
				java.time.LocalDate.now(clock).minusDays(1).atTime(21, 30));
		int week = java.time.LocalDate.now(clock).minusDays(1).getDayOfWeek().getValue() - 1;
		mvc.perform(get("/api/admin/dashboard").session(login("admin01")))
				.andExpect(jsonPath("$.charts.hours[?(@.week == " + week + " && @.hour == 21)].orders").exists())
				.andExpect(jsonPath("$.charts.tops[0].row.quantity").isNumber()).andExpect(jsonPath("$.charts.stocks").isArray());
		mvc.perform(get("/api/admin/dashboard").session(login("mk_admin"))).andExpect(jsonPath("$.charts.hours").isArray())
				.andExpect(jsonPath("$.charts.tops").value(org.hamcrest.Matchers.nullValue()));
	}

	/** 쇼핑몰 매출 목표: 최고관리자가 정하고 주문 관리 권한이 있으면 봄. 매출은 결제 원장의 결제 − 환불 */
	@Test
	void 쇼핑몰_매출_목표() throws Exception {
		MockHttpSession su = login("admin01");
		var now = java.time.YearMonth.now(clock);
		String ym = now.format(java.time.format.DateTimeFormatter.ofPattern("yyyyMM"));
		jdbc.update("DELETE FROM admin_sales_goal WHERE goal_ym = ?", ym);
		mvc.perform(get("/api/admin/dashboard").session(su)).andExpect(status().isOk()).andExpect(jsonPath("$.goal.goalAmount").doesNotExist())
				.andExpect(jsonPath("$.goal.editable").value(true));
		goal(su, now.toString(), "30000000").andExpect(status().isOk()).andExpect(jsonPath("$.goalAmount").value(30000000));
		long sales = jdbc.queryForObject("SELECT COALESCE(SUM(amount), 0) FROM payment WHERE status = 'COMPLETED' AND completed_at >= ?", Long.class,
				now.atDay(1).atStartOfDay());
		mvc.perform(get("/api/admin/dashboard").session(su)).andExpect(jsonPath("$.goal.salesAmount").value(sales))
				.andExpect(jsonPath("$.goal.goalAmount").value(30000000));
		goal(su, now.toString(), "40000000").andExpect(jsonPath("$.goalAmount").value(40000000)); // 다시 정하면 고침 (1행 그대로)
		assertThat(one("SELECT CONCAT(COUNT(*), '|', MAX(updated_by)) FROM admin_sales_goal WHERE goal_ym = ?", ym)).isEqualTo("1|A:admin01");

		goal(su, now.minusMonths(1).toString(), "30000000").andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("지난달 목표는 변경할 수 없습니다."));
		goal(su, now.plusMonths(12).toString(), "30000000").andExpect(status().isBadRequest());
		goal(su, "2026-13", "30000000").andExpect(status().isBadRequest());
		goal(su, now.toString(), "9999").andExpect(status().isBadRequest());
		goal(su, now.toString(), "-1").andExpect(status().isBadRequest());
		goal(su, now.toString(), "100000000001").andExpect(status().isBadRequest());
		mvc.perform(get("/api/admin/sales-goals").session(su)).andExpect(status().isOk()).andExpect(jsonPath("$.months.length()").value(12))
				.andExpect(jsonPath("$.months[0]").value(now.toString()));
		goal(su, now.toString(), "null").andExpect(status().isOk()).andExpect(jsonPath("$.goalAmount").doesNotExist());

		MockHttpSession cs = login("cs_admin"); // 주문 관리는 있고 운영자 계정 관리는 없음
		mvc.perform(get("/api/admin/dashboard").session(cs)).andExpect(jsonPath("$.goal.editable").value(false));
		goal(cs, now.toString(), "30000000").andExpect(status().isForbidden());
		mvc.perform(get("/api/admin/sales-goals").session(cs)).andExpect(status().isForbidden());
		MockHttpSession mk = login("mk_admin"); // 주문 관리가 없으면 매출을 보내지 않음
		mvc.perform(get("/api/admin/dashboard").session(mk)).andExpect(status().isOk()).andExpect(jsonPath("$.goal").doesNotExist());
	}

	private ResultActions goal(MockHttpSession s, String month, String amount) throws Exception {
		return mvc.perform(post("/api/admin/sales-goals").session(s).contentType(MediaType.APPLICATION_JSON)
				.content("{\"month\":\"" + month + "\",\"amount\":" + amount + "}"));
	}

	@Test
	void 스스로_다시_부르는_요청은_사용_시간을_늘리지_않음() throws Exception {
		MockHttpSession s = login("admin01");
		for (int i = 0; i < 2; i++) {
			forward(14 * 60);
			mvc.perform(get("/api/admin/dashboard").session(s).header("X-Auto-Refresh", "1")).andExpect(status().isOk());
		}
		forward(3 * 60); // 사람이 쓴 지 31분
		mvc.perform(get("/api/admin/dashboard").session(s).header("X-Auto-Refresh", "1")).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/admin/dashboard").session(s)).andExpect(status().isUnauthorized());
	}
}
