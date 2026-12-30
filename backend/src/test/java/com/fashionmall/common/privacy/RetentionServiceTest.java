package com.fashionmall.common.privacy;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/** 보관 기간 경계: 기간이 하루 지난 것만 파기하고 하루 남은 것은 그대로 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class RetentionServiceTest {

	static final LocalDateTime NOW = LocalDateTime.of(2030, 6, 15, 12, 0);

	@Autowired
	RetentionService service;
	@Autowired
	JdbcTemplate jdbc;

	@BeforeEach
	void 기초_데이터는_비움() {
		for (String t : new String[] { "member_login_history", "brand_user_access_log", "member_session", "member_token", "admin_access_log",
				"admin_role_history" }) {
			jdbc.update("DELETE FROM " + t);
		}
	}

	private int count(String table) {
		return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
	}

	private void loginHistory(int no, LocalDateTime at) {
		jdbc.update("INSERT INTO member_login_history (member_id, login_no, login_method, login_result_type, login_channel, ip_address, created_by, updated_by, created_at)"
				+ " VALUES ('doha90', ?, 'PASSWORD', 'SUCCESS', 'PC_WEB', '198.51.100.7', 'doha90', 'doha90', ?)", no, at);
	}

	private void accessLog(int no, LocalDateTime at) {
		jdbc.update("INSERT INTO brand_user_access_log (brand_user_id, log_no, access_type, ip_address, created_by, updated_by, created_at)"
				+ " VALUES ('an_admin', ?, 'LOGIN', '198.51.100.7', 'B:an_admin', 'B:an_admin', ?)", no, at);
	}

	private void session(int no, LocalDateTime expires, LocalDateTime revoked) {
		jdbc.update("INSERT INTO member_session (member_id, session_no, refresh_token_hash, login_channel, ip_address, last_used_at, expires_at, revoked_at, created_by, updated_by)"
				+ " VALUES ('doha90', ?, SHA2(?, 256), 'PC_WEB', '198.51.100.7', ?, ?, ?, 'doha90', 'doha90')", no, "s" + no, NOW, expires, revoked);
	}

	private void visit(LocalDateTime at) {
		jdbc.update("INSERT INTO visit_daily (visit_date, visitor_key, visit_channel, created_by, updated_by) VALUES (?, UUID(), 'PC_WEB', 'SYSTEM', 'SYSTEM')",
				at.toLocalDate());
	}

	private void token(int no, LocalDateTime expires) {
		jdbc.update("INSERT INTO member_token (member_id, token_no, token_type, token_hash, expires_at, created_by, updated_by)"
				+ " VALUES ('doha90', ?, 'PASSWORD_RESET', SHA2(?, 256), ?, 'SYSTEM', 'SYSTEM')", no, "t" + no, expires);
	}

	@Test
	void 기간이_지난_기록만_지운다() {
		loginHistory(1, NOW.minusMonths(3).minusDays(1));
		loginHistory(2, NOW.minusMonths(3).plusDays(1));
		accessLog(1, NOW.minusYears(2).minusDays(1));
		accessLog(2, NOW.minusYears(2).plusDays(1));
		visit(NOW.minusDays(91));
		visit(NOW.minusDays(89));
		session(1, NOW.minusDays(31), null); // 만료 31일
		session(2, NOW.plusDays(5), NOW.minusDays(31)); // 폐기 31일
		session(3, NOW.minusDays(29), null);
		session(4, NOW.plusDays(5), null); // 쓰는 중
		token(1, NOW.minusDays(8));
		token(2, NOW.minusDays(6));

		assertThat(service.purge(NOW)).containsEntry("로그인 기록", 1).containsEntry("브랜드 관리자 접속 기록", 1).containsEntry("일별 방문", 1)
				.containsEntry("자동 로그인 세션", 2).containsEntry("인증 토큰", 1);
		assertThat(jdbc.queryForList("SELECT login_no FROM member_login_history", Integer.class)).containsExactly(2);
		assertThat(jdbc.queryForList("SELECT log_no FROM brand_user_access_log", Integer.class)).containsExactly(2);
		assertThat(jdbc.queryForList("SELECT session_no FROM member_session ORDER BY session_no", Integer.class)).containsExactly(3, 4);
		assertThat(jdbc.queryForList("SELECT token_no FROM member_token", Integer.class)).containsExactly(2);
		assertThat(service.purge(NOW)).isEmpty(); // 다시 돌려도 그대로
	}

	@Test
	void 운영자_접속_기록은_2년_권한_이력은_3년() {
		String log = "INSERT INTO admin_access_log (admin_id, log_no, access_type, ip_address, created_by, updated_by, created_at)"
				+ " VALUES ('admin01', ?, 'LOGIN', '198.51.100.7', 'A:admin01', 'A:admin01', ?)";
		jdbc.update(log, 1, NOW.minusYears(2).minusDays(1));
		jdbc.update(log, 2, NOW.minusYears(2).plusDays(1));
		String role = "INSERT INTO admin_role_history (admin_id, history_no, action_type, role_code, reason, created_by, updated_by, created_at)"
				+ " VALUES ('admin01', ?, 'GRANT', 'SUPER', '발급', 'SYSTEM', 'SYSTEM', ?)";
		jdbc.update(role, 1, NOW.minusYears(3).minusDays(1));
		jdbc.update(role, 2, NOW.minusYears(3).plusDays(1));
		assertThat(service.purge(NOW)).containsEntry("운영자 접속 기록", 1).containsEntry("운영자 권한 이력", 1);
		assertThat(count("admin_access_log")).isEqualTo(1);
		assertThat(count("admin_role_history")).isEqualTo(1);
	}

	@Test
	void 천_건이_넘어도_나눠서_모두_지운다() {
		jdbc.update("INSERT INTO member_login_history (member_id, login_no, login_method, login_result_type, login_channel, ip_address, created_by, updated_by, created_at)"
				+ " WITH RECURSIVE n AS (SELECT 1 AS i UNION ALL SELECT i + 1 FROM n WHERE i < 1000)"
				+ " SELECT m.member_id, n.i, 'PASSWORD', 'SUCCESS', 'PC_WEB', '198.51.100.7', 'SYSTEM', 'SYSTEM', '2026-01-01' FROM n"
				+ " JOIN member_account m ON m.member_id IN ('doha90', 'olduser9')");
		assertThat(count("member_login_history")).isEqualTo(2000);
		assertThat(service.purge(NOW)).containsEntry("로그인 기록", 2000);
		assertThat(count("member_login_history")).isZero();
	}

	@Test
	void 탈퇴_정보는_확인값_30일_의견_1년_뒤에_비우고_사유는_남긴다() {
		String row = "SELECT CONCAT(ci_hash IS NULL, withdraw_free_text IS NULL, withdraw_reason_type IS NULL) FROM member_withdrawal WHERE member_id = 'olduser9'";
		jdbc.update("UPDATE member_withdrawal SET created_at = ? WHERE member_id = 'olduser9'", NOW.minusDays(29));
		service.purge(NOW);
		assertThat(jdbc.queryForObject(row, String.class)).isEqualTo("000");
		jdbc.update("UPDATE member_withdrawal SET created_at = ? WHERE member_id = 'olduser9'", NOW.minusDays(31));
		service.purge(NOW);
		assertThat(jdbc.queryForObject(row, String.class)).isEqualTo("100");
		jdbc.update("UPDATE member_withdrawal SET created_at = ? WHERE member_id = 'olduser9'", NOW.minusYears(1).minusDays(1));
		service.purge(NOW);
		assertThat(jdbc.queryForObject(row, String.class)).isEqualTo("110");
	}
}
