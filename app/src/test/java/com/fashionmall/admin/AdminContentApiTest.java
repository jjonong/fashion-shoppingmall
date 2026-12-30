package com.fashionmall.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.time.ZoneId;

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

import com.fashionmall.admin.service.AdminLoginService;
import com.fashionmall.admin.web.AdminSession;
import com.fashionmall.benefit.service.BenefitException;
import com.fashionmall.benefit.service.CouponIssueService;
import com.fashionmall.common.crypto.PersonalDataCrypto;
import com.fashionmall.community.service.ReviewWriteService;

import tools.jackson.databind.json.JsonMapper;

/** 운영자 리뷰 숨김과 쿠폰 관리 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminContentApiTest {

	private static final LocalDateTime NOW = LocalDateTime.now(ZoneId.of("Asia/Seoul")).withNano(0);
	/** jiwoo01의 코트 리뷰 (포토, 게시 중) */
	private static final String REVIEW = "/reviews/20261120000001/1";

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
	ReviewWriteService reviewWriteService;
	@Autowired
	CouponIssueService issueService;

	private MockHttpSession admin(String id) {
		jdbc.update("UPDATE admin_user SET otp_secret_enc = ? WHERE admin_id = ?", crypto.encrypt("GEZDGNBVGY3TQOJQ"), id);
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.setSession(new MockHttpSession());
		adminSession.start(request, adminLoginService.current(id));
		return (MockHttpSession) request.getSession();
	}

	private ResultActions send(MockHttpSession s, String path, String json) throws Exception {
		return mvc.perform(post("/api/admin" + path).session(s).contentType(MediaType.APPLICATION_JSON).content(json.replace('\'', '"')));
	}

	private ResultActions read(MockHttpSession s, String path) throws Exception {
		return mvc.perform(get("/api/admin" + path).session(s));
	}

	private void bad(ResultActions r, String message) throws Exception {
		r.andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", containsString(message)));
	}

	private String one(String sql) {
		return jdbc.queryForObject(sql, String.class);
	}

	private String stat() {
		return one("SELECT CONCAT_WS('|', review_count, rating_sum, size_small_count + size_true_count + size_large_count) FROM product_stat WHERE product_code = '1000123'");
	}

	/** 원본 리뷰에서 다시 센 값 */
	private String counted() {
		return one("SELECT CONCAT_WS('|', COUNT(*), SUM(rating), COUNT(size_fit_type)) FROM product_review WHERE product_code = '1000123' AND status = 'ACTIVE'");
	}

	// ---------------------------------------------------------------- 리뷰

	@Test
	void 리뷰를_숨기면_상품_화면과_집계에서_빠지고_다시_게시하면_돌아온다() throws Exception {
		MockHttpSession s = admin("cs_admin");
		String before = stat();
		bad(send(s, REVIEW + "/hide", "{'reason':' '}"), "숨김 사유");
		send(s, REVIEW + "/hide", "{'reason':'개인정보 노출'}").andExpect(status().isOk());
		assertThat(stat()).isEqualTo(counted()).isNotEqualTo(before);
		mvc.perform(get("/api/products/1000123")).andExpect(jsonPath("$..reviews[?(@.content =~ /.*정사이즈로 딱.*/)]").isEmpty());
		assertThat(one("SELECT CONCAT_WS('|', access_type, member_id, order_no, access_detail) FROM admin_access_log WHERE admin_id = 'cs_admin' ORDER BY log_no DESC LIMIT 1"))
				.isEqualTo("UPDATE|jiwoo01|20261120000001|리뷰 숨김(상품 1000123). 사유: 개인정보 노출");
		bad(send(s, REVIEW + "/hide", "{'reason':'또'}"), "이미 숨긴");
		read(s, "/reviews?status=HIDDEN").andExpect(jsonPath("$.total").value(1)).andExpect(jsonPath("$.reviews[0].hiddenBy").value("A:cs_admin"))
				.andExpect(jsonPath("$.reviews[0].memberId").value("jiwoo01"));
		assertThat(reviewWriteService.mine("jiwoo01").written()).anySatisfy(w -> assertThat(w.hideReason()).isEqualTo("개인정보 노출"));

		send(s, REVIEW + "/show", "{'reason':'작성자가 이의 제기'}").andExpect(status().isOk());
		assertThat(stat()).isEqualTo(before).isEqualTo(counted());
		assertThat(one("SELECT CONCAT_WS('|', status, hide_reason, hidden_at) FROM product_review WHERE order_no = '20261120000001' AND item_no = 1")).isEqualTo("ACTIVE");
		assertThat(reviewWriteService.mine("jiwoo01").written()).noneMatch(w -> w.edited());
	}

	@Test
	void 숨긴_리뷰도_작성자가_지울_수_있고_집계는_한_번만_빠진다() throws Exception {
		MockHttpSession s = admin("cs_admin");
		send(s, REVIEW + "/hide", "{'reason':'광고'}").andExpect(status().isOk());
		String hidden = stat();
		reviewWriteService.delete("jiwoo01", "20261120000001", 1);
		assertThat(stat()).isEqualTo(hidden).isEqualTo(counted());
		send(s, REVIEW + "/show", "{'reason':'x'}").andExpect(status().isNotFound());
	}

	@Test
	void 리뷰_찾기와_숨긴_리뷰_사진() throws Exception {
		MockHttpSession s = admin("cs_admin");
		read(s, "/reviews").andExpect(jsonPath("$.total").value(21)).andExpect(jsonPath("$.reviews.length()").value(20));
		read(s, "/reviews?q=1000123&photo=true").andExpect(jsonPath("$.total").value(6));
		mvc.perform(get("/api/admin/reviews").param("q", "100%_").session(s)).andExpect(jsonPath("$.total").value(0)); // 특수 문자도 글자 그대로
		read(s, "/reviews?q=atelier").andExpect(jsonPath("$.total").value(Integer.parseInt(
				one("SELECT COUNT(*) FROM product_review r JOIN product p USING (product_code) WHERE p.brand_id = 'atelier-noon'"))));
		read(admin("md_admin"), "/reviews").andExpect(status().isForbidden());

		// 회원 조회 권한이 없으면 작성자 아이디를 가림
		jdbc.update("DELETE FROM admin_role_permission WHERE role_code = 'CS' AND permission_type = 'MEMBER_VIEW'");
		read(s, "/reviews?q=20261120000001").andExpect(jsonPath("$.reviews[0].writer").value("ji***")).andExpect(jsonPath("$.reviews[0].memberId").value(nullValue()));

		// 저장된 파일이 없으면 404, 작성자가 지운 리뷰는 파일이 있어도 404
		read(s, "/reviews/photos/202612/none.jpg").andExpect(status().isNotFound());
	}

	// ---------------------------------------------------------------- 쿠폰

	private static String coupon(String extra) {
		return "{'couponName':'새해 5천원','couponType':'CART','discountType':'AMOUNT','discountValue':5000,'minOrderAmount':30000,'burdenType':'PLATFORM',"
				+ "'issueType':'DOWNLOAD','perMemberLimit':1,'issueStartAt':'" + NOW.minusDays(1) + "','issueEndAt':'" + NOW.plusDays(10) + "','validDays':7" + extra + "}";
	}

	private String create(MockHttpSession s, String json) throws Exception {
		return JsonMapper.builder().build().readTree(send(s, "/coupons", json).andExpect(status().isOk()).andReturn().getResponse().getContentAsString())
				.get("couponCode").asString();
	}

	@Test
	void 쿠폰을_만들면_고객이_받고_발급한_뒤에는_조건을_못_바꾼다() throws Exception {
		MockHttpSession s = admin("mk_admin");
		String code = create(s, coupon(",'targets':[{'categoryCode':'CLOTHING'},{'productCode':'1000123','excluded':true}]"));
		assertThat(code).matches("CP\\d{10}");
		send(s, "/coupons/" + code, coupon(",'targets':[]").replace("5000,", "7000,")).andExpect(status().isOk()); // 발급 전에는 모두 고칠 수 있음
		assertThat(issueService.download("jiwoo01", code).discountText()).isEqualTo("7,000원");
		read(s, "/coupons/" + code).andExpect(jsonPath("$.locked").value(true)).andExpect(jsonPath("$.stats.activeCount").value(1))
				.andExpect(jsonPath("$.state").value("ISSUING")).andExpect(jsonPath("$.targets").isEmpty());

		send(s, "/coupons/" + code, coupon(",'issueLimitCount':1").replace("새해 5천원", "새해 7천원")).andExpect(status().isOk());
		assertThat(one("SELECT CONCAT_WS('|', coupon_name, discount_value, issue_limit_count, updated_by) FROM coupon WHERE coupon_code = '" + code + "'"))
				.isEqualTo("새해 7천원|7000|1|A:mk_admin");
		read(s, "/coupons?state=SOLD_OUT").andExpect(jsonPath("$.coupons[0].couponCode").value(code));
		read(s, "/coupons?q=새해 7천원").andExpect(jsonPath("$.total").value(1));
		read(s, "/coupons?q=hmallwinter&issueType=CODE").andExpect(jsonPath("$.total").value(1));

		send(s, "/coupons/" + code, coupon(",'issueLimitCount':10")).andExpect(status().isOk());
		send(s, "/coupons/" + code + "/state", "{'action':'PAUSE'}").andExpect(status().isOk());
		assertThatThrownBy(() -> issueService.download("doha90", code)).isInstanceOf(BenefitException.class);
		send(s, "/coupons/" + code + "/state", "{'action':'RESUME'}").andExpect(status().isOk());
		send(s, "/coupons/" + code + "/state", "{'action':'END'}").andExpect(status().isOk());
		bad(send(s, "/coupons/" + code + "/state", "{'action':'RESUME'}"), "끝난 쿠폰");
		assertThatThrownBy(() -> issueService.download("doha90", code)).hasMessageContaining("발급이 끝난");
		assertThat(one("SELECT status FROM member_coupon WHERE coupon_code = '" + code + "'")).isEqualTo("ACTIVE"); // 받은 쿠폰은 그대로
	}

	@Test
	void 틀린_쿠폰은_만들지_않는다() throws Exception {
		MockHttpSession s = admin("mk_admin");
		String ok = coupon("");
		String n = one("SELECT COUNT(*) FROM coupon");
		bad(send(s, "/coupons", ok.replace("'AMOUNT','discountValue':5000", "'RATE','discountValue':101")), "1~100%");
		bad(send(s, "/coupons", ok.replace("'PLATFORM'", "'BRAND'")), "브랜드를 선택해야");
		bad(send(s, "/coupons", ok.replace("'PLATFORM'", "'SHARED','brandId':'atelier-noon','brandBurdenRate':100")), "부담 비율");
		bad(send(s, "/coupons", ok.replace("'DOWNLOAD'", "'AUTO'")), "자동 발급 조건");
		bad(send(s, "/coupons", ok.replace("'DOWNLOAD'", "'AUTO','autoIssueType':'GRADE'")), "회원 등급");
		bad(send(s, "/coupons", ok.replace("'DOWNLOAD'", "'CODE','promoCode':'hmallwinter'")), "이미 사용 중인 쿠폰 번호");
		bad(send(s, "/coupons", coupon(",'validEndAt':'" + NOW.plusDays(20) + "'")), "중 하나로");
		bad(send(s, "/coupons", ok.replace("'validDays':7", "'validEndAt':'" + NOW.plusDays(5) + "'")), "늦을 수 없습니다");
		bad(send(s, "/coupons", ok.replace(NOW.plusDays(10).toString(), NOW.minusDays(2).toString())), "시작일시보다 뒤");
		assertThat(one("SELECT COUNT(*) FROM coupon")).isEqualTo(n);
		// 대상은 쿠폰을 넣은 뒤 검사 (실제로는 함께 롤백, 테스트 트랜잭션에는 남음)
		bad(send(s, "/coupons", coupon(",'targets':[{'productCode':'9999999'}]")), "없는 상품");
		bad(send(s, "/coupons", coupon(",'brandId':'sora-studio','targets':[{'productCode':'1000123'}]")), "이 브랜드의 상품이 아닙니다");
		bad(send(s, "/coupons", coupon(",'targets':[{'categoryCode':'SHOES'},{'categoryCode':'SHOES'}]")), "두 번");
		send(admin("cs_admin"), "/coupons", ok).andExpect(status().isForbidden());
	}

	@Test
	void 회원에게_지급하고_쓰지_않은_쿠폰만_회수한다() throws Exception {
		MockHttpSession s = admin("mk_admin");
		bad(send(s, "/coupons/CP2026120005/give", "{'memberIds':['jiwoo01'],'reason':'사과'}"), "운영자 지급");
		String code = create(s, coupon("").replace("'DOWNLOAD'", "'ADMIN'"));
		String withdrawn = one("SELECT member_id FROM member_account WHERE status = 'WITHDRAWN' LIMIT 1");
		send(s, "/coupons/" + code + "/give", "{'memberIds':['jiwoo01',' Doha90 ','jiwoo01','nobody99','" + withdrawn + "'],'reason':'배송 지연 사과'}")
				.andExpect(status().isOk()).andExpect(jsonPath("$.count").value(2)).andExpect(jsonPath("$.failed.length()").value(2));
		assertThat(one("SELECT issued_count FROM coupon WHERE coupon_code = '" + code + "'")).isEqualTo("2");
		assertThat(one("SELECT COUNT(*) FROM admin_access_log WHERE admin_id = 'mk_admin' AND access_detail LIKE '쿠폰 지급%배송 지연 사과'")).isEqualTo("2");
		send(s, "/coupons/" + code + "/give", "{'memberIds':['jiwoo01'],'reason':'또'}").andExpect(jsonPath("$.failed[0].reason").value("이미 받은 쿠폰입니다."));

		String no = one("SELECT member_coupon_no FROM member_coupon WHERE member_id = 'jiwoo01' AND coupon_code = '" + code + "'");
		send(s, "/coupons/" + code + "/held", "{'memberId':'jiwoo01'}").andExpect(jsonPath("$.coupons[0].status").value("ACTIVE"));
		String body = "{'memberId':'jiwoo01','memberCouponNo':" + no + ",'reason':'잘못 지급'}";
		bad(send(s, "/coupons/CP2026120005/revoke", body), "미사용 쿠폰만"); // 다른 쿠폰의 번호
		send(s, "/coupons/" + code + "/revoke", body).andExpect(status().isOk());
		assertThat(one("SELECT CONCAT_WS('|', status, revoked_at IS NOT NULL) FROM member_coupon WHERE member_id = 'jiwoo01' AND member_coupon_no = " + no))
				.isEqualTo("REVOKED|1");
		bad(send(s, "/coupons/" + code + "/revoke", body), "미사용 쿠폰만");
	}

	// ---------------------------------------------------------------- 포인트

	private int balance(String id) {
		return Integer.parseInt(one("SELECT point_balance FROM member_point WHERE member_id = '" + id + "'"));
	}

	private String lastPoint(String id) {
		return one("SELECT CONCAT_WS('|', change_type, change_point, after_point_balance, IFNULL(remaining_point, '-'), reason, created_by) FROM member_point_history"
				+ " WHERE member_id = '" + id + "' ORDER BY history_no DESC LIMIT 1");
	}

	@Test
	void 포인트는_이용_중인_회원에게만_한_번씩_지급() throws Exception {
		send(admin("cs_admin"), "/points/give", "{'memberIds':['jiwoo01'],'amount':1000,'reason':'x'}").andExpect(status().isForbidden());
		send(admin("cs_admin"), "/points/view", "{'memberId':'jiwoo01'}").andExpect(status().isForbidden());
		MockHttpSession s = admin("mk_admin");
		int before = balance("jiwoo01");
		String give = "{'memberIds':['JIWOO01','jiwoo01','minjae5','olduser9','nobody99'],'amount':3000,'reason':'배송 지연 보상'}";
		bad(send(s, "/points/give", give.replace("3000", "100001")), "1~100,000P");
		bad(send(s, "/points/give", give.replace("3000", "0")), "1~100,000P");
		bad(send(s, "/points/give", give.replace("배송 지연 보상", " ")), "사유");
		bad(send(s, "/points/give", "{'memberIds':[],'amount':3000,'reason':'x'}"), "1~100명");
		send(s, "/points/give", give).andExpect(jsonPath("$.count").value(1)).andExpect(jsonPath("$.failed.length()").value(3));
		assertThat(balance("jiwoo01")).isEqualTo(before + 3000);
		assertThat(lastPoint("jiwoo01")).isEqualTo("ADMIN|3000|" + (before + 3000) + "|3000|배송 지연 보상|A:mk_admin");
		assertThat(one("SELECT DATEDIFF(expires_at, NOW()) BETWEEN 364 AND 366 FROM member_point_history WHERE member_id = 'jiwoo01' ORDER BY history_no DESC LIMIT 1")).isEqualTo("1");
		assertThat(one("SELECT CONCAT_WS('|', access_type, member_id, access_detail) FROM admin_access_log WHERE admin_id = 'mk_admin' ORDER BY log_no DESC LIMIT 1"))
				.isEqualTo("UPDATE|jiwoo01|포인트 지급 3,000P. 사유: 배송 지연 보상");

		// 두 번 눌러도 한 번만, 1분이 지나면 다시 가능
		send(s, "/points/give", give).andExpect(jsonPath("$.count").value(0));
		assertThat(balance("jiwoo01")).isEqualTo(before + 3000);
		jdbc.update("UPDATE member_point_history SET created_at = created_at - INTERVAL 2 MINUTE WHERE member_id = 'jiwoo01' AND change_type = 'ADMIN'");
		send(s, "/points/give", give).andExpect(jsonPath("$.count").value(1));
	}

	@Test
	void 회수는_보유_포인트까지만_준_포인트부터_줄임() throws Exception {
		MockHttpSession s = admin("mk_admin");
		int before = balance("jiwoo01");
		String others = "SELECT COALESCE(SUM(remaining_point), 0) FROM member_point_history WHERE member_id = 'jiwoo01' AND change_type <> 'ADMIN' AND expires_at > NOW()";
		int earned = Integer.parseInt(one(others));
		send(s, "/points/give", "{'memberIds':['jiwoo01'],'amount':50000,'reason':'잘못 지급'}").andExpect(jsonPath("$.count").value(1));
		bad(send(s, "/points/take", "{'memberId':'jiwoo01','amount':0,'reason':'x'}"), "1P 이상");
		bad(send(s, "/points/take", "{'memberId':'jiwoo01','amount':5000}"), "사유");
		bad(send(s, "/points/take", "{'memberId':'nobody99','amount':5000,'reason':'x'}"), "등록되지 않은 회원");
		send(s, "/points/take", "{'memberId':'jiwoo01','amount':45000,'reason':'0을 하나 더 넣음'}").andExpect(status().isOk());
		bad(send(s, "/points/take", "{'memberId':'jiwoo01','amount':45000,'reason':'0을 하나 더 넣음'}"), "이미 회수했습니다");
		assertThat(lastPoint("jiwoo01")).isEqualTo("ADMIN|-45000|" + (before + 5000) + "|-|0을 하나 더 넣음|A:mk_admin");
		assertThat(one("SELECT remaining_point FROM member_point_history WHERE member_id = 'jiwoo01' AND change_type = 'ADMIN' AND change_point = 50000")).isEqualTo("5000");
		assertThat(Integer.parseInt(one(others))).isEqualTo(earned); // 구매로 모은 포인트는 그대로
		int have = balance("jiwoo01");
		send(s, "/points/view", "{'memberId':'JIWOO01'}").andExpect(jsonPath("$.points.balance").value(have)).andExpect(jsonPath("$.points.rows[0].changeName").value("운영자 조정"));
		bad(send(s, "/points/take", "{'memberId':'jiwoo01','amount':" + (have + 1) + ",'reason':'너무 많음'}"), "보다 많이");
		send(s, "/points/take", "{'memberId':'jiwoo01','amount':" + have + ",'reason':'모두 회수'}").andExpect(status().isOk());
		assertThat(balance("jiwoo01")).isZero();
		assertThat(Integer.parseInt(one(others))).isZero();
	}
}
