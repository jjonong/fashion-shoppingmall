package com.fashionmall.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;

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
import com.fashionmall.common.crypto.PersonalDataCrypto;

/** 운영자 입점사 관리(거래 상태·수수료율·정산 계좌)와 정산(지급·보류·조정·세금계산서) */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminSellerApiTest {

	private static final String HARU = "/settlements/haru-trading/202611";
	private static final String NOON = "/settlements/noon-company/202611";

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
		return mvc.perform(post("/api/admin" + path).session(s).contentType(MediaType.APPLICATION_JSON).content(json));
	}

	private ResultActions read(MockHttpSession s, String path) throws Exception {
		return mvc.perform(get("/api/admin" + path).session(s));
	}

	private String one(String sql) {
		return jdbc.queryForObject(sql, String.class);
	}

	private String sheet(String seller) {
		return one("SELECT CONCAT_WS('|', status, adjust_amount, settle_amount, settle_confirmed_at IS NOT NULL, hold_reason) FROM settlement WHERE seller_id = '"
				+ seller + "' AND settle_ym = '202611'");
	}

	private String lastLog() {
		return one("SELECT CONCAT_WS('|', access_type, access_detail) FROM admin_access_log WHERE admin_id = 'admin01' ORDER BY log_no DESC LIMIT 1");
	}

	@Test
	void 목록과_권한() throws Exception {
		MockHttpSession md = admin("md_admin"); // 입점사 관리는 되고 정산은 안 됨
		read(md, "/sellers").andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(4));
		read(md, "/sellers?q=TREAD").andExpect(jsonPath("$[0].sellerId").value("mono-works")).andExpect(jsonPath("$[0].commissionRate").value(27.0));
		read(md, "/settlements").andExpect(status().isForbidden());
		send(md, NOON + "/pay", "{\"amount\":3017455}").andExpect(status().isForbidden());
		read(admin("cs_admin"), "/sellers").andExpect(status().isForbidden());

		MockHttpSession s = admin("admin01");
		read(s, "/settlements").andExpect(jsonPath("$.count").value(5)).andExpect(jsonPath("$.months[0]").value("202611"));
		read(s, "/settlements?ym=202611&status=HELD").andExpect(jsonPath("$.count").value(1)).andExpect(jsonPath("$.total").value(198630));
		String body = read(s, "/sellers/noon-company").andExpect(status().isOk()).andExpect(jsonPath("$.brands.length()").value(2))
				.andExpect(jsonPath("$.commissions[0].commissionRate").value(23.0)).andExpect(jsonPath("$.sheets.length()").value(2))
				.andReturn().getResponse().getContentAsString();
		assertThat(body).doesNotContain("Enc").doesNotContain(one("SELECT email FROM brand_user WHERE brand_user_id = 'an_admin'"));
		read(s, "/sellers/nobody").andExpect(status().isNotFound());
		read(s, "/settlements/noon-company/202601").andExpect(status().isNotFound());
	}

	@Test
	void 지급하면_계좌와_처리자를_남기고_두_번은_안_됨() throws Exception {
		MockHttpSession s = admin("admin01");
		send(s, NOON + "/pay", "{\"amount\":1}").andExpect(status().isBadRequest());
		send(s, NOON + "/pay", "{\"amount\":3017455}").andExpect(status().isOk());
		assertThat(one("SELECT CONCAT_WS('|', status, bank_code, updated_by) FROM settlement WHERE seller_id = 'noon-company' AND settle_ym = '202611'"))
				.isEqualTo("PAID|088|A:admin01");
		assertThat(lastLog()).isEqualTo("UPDATE|정산 지급 noon-company 202611 3,017,455원");
		send(s, NOON + "/pay", "{\"amount\":3017455}").andExpect(status().isBadRequest());
		send(s, NOON + "/hold", "{\"reason\":\"늦음\"}").andExpect(status().isBadRequest());
		send(s, NOON + "/adjust", "{\"brandId\":\"sora-studio\",\"amount\":1000,\"reason\":\"늦음\"}").andExpect(status().isBadRequest());
		send(s, NOON + "/tax-invoice", "{\"taxInvoiceNo\":\"123\"}").andExpect(status().isBadRequest());
		send(s, NOON + "/tax-invoice", "{\"taxInvoiceNo\":\"20261210-41000012-00000103\"}").andExpect(status().isOk());
	}

	@Test
	void 확정한_정산은_보류한_뒤에만_조정하고_대표_관리자가_다시_확정() throws Exception {
		MockHttpSession s = admin("admin01");
		String adjust = "{\"brandId\":\"sora-studio\",\"amount\":-17455,\"reason\":\"광고비 공제\"}";
		send(s, NOON + "/adjust", adjust).andExpect(status().isBadRequest());
		send(s, NOON + "/hold", "{\"reason\":\" \"}").andExpect(status().isBadRequest());
		send(s, NOON + "/hold", "{\"reason\":\"광고비 확인\"}").andExpect(status().isOk());
		send(s, NOON + "/adjust", "{\"brandId\":\"tread-lab\",\"amount\":1000,\"reason\":\"다른 입점사 브랜드\"}").andExpect(status().isBadRequest());
		send(s, NOON + "/adjust", "{\"brandId\":\"sora-studio\",\"amount\":0,\"reason\":\"0원\"}").andExpect(status().isBadRequest());
		send(s, NOON + "/adjust", adjust).andExpect(status().isOk());
		assertThat(sheet("noon-company")).isEqualTo("HELD|-17455|3000000|0|광고비 확인");
		assertThat(one("SELECT SUM(settle_amount) FROM settlement_item WHERE seller_id = 'noon-company' AND settle_ym = '202611'")).isEqualTo("3000000");
		send(s, NOON + "/release", "{}").andExpect(status().isOk());
		assertThat(sheet("noon-company")).isEqualTo("CALCULATED|-17455|3000000|0");
		send(s, NOON + "/pay", "{\"amount\":3000000}").andExpect(status().isBadRequest()); // 다시 확정 전
	}

	@Test
	void 뒤_달_정산서가_있으면_0원보다_적게_조정할_수_없음() throws Exception {
		jdbc.update("UPDATE settlement SET status = 'CALCULATED', payout_at = NULL WHERE seller_id = 'noon-company' AND settle_ym = '202610'");
		send(admin("admin01"), "/settlements/noon-company/202610/adjust", "{\"brandId\":\"sora-studio\",\"amount\":-504601,\"reason\":\"공제\"}")
				.andExpect(status().isBadRequest());
	}

	@Test
	void 계좌를_바꾸면_예금주를_확인해야_보류를_풂() throws Exception {
		MockHttpSession s = admin("admin01");
		send(s, HARU + "/release", "{}").andExpect(status().isBadRequest());
		send(s, "/sellers/haru-trading/account", "{\"bankCode\":\"020\",\"accountNo\":\"12\",\"holder\":\"하루트레이딩\"}").andExpect(status().isBadRequest());
		send(s, "/sellers/haru-trading/account", "{\"bankCode\":\"020\",\"accountNo\":\"1002-123-456789\",\"holder\":\"하루트레이딩\"}").andExpect(status().isOk());
		assertThat(lastLog()).doesNotContain("456789");
		read(s, HARU).andExpect(jsonPath("$.data.account.accountNo").value("*********6789"));
		send(s, "/settlements/haru-trading/account/view", "{}").andExpect(jsonPath("$.accountNo").value("1002123456789"));
		assertThat(lastLog()).isEqualTo("VIEW|입점사 정산 계좌번호 조회 haru-trading");
		send(s, "/settlements/haru-trading/account/verify", "{}").andExpect(status().isOk());
		send(s, "/settlements/haru-trading/account/verify", "{}").andExpect(status().isBadRequest());
		send(s, HARU + "/release", "{}").andExpect(status().isOk());
		assertThat(sheet("haru-trading")).isEqualTo("CALCULATED|0|198630|0");
	}

	@Test
	void 거래를_정지하면_브랜드도_멈추고_재개하면_그때_멈춘_브랜드만_되살림() throws Exception {
		MockHttpSession s = admin("admin01");
		String noon = "/sellers/noon-company";
		send(s, noon + "/brands/sora-studio/status", "{\"status\":\"PAUSED\",\"reason\":\"브랜드 요청\"}").andExpect(status().isOk());
		send(s, noon + "/status", "{\"status\":\"SUSPENDED\"}").andExpect(status().isBadRequest()); // 사유 없음
		send(s, noon + "/status", "{\"status\":\"SUSPENDED\",\"reason\":\"계약 위반 확인\"}").andExpect(status().isOk());
		mvc.perform(get("/api/brands/atelier-noon")).andExpect(status().isNotFound());
		send(s, noon + "/brands/atelier-noon/status", "{\"status\":\"ACTIVE\",\"reason\":\"먼저\"}").andExpect(status().isBadRequest());
		send(s, noon + "/status", "{\"status\":\"ACTIVE\",\"reason\":\"소명 확인\"}").andExpect(status().isOk());
		assertThat(one("SELECT GROUP_CONCAT(brand_id, ':', status ORDER BY brand_id) FROM brand WHERE seller_id = 'noon-company'"))
				.isEqualTo("atelier-noon:ACTIVE,sora-studio:PAUSED");
		send(s, noon + "/brands/tread-lab/status", "{\"status\":\"PAUSED\",\"reason\":\"다른 입점사\"}").andExpect(status().isNotFound());
	}

	@Test
	void 계약_해지는_주문이_모두_끝난_뒤에만_하고_관리자는_퇴사_정산은_운영자가_확정() throws Exception {
		MockHttpSession s = admin("admin01");
		String mono = "/sellers/mono-works";
		String end = "{\"status\":\"TERMINATED\",\"reason\":\"계약 만료\"}";
		send(s, mono + "/status", end).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value(containsString("끝나지 않은")));
		jdbc.update("UPDATE order_item SET status = 'CONFIRMED', confirmed_at = NOW() WHERE brand_id IN ('mono-shoes', 'tread-lab')"
				+ " AND status NOT IN ('CONFIRMED', 'CANCELLED', 'RETURNED')");
		jdbc.update("UPDATE delivery_claim SET status = 'COMPLETED', closed_at = NOW() WHERE brand_id IN ('mono-shoes', 'tread-lab') AND closed_at IS NULL");
		send(s, mono + "/status", end).andExpect(status().isOk());
		assertThat(one("SELECT COUNT(*) FROM brand WHERE seller_id = 'mono-works' AND status = 'CLOSED' AND closed_at IS NOT NULL")).isEqualTo("2");
		assertThat(one("SELECT COUNT(*) FROM brand_user WHERE seller_id = 'mono-works' AND (status <> 'RETIRED' OR password_hash IS NOT NULL"
				+ " OR brand_user_phone_enc IS NOT NULL)")).isEqualTo("0");
		assertThat(sheet("mono-works")).isEqualTo("HELD|0|118807|0|입점사 계약 해지");
		send(s, "/settlements/mono-works/202611/release", "{}").andExpect(status().isOk());
		assertThat(sheet("mono-works")).isEqualTo("CONFIRMED|0|118807|1");
		send(s, "/settlements/mono-works/202611/pay", "{\"amount\":118807}").andExpect(status().isOk());
		send(s, mono + "/status", "{\"status\":\"ACTIVE\",\"reason\":\"되돌리기\"}").andExpect(status().isBadRequest());
	}

	@Test
	void 수수료율은_내일부터_적용하고_시작_전이면_고칠_수_있음() throws Exception {
		MockHttpSession s = admin("admin01");
		LocalDate tomorrow = LocalDate.now(java.time.ZoneId.of("Asia/Seoul")).plusDays(1);
		String path = "/sellers/noon-company/commission";
		send(s, path, "{\"appliedFrom\":\"" + tomorrow.minusDays(1) + "\",\"commissionRate\":20,\"reason\":\"인하\"}").andExpect(status().isBadRequest());
		send(s, path, "{\"appliedFrom\":\"" + tomorrow + "\",\"commissionRate\":100.01,\"reason\":\"초과\"}").andExpect(status().isBadRequest());
		send(s, path, "{\"appliedFrom\":\"" + tomorrow + "\",\"commissionRate\":21,\"reason\":\"인하\"}").andExpect(status().isOk());
		send(s, path, "{\"appliedFrom\":\"" + tomorrow + "\",\"commissionRate\":20.5,\"reason\":\"다시 협의\"}").andExpect(status().isOk());
		assertThat(one("SELECT CONCAT(commission_rate, reason) FROM seller_commission WHERE seller_id = 'noon-company' ORDER BY applied_from DESC LIMIT 1"))
				.isEqualTo("20.50다시 협의");
		read(s, "/sellers?q=noon-company").andExpect(jsonPath("$[0].commissionRate").value(23.0)); // 오늘은 그대로
	}
}
