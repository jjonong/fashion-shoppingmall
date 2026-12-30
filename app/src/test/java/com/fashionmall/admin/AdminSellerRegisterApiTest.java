package com.fashionmall.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.ZoneId;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.admin.service.AdminLoginService;
import com.fashionmall.admin.web.AdminSession;
import com.fashionmall.common.crypto.PersonalDataCrypto;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 신규 입점 등록 → 대표 관리자 첫 로그인(새 비밀번호) → 브랜드 오픈, 정보 수정, 대표 관리자 교체 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminSellerRegisterApiTest {

	private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Seoul"));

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

	private MockHttpSession admin(String id) {
		jdbc.update("UPDATE admin_user SET otp_secret_enc = ? WHERE admin_id = ?", crypto.encrypt("GEZDGNBVGY3TQOJQ"), id);
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.setSession(new MockHttpSession());
		adminSession.start(request, adminLoginService.current(id));
		return (MockHttpSession) request.getSession();
	}

	private ResultActions send(MockHttpSession s, String path, String json) throws Exception {
		return mvc.perform(post("/api" + path).session(s).contentType(MediaType.APPLICATION_JSON).content(json.replace('\'', '"')));
	}

	private JsonNode body(ResultActions r) throws Exception {
		return JsonMapper.builder().build().readTree(r.andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
	}

	private String one(String sql) {
		return jdbc.queryForObject(sql, String.class);
	}

	private static String seller(LocalDate start) {
		return "{'sellerId':'lumen-lab','sellerName':'루멘랩 주식회사','ceoName':'이루멘','bizRegNo':'123-45-67890','taxType':'GENERAL',"
				+ "'bizZipcode':'04790','bizAddress1':'서울 성동구 성수이로 1','csPhone':'02-555-0101','csEmail':'cs@lumen.example.com','contractStartDate':'"
				+ start + "'}";
	}

	private static String brand(String id, String en) {
		return "{'brandId':'" + id + "','brandNameKo':'루멘','brandNameEn':'" + en + "','brandType':'DESIGNER','asManagerName':'루멘 고객센터',"
				+ "'asPhone':'02-555-0101','qualityWarranty':'소비자분쟁해결기준에 따름','baseShippingFee':3000,'freeShippingMinAmount':50000,"
				+ "'jejuExtraFee':3000,'remoteExtraFee':5000,'returnShippingFee':3000,'exchangeShippingFee':6000,'returnZipcode':'10881',"
				+ "'returnAddress1':'경기 파주시 회동길 1'}";
	}

	private static String master(String id, String email) {
		return "{'brandUserId':'" + id + "','name':'이대표','email':'" + email + "','phone':'010-5555-0101'}";
	}

	private static String register(LocalDate start) {
		return "{'seller':" + seller(start) + ",'commissionRate':25,'brand':" + brand("lumen", "LUMEN") + ",'master':"
				+ master("lm_admin", "lm@lumen.example.com") + "}";
	}

	/** 비밀번호 + 인증번호까지 */
	private JsonNode partnerLogin(MockHttpSession s, String id, String password) throws Exception {
		String code = body(send(s, "/partner/login", "{'brandUserId':'" + id + "','password':'" + password + "'}")).get("demoCode").asString();
		return body(send(s, "/partner/login/verify", "{'code':'" + code + "'}"));
	}

	@Test
	void 입점_등록부터_첫_로그인과_오픈까지() throws Exception {
		MockHttpSession s = admin("admin01");
		String temp = body(send(s, "/admin/sellers", register(TODAY))).get("tempPassword").asString();
		assertThat(one("SELECT CONCAT_WS('|', s.biz_reg_no, s.status, c.applied_from = s.contract_start_date, c.commission_rate, h.reason, h.created_by)"
				+ " FROM seller s JOIN seller_commission c USING (seller_id) JOIN seller_status_history h USING (seller_id) WHERE s.seller_id = 'lumen-lab'"))
				.isEqualTo("1234567890|ACTIVE|1|25.00|입점 계약 체결|A:admin01");
		assertThat(crypto.decrypt(one("SELECT brand_user_phone_enc FROM brand_user WHERE brand_user_id = 'lm_admin'"))).isEqualTo("01055550101");
		mvc.perform(get("/api/brands/lumen")).andExpect(status().isNotFound()); // 오픈 준비 중

		// 임시 비밀번호로는 인증번호까지 맞혀도 새 비밀번호를 정하기 전에는 들어갈 수 없음
		MockHttpSession p = new MockHttpSession();
		JsonNode step = partnerLogin(p, "lm_admin", temp);
		assertThat(step.get("passwordRequired").asBoolean()).isTrue();
		assertThat(step.has("user")).isFalse();
		mvc.perform(get("/api/partner/products/form").session(p)).andExpect(status().isUnauthorized());
		send(p, "/partner/login/password", "{'password':'TMP-abcd1234','passwordConfirm':'TMP-abcd1234'}").andExpect(status().isBadRequest());
		send(p, "/partner/login/password", "{'password':'lumen2026!','passwordConfirm':'lumen2026?'}").andExpect(status().isBadRequest());
		send(p, "/partner/login/password", "{'password':'lumen2026!','passwordConfirm':'lumen2026!'}").andExpect(status().isOk())
				.andExpect(jsonPath("$.user.brands[0].brandId").value("lumen"));
		mvc.perform(get("/api/partner/products/form").session(p)).andExpect(status().isOk()); // 오픈 전에도 상품을 준비할 수 있음
		send(p, "/partner/login/password", "{'password':'lumen2027!','passwordConfirm':'lumen2027!'}").andExpect(status().isBadRequest());

		send(s, "/admin/sellers/lumen-lab/brands/lumen/status", "{'status':'ACTIVE','reason':'오픈'}").andExpect(status().isOk());
		mvc.perform(get("/api/brands/lumen")).andExpect(status().isOk()).andExpect(jsonPath("$.data.shipping.baseShippingFee").value(3000));
	}

	@Test
	void 겹치는_값이나_틀린_값이면_아무것도_만들지_않음() throws Exception {
		MockHttpSession s = admin("admin01");
		String ok = register(TODAY);
		String[][] bad = { { "123-45-67890", "2148812345", "이미 등록된 사업자등록번호입니다." }, { "'LUMEN'", "'ATELIER NOON'", "이미 사용 중인 브랜드 영문명입니다." },
				{ "'brandId':'lumen'", "'brandId':'sora-studio'", "현재 사용 중이거나 이전에 사용한 브랜드 아이디입니다." },
				{ "'lm_admin'", "'an_admin'", "대표 관리자 아이디가 현재 사용 중이거나 이전에 사용한 아이디입니다." },
				{ "'lumen-lab'", "'noon-company'", "현재 사용 중이거나 이전에 사용한 입점사 아이디입니다." }, { "'lumen-lab'", "'new'", "입점사 아이디는 영문 소문자·숫자·하이픈 4~30자로 입력해 주십시오." },
				{ "'DESIGNER'", "'OWN'", "브랜드 유형을 선택해 주십시오." }, { "'baseShippingFee':3000", "'baseShippingFee':-1", "기본 배송비는 0원~100,000원으로 입력해 주십시오." },
				{ "010-5555-0101", "02-555-0101", "대표 관리자 휴대폰 번호를 확인해 주십시오. 로그인 인증번호가 해당 번호로 발송됩니다." } };
		for (String[] b : bad) {
			send(s, "/admin/sellers", ok.replace(b[0], b[1])).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value(b[2]));
			if (one("SELECT COUNT(*) FROM seller WHERE seller_id = 'lumen-lab'").equals("1")) { // 테스트 트랜잭션에 합쳐져 남은 행을 치움
				for (String t : new String[] { "brand_status_history", "brand_shipping_policy" }) {
					jdbc.update("DELETE FROM " + t + " WHERE brand_id = 'lumen'");
				}
				for (String t : new String[] { "brand", "seller_commission", "seller_status_history", "seller" }) {
					jdbc.update("DELETE FROM " + t + " WHERE seller_id = 'lumen-lab'");
				}
			}
		}
		send(admin("cs_admin"), "/admin/sellers", ok).andExpect(status().isForbidden());
	}

	@Test
	void 계약_시작_전에는_브랜드를_열_수_없음() throws Exception {
		MockHttpSession s = admin("admin01");
		send(s, "/admin/sellers", register(TODAY.plusDays(3))).andExpect(status().isOk());
		send(s, "/admin/sellers/lumen-lab/brands/lumen/status", "{'status':'ACTIVE','reason':'오픈'}").andExpect(status().isBadRequest());
	}

	@Test
	void 입점사와_브랜드_정보를_고치고_브랜드를_더함() throws Exception {
		MockHttpSession s = admin("md_admin");
		send(s, "/admin/sellers/noon-company", seller(TODAY)).andExpect(status().isOk());
		assertThat(one("SELECT CONCAT_WS('|', seller_name, biz_reg_no, contract_start_date, updated_by) FROM seller WHERE seller_id = 'noon-company'"))
				.isEqualTo("루멘랩 주식회사|2148812345|2026-08-01|A:md_admin"); // 사업자등록번호·계약 시작일은 그대로
		mvc.perform(get("/api/admin/sellers/noon-company/brands/atelier-noon").session(s)).andExpect(jsonPath("$.returnZipcode").value("10881"));
		send(s, "/admin/sellers/noon-company/brands/atelier-noon", brand("zzzz", "NOON").replace("'freeShippingMinAmount':50000", "'freeShippingMinAmount':null"))
				.andExpect(status().isOk());
		assertThat(one("SELECT CONCAT_WS('|', b.brand_name_en, b.status, b.like_count, p.free_shipping_min_amount IS NULL, p.updated_by) FROM brand b"
				+ " JOIN brand_shipping_policy p USING (brand_id) WHERE b.brand_id = 'atelier-noon'")).isEqualTo("NOON|ACTIVE|5|1|A:md_admin");
		send(s, "/admin/sellers/noon-company/brands", brand("noon-kids", "NOON KIDS")).andExpect(status().isOk());
		assertThat(one("SELECT status FROM brand WHERE brand_id = 'noon-kids' AND seller_id = 'noon-company'")).isEqualTo("PAUSED");
		send(s, "/admin/sellers/noon-company/brands/tread-lab", brand("tread-lab", "TREAD")).andExpect(status().isNotFound());
	}

	@Test
	void 브랜드_로고를_올리고_목록에서_보고_지움() throws Exception {
		MockHttpSession s = admin("md_admin");
		String path = "/admin/sellers/noon-company/brands/atelier-noon";
		String form = brand("atelier-noon", "ATELIER NOON");
		mvc.perform(multipart("/api/admin/brand-logos").file(picture()).session(s)).andExpect(status().isForbidden()); // 다른 사이트의 폼 전송
		mvc.perform(multipart("/api/admin/brand-logos").file(new MockMultipartFile("file", "a.png", "image/png", "글자".getBytes())).session(s)
				.header("X-Requested-With", "fetch")).andExpect(status().isBadRequest());
		String url = body(mvc.perform(multipart("/api/admin/brand-logos").file(picture()).session(s).header("X-Requested-With", "fetch"))).get("url").asString();
		mvc.perform(get(url)).andExpect(status().isOk());

		send(s, path, form.replace("}", ",'logoUrl':'https://example.com/a.png'}")).andExpect(status().isBadRequest());
		send(s, path, form.replace("}", ",'logoUrl':'" + url + "'}")).andExpect(status().isOk());
		mvc.perform(get("/api" + path).session(s)).andExpect(jsonPath("$.logoUrl").value(url));
		mvc.perform(get("/api/admin/sellers").session(s))
				.andExpect(jsonPath("$[?(@.sellerId == 'noon-company')].brands[?(@.brandId == 'atelier-noon')].logoUrl").value(url));
		send(s, path, form.replace("}", ",'logoUrl':''}")).andExpect(status().isOk());
		assertThat(one("SELECT logo_url IS NULL FROM brand WHERE brand_id = 'atelier-noon'")).isEqualTo("1");
	}

	private static MockMultipartFile picture() throws Exception {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ImageIO.write(new BufferedImage(120, 120, BufferedImage.TYPE_INT_RGB), "png", out);
		return new MockMultipartFile("file", "logo.png", "image/png", out.toByteArray());
	}

	@Test
	void 대표_관리자를_바꾸면_이전_계정은_퇴사_초기화하면_로그인이_끊김() throws Exception {
		MockHttpSession s = admin("admin01");
		String users = "/admin/sellers/noon-company/users";
		send(s, users + "/an_admin/retire", "{'reason':'퇴사'}").andExpect(status().isBadRequest()); // 마지막 대표 관리자

		MockHttpSession p = new MockHttpSession();
		partnerLogin(p, "an_admin", "partner1234!");
		send(p, "/partner/password", "{'current':'x','password':'noon2026!','passwordConfirm':'noon2026!'}").andExpect(status().isBadRequest());
		send(p, "/partner/password", "{'current':'partner1234!','password':'noon2026!','passwordConfirm':'noon2026!'}").andExpect(status().isNoContent());
		mvc.perform(get("/api/partner/dashboard").session(p)).andExpect(status().isOk());
		String temp = body(send(s, users + "/an_admin/reset", "{}")).get("tempPassword").asString();
		mvc.perform(get("/api/partner/dashboard").session(p)).andExpect(status().isUnauthorized());

		// 새 비밀번호를 정하는 사이 다시 초기화하면 처음부터
		MockHttpSession q = new MockHttpSession();
		partnerLogin(q, "an_admin", temp);
		send(s, users + "/an_admin/reset", "{}").andExpect(status().isOk());
		send(q, "/partner/login/password", "{'password':'noon2027!','passwordConfirm':'noon2027!'}").andExpect(status().isBadRequest());

		send(s, users, master("noon_new", "new@noon.example.com")).andExpect(status().isOk());
		send(s, users + "/an_admin/retire", "{'reason':'담당 변경'}").andExpect(status().isOk());
		assertThat(one("SELECT CONCAT_WS('|', status, password_hash IS NULL, brand_user_phone_enc IS NULL) FROM brand_user WHERE brand_user_id = 'an_admin'"))
				.isEqualTo("RETIRED|1|1");
		send(s, users + "/an_admin/reset", "{}").andExpect(status().isBadRequest());
		send(s, users + "/ms_admin/reset", "{}").andExpect(status().isNotFound()); // 다른 입점사
		assertThat(one("SELECT COUNT(*) FROM admin_access_log WHERE access_detail LIKE '%TMP-%'")).isEqualTo("0");
	}
}
