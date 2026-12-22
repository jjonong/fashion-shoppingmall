package com.fashionmall.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.member.dto.JoinRequest;
import com.fashionmall.member.dto.VerifiedEmail;
import com.fashionmall.member.dto.VerifiedIdentity;
import com.fashionmall.member.service.MemberInfoException;
import com.fashionmall.member.service.MemberJoinService;
import com.fashionmall.member.service.MemberRecoveryService;

/** 아이디 찾기 · 비밀번호 재설정 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class MemberRecoveryServiceTest {

	private static final String ME = "recover01";

	@Autowired
	MemberRecoveryService recoveryService;
	@Autowired
	MemberJoinService joinService;
	@Autowired
	JdbcTemplate jdbc;
	@Autowired
	PasswordEncoder passwordEncoder;

	@BeforeEach
	void 가입() {
		String email = ME + "@example.com";
		joinService.join(new JoinRequest(identity("CI-" + ME), ME, "benefit!2026", email, new VerifiedEmail(email, LocalDateTime.now()),
				ME + "닉", "PC_WEB", Set.of("SERVICE", "PRIVACY", "AGE_14"), false, false, false, false, List.of(), "198.51.100.9"));
	}

	private static VerifiedIdentity identity(String ci) {
		return new VerifiedIdentity("혜택해", "01044445555", LocalDate.of(1996, 6, 6), "F", ci, LocalDateTime.now());
	}

	@Test
	void 본인인증으로_아이디_찾기() {
		var found = recoveryService.findId(identity("CI-" + ME));
		assertThat(found.memberId()).isEqualTo(ME);
		assertThat(found.status()).isEqualTo("ACTIVE");
		assertThatThrownBy(() -> recoveryService.findId(identity("CI-nobody"))).isInstanceOf(MemberInfoException.class)
				.hasMessageContaining("가입한 회원이 없습니다");
		jdbc.update("UPDATE member_account SET status = 'WITHDRAWN', nickname = CONCAT('deleted_', member_id), withdrawn_at = NOW(), password_hash = NULL WHERE member_id = ?", ME);
		assertThatThrownBy(() -> recoveryService.findId(identity("CI-" + ME))).isInstanceOf(MemberInfoException.class);
	}

	@Test
	void 이메일이_맞아야_재설정_링크() {
		// 틀리면 예외가 아니라 null (화면 응답을 같게 하려고), 토큰도 만들지 않음
		assertThat(recoveryService.requestReset(ME, "other@example.com")).isNull();
		assertThat(recoveryService.requestReset("nobody99", ME + "@example.com")).isNull();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM member_token WHERE member_id = ?", Integer.class, ME)).isZero();
		var link = recoveryService.requestReset(" " + ME.toUpperCase() + " ", (ME + "@EXAMPLE.com"));
		assertThat(link.token()).hasSizeGreaterThan(40);
		// DB에는 원문이 아니라 SHA-256만
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM member_token WHERE member_id = ? AND token_hash = ?", Integer.class, ME, link.token()))
				.isZero();
		assertThat(recoveryService.checkReset(link.token()).memberId()).isEqualTo(ME);
		// 다시 요청하면 앞 링크는 못 씀
		var second = recoveryService.requestReset(ME, ME + "@example.com");
		assertThatThrownBy(() -> recoveryService.checkReset(link.token())).hasMessageContaining("잘못된 링크");
		assertThat(recoveryService.checkReset(second.token()).memberId()).isEqualTo(ME);
	}

	@Test
	void 새_비밀번호로_바꾸고_잠금을_풀고_자동_로그인을_끊음() {
		var link = recoveryService.requestReset(ME, ME + "@example.com");
		jdbc.update("UPDATE member_login SET login_fail_count = 5, locked_until = ? WHERE member_id = ?", LocalDateTime.now().plusMinutes(20), ME);
		jdbc.update("INSERT INTO member_session (member_id, session_no, refresh_token_hash, login_channel, ip_address, expires_at, last_used_at, created_by, updated_by) "
				+ "VALUES (?, 1, ?, 'PC_WEB', '198.51.100.9', ?, NOW(), ?, ?)", ME, "a".repeat(64), LocalDateTime.now().plusDays(10), ME, ME);

		assertThatThrownBy(() -> recoveryService.reset(link.token(), "short", "short")).isInstanceOf(MemberInfoException.class);
		assertThatThrownBy(() -> recoveryService.reset(link.token(), "benefit!2026", "benefit!2026")).hasMessageContaining("지금 비밀번호와 다른");
		assertThatThrownBy(() -> recoveryService.reset(link.token(), "newpass!2026", "newpass!2027")).hasMessageContaining("서로 다릅니다");
		assertThat(recoveryService.reset(link.token(), "newpass!2026", "newpass!2026")).isEqualTo(1);

		String hash = jdbc.queryForObject("SELECT password_hash FROM member_account WHERE member_id = ?", String.class, ME);
		assertThat(passwordEncoder.matches("newpass!2026", hash)).isTrue();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM member_password_history WHERE member_id = ?", Integer.class, ME)).isEqualTo(1);
		assertThat(jdbc.queryForMap("SELECT login_fail_count, locked_until FROM member_login WHERE member_id = ?", ME))
				.containsEntry("login_fail_count", 0).containsEntry("locked_until", null);
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM member_session WHERE member_id = ? AND revoked_at IS NULL", Integer.class, ME)).isZero();
		// 한 번 쓴 링크는 다시 못 씀
		assertThatThrownBy(() -> recoveryService.reset(link.token(), "again!2026x", "again!2026x")).hasMessageContaining("이미 쓴 링크");
		// 시간이 지난 링크
		var late = recoveryService.requestReset(ME, ME + "@example.com");
		jdbc.update("UPDATE member_token SET expires_at = ? WHERE member_id = ? AND used_at IS NULL", LocalDateTime.now().minusMinutes(1), ME);
		assertThatThrownBy(() -> recoveryService.checkReset(late.token())).hasMessageContaining("유효 시간");
	}

}
