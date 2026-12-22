package com.fashionmall.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.member.dto.LoginRequest;
import com.fashionmall.member.dto.LoginResultType;
import com.fashionmall.member.dto.MyInfoView;
import com.fashionmall.member.dto.VerifiedIdentity;
import com.fashionmall.member.service.MemberInfoException;
import com.fashionmall.member.service.MemberInfoService;
import com.fashionmall.member.service.MemberJoinException;
import com.fashionmall.member.service.MemberJoinService;
import com.fashionmall.member.service.MemberLoginService;

/** 회원 정보: 새로 가입한 회원(newbie01)으로 (테스트 DB, 롤백) */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class MemberInfoServiceTest {

	static final String ME = "newbie01";
	static final String NEW_PW = "spring!2027";
	static final LoginRequest REQ = new LoginRequest(null, null, "PC_WEB", "127.0.0.1", "Chrome on test");

	@Autowired
	MemberInfoService service;
	@Autowired
	MemberJoinService joinService;
	@Autowired
	MemberLoginService loginService;
	@Autowired
	JdbcTemplate jdbc;

	@BeforeEach
	void 가입() {
		joinService.join(MemberTestData.join());
	}

	private Object col(String sql) {
		return jdbc.queryForObject(sql, Object.class, ME);
	}

	@Test
	void 회원_정보를_가려서_보여_준다() {
		MyInfoView.Info i = service.info(ME, null);
		assertThat(i.account().phone()).isEqualTo("010-****-9876");
		assertThat(i.account().email()).isEqualTo("newbie01@example.com");
		assertThat(i.account().nicknameChangeableOn()).isNull();
		assertThat(i.notification().sms()).isTrue();
		assertThat(i.socials()).hasSize(6).allMatch(s -> !s.linked());
		assertThat(i.grades()).anyMatch(g -> g.current() && g.gradeCode().equals("GREEN"));
		assertThat(i.withdrawReasons()).hasSize(8);
		assertThat(i.pointBalance()).isEqualTo(3000);
	}

	@Test
	void 닉네임은_바꾼_뒤_30일_동안_다시_못_바꾼다() {
		assertThatThrownBy(() -> service.changeNickname(ME, "새봄옷장")).hasMessageContaining("같습니다");
		assertThatThrownBy(() -> service.changeNickname(ME, "deleted_x")).hasMessageContaining("deleted_");
		String taken = jdbc.queryForObject("SELECT nickname FROM member_account WHERE member_id = 'jiwoo01'", String.class);
		assertThatThrownBy(() -> service.changeNickname(ME, taken)).hasMessageContaining("이미 사용 중");
		service.changeNickname(ME, "봄날옷장");
		assertThat(col("SELECT nickname FROM member_account WHERE member_id = ?")).isEqualTo("봄날옷장");
		assertThatThrownBy(() -> service.changeNickname(ME, "여름옷장")).hasMessageContaining("30일");
		assertThat(service.info(ME, null).account().nicknameChangeableOn()).isNotNull();
	}

	@Test
	void 비밀번호를_바꾸면_최근_비밀번호는_못_쓰고_이_기기를_뺀_자동_로그인을_끊는다() {
		String here = loginService.startAutoLogin(ME, "PC_WEB", "127.0.0.1", "Chrome");
		String there = loginService.startAutoLogin(ME, "MOBILE_WEB", "10.0.0.9", "Safari iPhone");
		assertThat(service.info(ME, here).devices()).hasSize(2).filteredOn(MyInfoView.Device::current).hasSize(1);

		assertThatThrownBy(() -> service.changePassword(ME, "wrong!1234", NEW_PW, NEW_PW, here)).hasMessageContaining("지금 비밀번호가");
		assertThatThrownBy(() -> service.changePassword(ME, MemberTestData.PASSWORD, NEW_PW, "spring!2028", here)).hasMessageContaining("서로 다릅니다");
		assertThatThrownBy(() -> service.changePassword(ME, MemberTestData.PASSWORD, MemberTestData.PASSWORD, MemberTestData.PASSWORD, here))
				.hasMessageContaining("지금 비밀번호와 다른");
		assertThat(service.changePassword(ME, MemberTestData.PASSWORD, NEW_PW, NEW_PW, here)).isEqualTo(1);
		assertThat(loginService.resumeAutoLogin(there, "MOBILE_WEB", "10.0.0.9", "Safari").type().name()).isEqualTo("ENDED");
		assertThat(service.info(ME, null).devices()).hasSize(1);
		assertThat(loginService.login(new LoginRequest(ME, NEW_PW, "PC_WEB", "1.1.1.1", "x")).type()).isEqualTo(LoginResultType.SUCCESS);

		// 바꾼 비밀번호로 3번 더 바꾸면 이력에 3개만, 직전 비밀번호는 못 씀
		service.changePassword(ME, NEW_PW, "spring!2028", "spring!2028", null);
		service.changePassword(ME, "spring!2028", "spring!2029", "spring!2029", null);
		assertThatThrownBy(() -> service.changePassword(ME, "spring!2029", MemberTestData.PASSWORD, MemberTestData.PASSWORD, null))
				.hasMessageContaining("최근에 쓴");
		service.changePassword(ME, "spring!2029", "spring!2030", "spring!2030", null);
		assertThat(col("SELECT COUNT(*) FROM member_password_history WHERE member_id = ?")).isEqualTo(3L);
		service.changePassword(ME, "spring!2030", MemberTestData.PASSWORD, MemberTestData.PASSWORD, null); // 가장 오래된 것은 다시 쓸 수 있음
	}

	@Test
	void 이메일과_휴대폰을_바꾼다() {
		assertThatThrownBy(() -> service.checkNewEmail(ME, "NEWBIE01@example.com")).hasMessageContaining("같습니다");
		String taken = jdbc.queryForObject("SELECT email FROM member_account WHERE member_id = 'jiwoo01'", String.class);
		assertThatThrownBy(() -> service.checkNewEmail(ME, taken)).hasMessageContaining("이미 가입된");
		service.changeEmail(ME, "spring@example.com");
		assertThat(col("SELECT email FROM member_account WHERE member_id = ?")).isEqualTo("spring@example.com");

		LocalDateTime t = LocalDateTime.of(2026, 12, 22, 10, 0);
		VerifiedIdentity other = new VerifiedIdentity("김다른", "01055556666", LocalDate.of(1999, 3, 15), "F", "CI-X", t);
		assertThatThrownBy(() -> service.changePhone(ME, other)).hasMessageContaining("가입한 본인");
		VerifiedIdentity me = new VerifiedIdentity("박새봄", "01055556666", LocalDate.of(1999, 3, 15), "F", "CI-NEW-PHONE", t);
		service.changePhone(ME, me);
		assertThat(service.info(ME, null).account().phone()).isEqualTo("010-****-6666");
		assertThat(col("SELECT verified_at FROM member_account WHERE member_id = ?").toString()).startsWith("2026-12-22");
		assertThatThrownBy(() -> service.changePhone(ME, me)).hasMessageContaining("같습니다");
	}

	@Test
	void 배송지_추가_수정_삭제와_기본_배송지() {
		var home = new MemberInfoService.AddressInput("집", "박새봄", "010-1234-9876", "04779", "서울 성동구 왕십리로 50", "101동", "문 앞", false);
		service.saveAddress(ME, null, home); // 첫 배송지는 기본
		var office = new MemberInfoService.AddressInput("회사", "박새봄", "01012349876", "06236", "서울 강남구 테헤란로 152", "12층", null, true);
		service.saveAddress(ME, null, office);
		List<MyInfoView.Address> list = service.info(ME, null).addresses();
		assertThat(list).hasSize(2);
		assertThat(list.get(0).addressName()).isEqualTo("회사");
		assertThat(list.get(0).isDefault()).isTrue();
		assertThat(list.get(0).phone()).isEqualTo("01012349876");
		int officeNo = list.get(0).addressNo();
		int homeNo = list.get(1).addressNo();

		service.saveAddress(ME, homeNo, new MemberInfoService.AddressInput("본가", "박새봄", "01012349876", "04779", "서울 성동구 왕십리로 50",
				"102동", null, false));
		assertThat(service.info(ME, null).addresses()).anyMatch(a -> a.addressName().equals("본가") && !a.isDefault());
		assertThatThrownBy(() -> service.saveAddress(ME, null,
				new MemberInfoService.AddressInput(null, "박새봄", "0101234", "04779", "서울", null, null, false))).hasMessageContaining("휴대폰");

		service.deleteAddress(ME, officeNo); // 기본을 지우면 남은 배송지가 기본
		assertThat(service.info(ME, null).addresses()).singleElement().matches(MyInfoView.Address::isDefault);
		assertThatThrownBy(() -> service.deleteAddress(ME, 99)).isInstanceOf(MemberInfoException.class);
	}

	@Test
	void 체형_환불_계좌_알림_설정() {
		service.saveBody(ME, new MemberInfoService.BodyInput(165, 52, "S", "26", 235, false));
		assertThat(service.info(ME, null).body()).isEqualTo(new MyInfoView.Body(165, 52, "S", "26", 235, false));
		assertThatThrownBy(() -> service.saveBody(ME, new MemberInfoService.BodyInput(165, 52, "S", "26", 237, true))).hasMessageContaining("5mm");
		service.saveBody(ME, new MemberInfoService.BodyInput(null, null, " ", null, null, true));
		assertThat(service.info(ME, null).body()).isNull();

		service.saveRefundAccount(ME, "004", "123-456-78901", "박새봄");
		assertThat(service.info(ME, null).refundAccount().accountNo()).endsWith("8901");
		service.deleteRefundAccount(ME);
		assertThat(service.info(ME, null).refundAccount()).isNull();

		// 가입 때 마케팅 동의(문자·이메일) → 모두 끄면 철회 기록, 다시 켜면 동의 기록
		assertThatThrownBy(() -> service.saveNotification(ME, new MemberInfoService.NotificationInput(false, false, false, true, true), "1.1.1.1"))
				.hasMessageContaining("야간");
		service.saveNotification(ME, new MemberInfoService.NotificationInput(false, false, false, false, false), "1.1.1.1");
		assertThat(service.info(ME, null).notification().marketingAgreedOn()).isNull();
		service.saveNotification(ME, new MemberInfoService.NotificationInput(false, false, true, true, true), "1.1.1.1");
		List<String> agreements = jdbc.queryForList(
				"SELECT is_agreed FROM member_terms_agreement WHERE member_id = ? AND terms_type = 'MARKETING' ORDER BY agreement_no", String.class, ME);
		assertThat(agreements).containsExactly("Y", "N", "Y");
		assertThat(service.info(ME, null).notification()).matches(n -> n.push() && n.nightPush() && !n.sms() && n.marketingAgreedOn() != null);
	}

	@Test
	void 소셜_연동하고_그_계정으로_로그인하고_해제한다() {
		service.linkSocial(ME, "KAKAO", "spring@kakao.com");
		assertThat(service.info(ME, null).socials()).anyMatch(s -> s.provider().equals("KAKAO") && s.linked()
				&& s.providerEmail().equals("spring@kakao.com"));
		assertThatThrownBy(() -> service.linkSocial(ME, "KAKAO", "other@kakao.com")).hasMessageContaining("이미 연동");
		assertThatThrownBy(() -> service.linkSocial(ME, "LINE", "a@b.com")).hasMessageContaining("연동할 수 없는");

		String pid = service.practiceProviderUserId("KAKAO", "Spring@Kakao.com"); // 대소문자 무시
		var r = loginService.socialLogin("KAKAO", pid, REQ);
		assertThat(r.type()).isEqualTo(LoginResultType.SUCCESS);
		assertThat(r.memberId()).isEqualTo(ME);
		assertThat(jdbc.queryForObject("SELECT login_method FROM member_login_history WHERE member_id = ? ORDER BY login_no DESC LIMIT 1",
				String.class, ME)).isEqualTo("KAKAO");
		assertThat(loginService.socialLogin("NAVER", service.practiceProviderUserId("NAVER", "spring@kakao.com"), REQ).type())
				.isEqualTo(LoginResultType.NOT_FOUND);

		service.unlinkSocial(ME, "KAKAO");
		assertThat(loginService.socialLogin("KAKAO", pid, REQ).type()).isEqualTo(LoginResultType.NOT_FOUND);
		assertThatThrownBy(() -> service.unlinkSocial(ME, "KAKAO")).hasMessageContaining("연동하지 않은");
	}

	@Test
	void 진행_중인_주문이_있으면_탈퇴할_수_없다() {
		// 기초 데이터 sumin03은 상품 준비중 주문이 있음
		jdbc.update("UPDATE member_account SET password_hash = (SELECT password_hash FROM (SELECT password_hash FROM member_account WHERE member_id = ?) t) WHERE member_id = 'sumin03'", ME);
		assertThatThrownBy(() -> service.withdraw("sumin03", new MemberInfoService.WithdrawInput(MemberTestData.PASSWORD, "PRICE", null)))
				.hasMessageContaining("진행 중인 주문");
		assertThatThrownBy(() -> service.withdraw(ME, new MemberInfoService.WithdrawInput("wrong!1234", "PRICE", null))).hasMessageContaining("비밀번호");
		assertThatThrownBy(() -> service.withdraw(ME, new MemberInfoService.WithdrawInput(MemberTestData.PASSWORD, "BAD", null)))
				.hasMessageContaining("사유");
	}

	@Test
	void 탈퇴하면_개인정보를_지우고_마스킹하고_찜_수를_줄이고_법정_기록만_남긴다() {
		// 찜·브랜드 찜·장바구니·체형·배송지·소셜
		jdbc.update("INSERT INTO product_like (member_id, product_code, liked_price, created_by, updated_by) VALUES (?, '1000123', 100, ?, ?)", ME, ME, ME);
		jdbc.update("UPDATE product_stat SET like_count = like_count + 1 WHERE product_code = '1000123'");
		jdbc.update("INSERT INTO brand_like (member_id, brand_id, created_by, updated_by) SELECT ?, brand_id, ?, ? FROM brand LIMIT 1", ME, ME, ME);
		String brandId = jdbc.queryForObject("SELECT brand_id FROM brand_like WHERE member_id = ?", String.class, ME);
		jdbc.update("UPDATE brand SET like_count = like_count + 1 WHERE brand_id = ?", brandId);
		long productLikes = jdbc.queryForObject("SELECT like_count FROM product_stat WHERE product_code = '1000123'", Long.class);
		long brandLikes = jdbc.queryForObject("SELECT like_count FROM brand WHERE brand_id = ?", Long.class, brandId);
		service.saveBody(ME, new MemberInfoService.BodyInput(165, 52, "S", "26", 235, true));
		service.saveAddress(ME, null, new MemberInfoService.AddressInput("집", "박새봄", "01012349876", "04779", "서울", null, null, true));
		service.linkSocial(ME, "NAVER", "spring@naver.com");
		loginService.startAutoLogin(ME, "PC_WEB", "1.1.1.1", "Chrome");
		String ci = (String) col("SELECT ci_hash FROM member_account WHERE member_id = ?");

		service.withdraw(ME, new MemberInfoService.WithdrawInput(MemberTestData.PASSWORD, "REJOIN", "  다시 올게요 "));

		Map<String, Object> a = jdbc.queryForMap("SELECT * FROM member_account WHERE member_id = ?", ME);
		assertThat(a).containsEntry("status", "WITHDRAWN").containsEntry("member_name", "탈퇴회원").containsEntry("nickname", "deleted_newbie01")
				.containsEntry("email", "withdrawn_newbie01@deleted.local").containsEntry("password_hash", null).containsEntry("phone_enc", null)
				.containsEntry("ci_hash", null);
		for (String t : List.of("product_like", "brand_like", "member_body", "member_address", "member_social_account", "member_session",
				"member_style", "member_terms_agreement", "member_notification_setting", "member_point", "member_login", "member_coupon")) {
			assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM " + t + " WHERE member_id = ?", Long.class, ME)).as(t).isZero();
		}
		assertThat(jdbc.queryForObject("SELECT like_count FROM product_stat WHERE product_code = '1000123'", Long.class)).isEqualTo(productLikes - 1);
		assertThat(jdbc.queryForObject("SELECT like_count FROM brand WHERE brand_id = ?", Long.class, brandId)).isEqualTo(brandLikes - 1);
		// 남은 포인트 소멸 기록, 상태 이력, 탈퇴 정보(CI는 30일 재가입 제한용)
		assertThat(jdbc.queryForMap("SELECT change_type, change_point FROM member_point_history WHERE member_id = ? ORDER BY history_no DESC LIMIT 1", ME))
				.containsEntry("change_type", "EXPIRE").containsEntry("change_point", -3000);
		assertThat(col("SELECT status FROM member_status_history WHERE member_id = ? ORDER BY history_no DESC LIMIT 1")).isEqualTo("WITHDRAWN");
		assertThat(jdbc.queryForMap("SELECT * FROM member_withdrawal WHERE member_id = ?", ME)).containsEntry("withdraw_reason_type", "REJOIN")
				.containsEntry("withdraw_free_text", "다시 올게요").containsEntry("ci_hash", ci);

		// 로그인·소셜 로그인 안 됨, 같은 사람은 30일 동안 다시 가입할 수 없음
		assertThat(loginService.login(new LoginRequest(ME, MemberTestData.PASSWORD, "PC_WEB", "1.1.1.1", "x")).type())
				.isEqualTo(LoginResultType.NOT_FOUND);
		assertThat(loginService.socialLogin("NAVER", service.practiceProviderUserId("NAVER", "spring@naver.com"), REQ).type())
				.isEqualTo(LoginResultType.NOT_FOUND);
		assertThatThrownBy(() -> joinService.join(MemberTestData.join("newbie02", "newbie02@example.com", "새봄옷장2", "CI-NEWBIE01")))
				.isInstanceOf(MemberJoinException.class).hasMessageContaining("30일");
	}
}
