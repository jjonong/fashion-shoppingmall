package com.fashionmall.member;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.member.dto.LoginRequest;
import com.fashionmall.member.dto.LoginResult;
import com.fashionmall.member.dto.LoginResultType;
import com.fashionmall.member.service.MemberJoinService;
import com.fashionmall.member.service.MemberLoginService;

/**
 * 로그인 (테스트 DB, 테스트마다 롤백).
 * 기초 데이터 회원의 비밀번호 해시는 가짜라 테스트마다 새로 가입한 회원(newbie01)으로 로그인한다.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class MemberLoginServiceTest {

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

	@Test
	void 로그인_성공() {
		LoginResult r = login("newbie01", MemberTestData.PASSWORD);
		assertThat(r.type()).isEqualTo(LoginResultType.SUCCESS);
		assertThat(r.nickname()).isEqualTo("새봄옷장");
		assertThat(r.gradeCode()).isEqualTo("GREEN");
		assertThat(jdbc.queryForObject("SELECT last_login_at IS NOT NULL FROM member_login WHERE member_id = 'newbie01'", Boolean.class)).isTrue();
		assertThat(history()).containsExactly("SUCCESS");
	}

	@Test
	void 아이디는_대문자로_써도_된다() {
		assertThat(login("NewBie01", MemberTestData.PASSWORD).type()).isEqualTo(LoginResultType.SUCCESS);
	}

	@Test
	void 비밀번호를_5번_틀리면_30분_잠김() {
		for (int i = 1; i <= 4; i++) {
			LoginResult r = login("newbie01", "wrong-pass1");
			assertThat(r.type()).isEqualTo(LoginResultType.WRONG_PASSWORD);
			assertThat(r.remainingAttempts()).isEqualTo(5 - i);
		}
		LoginResult fifth = login("newbie01", "wrong-pass1");
		assertThat(fifth.type()).isEqualTo(LoginResultType.LOCKED);
		assertThat(fifth.lockedUntil()).isNotNull();

		// 잠긴 동안은 맞는 비밀번호도 안 됨
		assertThat(login("newbie01", MemberTestData.PASSWORD).type()).isEqualTo(LoginResultType.LOCKED);
		assertThat(history()).containsExactly("WRONG_PASSWORD", "WRONG_PASSWORD", "WRONG_PASSWORD", "WRONG_PASSWORD",
				"WRONG_PASSWORD", "LOCKED");

		// 잠금 시간이 지나면 다시 로그인
		jdbc.update("UPDATE member_login SET locked_until = NOW() - INTERVAL 1 MINUTE WHERE member_id = 'newbie01'");
		assertThat(login("newbie01", MemberTestData.PASSWORD).type()).isEqualTo(LoginResultType.SUCCESS);
		assertThat(jdbc.queryForObject("SELECT CONCAT(login_fail_count, '/', locked_until IS NULL) FROM member_login WHERE member_id = 'newbie01'", String.class))
				.isEqualTo("0/1");
	}

	@Test
	void 성공하면_연속_실패_횟수가_초기화된다() {
		login("newbie01", "wrong-pass1");
		login("newbie01", "wrong-pass1");
		login("newbie01", MemberTestData.PASSWORD);
		assertThat(login("newbie01", "wrong-pass1").remainingAttempts()).isEqualTo(4);
	}

	@Test
	void 없는_아이디와_탈퇴_회원은_기록_없이_실패() {
		assertThat(login("nobody99", "whatever1").type()).isEqualTo(LoginResultType.NOT_FOUND);
		assertThat(login("olduser9", "whatever1").type()).isEqualTo(LoginResultType.NOT_FOUND); // 기초 데이터 탈퇴 회원
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM member_login_history WHERE member_id IN ('nobody99', 'olduser9') AND created_at >= NOW() - INTERVAL 1 MINUTE", Integer.class))
				.isZero();
	}

	@Test
	void 휴면_이용정지는_비밀번호가_맞을_때만_알려_준다() {
		jdbc.update("UPDATE member_account SET status = 'SUSPENDED', suspended_until = NOW() + INTERVAL 7 DAY WHERE member_id = 'newbie01'");
		assertThat(login("newbie01", "wrong-pass1").type()).isEqualTo(LoginResultType.WRONG_PASSWORD);
		LoginResult suspended = login("newbie01", MemberTestData.PASSWORD);
		assertThat(suspended.type()).isEqualTo(LoginResultType.SUSPENDED);
		assertThat(suspended.suspendedUntil()).isNotNull();

		jdbc.update("UPDATE member_account SET status = 'DORMANT', suspended_until = NULL WHERE member_id = 'newbie01'");
		assertThat(login("newbie01", MemberTestData.PASSWORD).type()).isEqualTo(LoginResultType.DORMANT);
		assertThat(history()).containsExactly("WRONG_PASSWORD", "SUSPENDED", "DORMANT");
		// 휴면·정지는 로그인한 것이 아니라 마지막 로그인일시가 그대로
		assertThat(jdbc.queryForObject("SELECT last_login_at IS NULL FROM member_login WHERE member_id = 'newbie01'", Boolean.class)).isTrue();
	}

	private LoginResult login(String id, String password) {
		return loginService.login(new LoginRequest(id, password, "PC_WEB", "198.51.100.7", "JUnit"));
	}

	private List<String> history() {
		return jdbc.queryForList("SELECT login_result_type FROM member_login_history WHERE member_id = 'newbie01' ORDER BY login_no", String.class);
	}

}
