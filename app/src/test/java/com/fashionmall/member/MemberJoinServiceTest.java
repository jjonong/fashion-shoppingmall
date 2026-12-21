package com.fashionmall.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.common.crypto.PersonalDataCrypto;
import com.fashionmall.member.dto.JoinRequest;
import com.fashionmall.member.dto.VerifiedEmail;
import com.fashionmall.member.service.MemberJoinException;
import com.fashionmall.member.service.MemberJoinService;

/** 회원가입·중복 확인 (테스트 DB, 테스트마다 롤백) */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class MemberJoinServiceTest {

	@Autowired
	MemberJoinService joinService;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	PasswordEncoder passwordEncoder;

	@Autowired
	PersonalDataCrypto crypto;

	// ---------------------------------------------------------------- 중복 확인

	@Test
	void 아이디_중복_확인() {
		assertThat(joinService.checkMemberId("newbie01").available()).isTrue();
		assertThat(joinService.checkMemberId("jiwoo01").available()).isFalse(); // 기초 데이터 회원
		assertThat(joinService.checkMemberId("olduser9").available()).isFalse(); // 탈퇴 회원 아이디도 재사용 불가
		assertThat(joinService.checkMemberId("Jiwoo01").available()).isFalse(); // 대문자 규칙 위반
		assertThat(joinService.checkMemberId("1abc").available()).isFalse(); // 숫자로 시작
		assertThat(joinService.checkMemberId("abc").available()).isFalse(); // 4자 미만
	}

	@Test
	void 이메일_중복_확인은_대소문자를_구분하지_않는다() {
		assertThat(joinService.checkEmail("JIWOO01@Example.com").available()).isFalse();
		assertThat(joinService.checkEmail("newbie01@example.com").available()).isTrue();
		assertThat(joinService.checkEmail("not-an-email").available()).isFalse();
	}

	@Test
	void 닉네임_중복_확인() {
		assertThat(joinService.checkNickname("지우의옷장").available()).isFalse(); // jiwoo01 닉네임
		assertThat(joinService.checkNickname("새봄옷장").available()).isTrue();
		assertThat(joinService.checkNickname("Deleted_abc").available()).isFalse(); // 탈퇴 마스킹 값처럼 시작
		assertThat(joinService.checkNickname("a").available()).isFalse(); // 2자 미만
		assertThat(joinService.checkNickname("공백 있음").available()).isFalse();
	}

	@Test
	void 가입_화면_약관은_공통_코드_순서() {
		assertThat(joinService.joinTerms()).extracting("termsType")
				.containsExactly("SERVICE", "PRIVACY", "AGE_14", "MARKETING", "SIZE_RECOMMEND");
	}

	// ---------------------------------------------------------------- 가입

	@Test
	void 가입하면_함께_만드는_행이_모두_생긴다() {
		String id = joinService.join(MemberTestData.join());
		assertThat(id).isEqualTo("newbie01");

		Map<String, Object> m = jdbc.queryForMap("SELECT * FROM member_account WHERE member_id = 'newbie01'");
		assertThat(m.get("member_name")).isEqualTo("박새봄");
		assertThat(m.get("grade_code")).isEqualTo("GREEN");
		assertThat(m.get("status")).isEqualTo("ACTIVE");
		assertThat(m.get("created_by")).isEqualTo("newbie01");
		assertThat(passwordEncoder.matches(MemberTestData.PASSWORD, (String) m.get("password_hash"))).isTrue();
		assertThat(crypto.decrypt((String) m.get("phone_enc"))).isEqualTo("01012349876"); // 하이픈 없이 저장
		assertThat(m.get("phone_hash")).isEqualTo(crypto.hmac("01012349876"));
		assertThat(m.get("ci_hash")).isEqualTo(crypto.hmac("CI-NEWBIE01"));
		assertThat(m.get("email_verified_at")).isEqualTo(MemberTestData.EMAIL_VERIFIED_AT); // 가입 화면에서 인증한 시각

		assertThat(count("member_login")).isEqualTo(1);
		assertThat(jdbc.queryForObject("SELECT CONCAT(status, '/', actor_type, '/', history_no) FROM member_status_history WHERE member_id = 'newbie01'", String.class))
				.isEqualTo("ACTIVE/CUSTOMER/1");
		assertThat(jdbc.queryForObject("SELECT CONCAT(grade_code, '/', change_type, '/', created_by) FROM member_grade_history WHERE member_id = 'newbie01'", String.class))
				.isEqualTo("GREEN/JOIN/SYSTEM");
		assertThat(jdbc.queryForList("SELECT terms_type FROM member_terms_agreement WHERE member_id = 'newbie01' ORDER BY agreement_no", String.class))
				.containsExactly("SERVICE", "PRIVACY", "AGE_14", "MARKETING"); // 동의한 약관만
		assertThat(jdbc.queryForObject("SELECT CONCAT(is_sms_marketing, is_email_marketing, is_push_marketing, is_night_push_marketing, marketing_agreed_at IS NOT NULL) FROM member_notification_setting WHERE member_id = 'newbie01'", String.class))
				.isEqualTo("YYNN1");
		assertThat(jdbc.queryForList("SELECT style_code FROM member_style WHERE member_id = 'newbie01'", String.class))
				.containsExactlyInAnyOrder("MINIMAL", "CASUAL");
		// 가입 축하 포인트(테스트 설정 3,000P)와 가입 쿠폰 3장
		assertThat(jdbc.queryForObject("SELECT point_balance FROM member_point WHERE member_id = 'newbie01'", Integer.class)).isEqualTo(3000);
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM member_coupon WHERE member_id = 'newbie01'", Integer.class)).isEqualTo(3);
	}

	@Test
	void 마케팅에_동의하지_않으면_광고_수신은_모두_꺼짐() {
		JoinRequest r = MemberTestData.join();
		JoinRequest noMarketing = new JoinRequest(r.identity(), r.memberId(), r.password(), r.email(), r.verifiedEmail(), r.nickname(),
				r.joinChannel(), Set.of("SERVICE", "PRIVACY", "AGE_14"), false, false, false, false, List.of(), r.ipAddress());
		joinService.join(noMarketing);
		assertThat(jdbc.queryForObject("SELECT CONCAT(is_sms_marketing, is_email_marketing, is_push_marketing, marketing_agreed_at IS NULL) FROM member_notification_setting WHERE member_id = 'newbie01'", String.class))
				.isEqualTo("NNN1");
		assertThat(count("member_style")).isZero(); // 취향 건너뜀
	}

	@Test
	void 필수_약관에_동의하지_않으면_가입할_수_없다() {
		JoinRequest r = MemberTestData.join();
		JoinRequest noAge = new JoinRequest(r.identity(), r.memberId(), r.password(), r.email(), r.verifiedEmail(), r.nickname(),
				r.joinChannel(), Set.of("SERVICE", "PRIVACY"), false, false, false, false, List.of(), r.ipAddress());
		assertJoinFails(noAge, "terms");
		assertThat(count("member_account")).isZero(); // 아무 행도 남지 않음
	}

	@Test
	void 만_14세_미만은_가입할_수_없다() {
		JoinRequest r = MemberTestData.join();
		LocalDate tooYoung = LocalDate.now().minusYears(14).plusDays(1);
		assertJoinFails(new JoinRequest(MemberTestData.identity("CI-YOUNG", tooYoung), r.memberId(), r.password(),
				r.email(), r.verifiedEmail(), r.nickname(), r.joinChannel(), r.agreedTerms(), true, true, false, false, r.styleCodes(),
				r.ipAddress()), "identity");
	}

	@Test
	void 본인인증_단계에서_나이와_같은_사람을_먼저_확인한다() {
		joinService.verifyIdentity(MemberTestData.identity("CI-STEP1", LocalDate.of(1999, 3, 15))); // 통과

		LocalDate tooYoung = LocalDate.now().minusYears(14).plusDays(1);
		assertThatThrownBy(() -> joinService.verifyIdentity(MemberTestData.identity("CI-STEP1", tooYoung)))
				.isInstanceOf(MemberJoinException.class).hasMessageContaining("만 14세");

		joinService.join(MemberTestData.join());
		assertThatThrownBy(() -> joinService.verifyIdentity(MemberTestData.identity("CI-NEWBIE01", LocalDate.of(1999, 3, 15))))
				.isInstanceOf(MemberJoinException.class).hasMessageContaining("이미 가입한 회원");
	}

	@Test
	void 가입_화면_스타일은_사용_중인_것만_정렬_순서대로() {
		jdbc.update("UPDATE style SET is_active = 'N' WHERE style_code = 'SPORTY'");
		assertThat(joinService.joinStyles()).extracting(s -> s.getStyleCode())
				.containsExactly("MINIMAL", "CASUAL", "CLASSIC", "STREET", "FEMININE");
	}

	@Test
	void 같은_사람은_계정_하나만() {
		joinService.join(MemberTestData.join());
		assertJoinFails(MemberTestData.join("newbie02", "newbie02@example.com", "새봄둘", "CI-NEWBIE01"), "identity");
	}

	@Test
	void 탈퇴_후_30일_안에는_재가입할_수_없다() {
		// 기초 데이터 탈퇴 회원 olduser9의 탈퇴 정보를 이 CI로, 10일 전 탈퇴로 바꿔 둠(롤백됨)
		jdbc.update("UPDATE member_withdrawal SET ci_hash = ?, created_at = NOW() - INTERVAL 10 DAY WHERE member_id = 'olduser9'",
				crypto.hmac("CI-OLDUSER9"));
		assertJoinFails(MemberTestData.join("comeback1", "comeback1@example.com", "돌아온회원", "CI-OLDUSER9"), "identity");

		jdbc.update("UPDATE member_withdrawal SET created_at = NOW() - INTERVAL 31 DAY WHERE member_id = 'olduser9'");
		assertThat(joinService.join(MemberTestData.join("comeback1", "comeback1@example.com", "돌아온회원", "CI-OLDUSER9")))
				.isEqualTo("comeback1");
	}

	@Test
	void 이미_있는_아이디_이메일_닉네임() {
		assertJoinFails(MemberTestData.join("jiwoo01", "x1@example.com", "새닉네임", "CI-X1"), "memberId");
		assertJoinFails(MemberTestData.join("newbie01", "JIWOO01@example.com", "새닉네임", "CI-X1"), "email");
		assertJoinFails(MemberTestData.join("newbie01", "x1@example.com", "지우의옷장", "CI-X1"), "nickname");
	}

	@Test
	void 인증한_이메일로만_가입할_수_있다() {
		JoinRequest r = MemberTestData.join();
		assertJoinFails(withVerifiedEmail(r, null), "email"); // 인증 안 함
		assertJoinFails(withVerifiedEmail(r, new VerifiedEmail("other@example.com", MemberTestData.EMAIL_VERIFIED_AT)), "email"); // 다른 주소를 인증
		assertThat(count("member_account")).isZero();
		// 대소문자만 다른 주소는 같은 이메일(DB 콜레이션과 같게)
		joinService.join(withVerifiedEmail(r, new VerifiedEmail("NewBie01@Example.com", MemberTestData.EMAIL_VERIFIED_AT)));
		assertThat(count("member_account")).isEqualTo(1);
	}

	@Test
	void 비밀번호_규칙() {
		assertJoinFails(withPassword("short1!"), "password"); // 8자 미만
		assertJoinFails(withPassword("onlyletters"), "password"); // 1종류
		assertJoinFails(withPassword("newbie01!!"), "password"); // 아이디 포함
		assertJoinFails(withPassword("한글비밀번호123"), "password");
	}

	@Test
	void 스타일은_최대_3개_선택할_수_있는_것만() {
		JoinRequest r = MemberTestData.join();
		assertJoinFails(withStyles(r, List.of("MINIMAL", "CASUAL", "CLASSIC", "STREET")), "style");
		assertJoinFails(withStyles(r, List.of("NO_SUCH_STYLE")), "style");
	}

	@Test
	void 광고_수신_채널_규칙() {
		JoinRequest r = MemberTestData.join();
		// 마케팅 동의했는데 채널 없음
		assertJoinFails(new JoinRequest(r.identity(), r.memberId(), r.password(), r.email(), r.verifiedEmail(), r.nickname(), r.joinChannel(),
				r.agreedTerms(), false, false, false, false, r.styleCodes(), r.ipAddress()), "marketing");
		// 야간 푸시는 앱 푸시가 있어야
		assertJoinFails(new JoinRequest(r.identity(), r.memberId(), r.password(), r.email(), r.verifiedEmail(), r.nickname(), r.joinChannel(),
				r.agreedTerms(), true, false, false, true, r.styleCodes(), r.ipAddress()), "marketing");
	}

	// ---------------------------------------------------------------- 도우미

	private JoinRequest withPassword(String password) {
		JoinRequest r = MemberTestData.join();
		return new JoinRequest(r.identity(), r.memberId(), password, r.email(), r.verifiedEmail(), r.nickname(), r.joinChannel(),
				r.agreedTerms(), r.smsMarketing(), r.emailMarketing(), r.pushMarketing(), r.nightPushMarketing(),
				r.styleCodes(), r.ipAddress());
	}

	private static JoinRequest withVerifiedEmail(JoinRequest r, VerifiedEmail verified) {
		return new JoinRequest(r.identity(), r.memberId(), r.password(), r.email(), verified, r.nickname(), r.joinChannel(),
				r.agreedTerms(), r.smsMarketing(), r.emailMarketing(), r.pushMarketing(), r.nightPushMarketing(),
				r.styleCodes(), r.ipAddress());
	}

	private static JoinRequest withStyles(JoinRequest r, List<String> styles) {
		return new JoinRequest(r.identity(), r.memberId(), r.password(), r.email(), r.verifiedEmail(), r.nickname(), r.joinChannel(),
				r.agreedTerms(), r.smsMarketing(), r.emailMarketing(), r.pushMarketing(), r.nightPushMarketing(), styles,
				r.ipAddress());
	}

	private void assertJoinFails(JoinRequest req, String field) {
		assertThatThrownBy(() -> joinService.join(req))
				.isInstanceOf(MemberJoinException.class)
				.extracting("field").isEqualTo(field);
	}

	private int count(String table) {
		return jdbc.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE member_id = 'newbie01'", Integer.class);
	}

}
