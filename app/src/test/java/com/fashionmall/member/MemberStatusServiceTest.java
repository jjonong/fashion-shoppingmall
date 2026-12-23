package com.fashionmall.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.member.service.MemberInfoException;
import com.fashionmall.member.service.MemberJoinService;
import com.fashionmall.member.service.MemberLoginService;
import com.fashionmall.member.service.MemberStatusService;

/** 정지 기간 만료 · 휴면 안내 · 전환 · 해제 (테스트 DB, 롤백) */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class MemberStatusServiceTest {

	static final String ME = "newbie01";

	@Autowired
	MemberStatusService service;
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

	private String status() {
		return jdbc.queryForObject("SELECT status FROM member_account WHERE member_id = ?", String.class, ME);
	}

	private void login(LocalDateTime last, LocalDateTime notice) {
		jdbc.update("UPDATE member_login SET last_login_at = ?, dormant_notice_sent_at = ? WHERE member_id = ?", last, notice, ME);
	}

	private String lastHistory() {
		return jdbc.queryForObject("SELECT CONCAT(prev_status, '>', status, ' ', actor_type) FROM member_status_history WHERE member_id = ?"
				+ " ORDER BY history_no DESC LIMIT 1", String.class, ME);
	}

	@Test
	void 정지_기간이_끝난_회원만_풀고_기한_없는_정지는_그대로() {
		LocalDateTime now = LocalDateTime.now();
		jdbc.update("UPDATE member_account SET status = 'SUSPENDED', suspended_until = ? WHERE member_id = ?", now.plusHours(1), ME);
		assertThat(service.findSuspensionEnded()).doesNotContain(ME);
		assertThat(service.endSuspension(ME)).isFalse();
		jdbc.update("UPDATE member_account SET suspended_until = NULL WHERE member_id = ?", ME);
		assertThat(service.findSuspensionEnded()).doesNotContain(ME);
		assertThat(service.endSuspension(ME)).isFalse();

		jdbc.update("UPDATE member_account SET suspended_until = ? WHERE member_id = ?", now.minusMinutes(1), ME);
		assertThat(service.findSuspensionEnded()).contains(ME);
		assertThat(service.endSuspension(ME)).isTrue();
		assertThat(status()).isEqualTo("ACTIVE");
		assertThat(lastHistory()).isEqualTo("SUSPENDED>ACTIVE SYSTEM");
		assertThat(jdbc.queryForObject("SELECT suspended_until FROM member_account WHERE member_id = ?", LocalDateTime.class, ME)).isNull();
	}

	@Test
	void 열한_달에_안내하고_일_년과_안내_30일이_모두_지나야_휴면() {
		LocalDateTime now = LocalDateTime.now().withNano(0);
		login(now.minusMonths(11).plusDays(1), null);
		assertThat(service.findToNotice()).doesNotContain(ME);
		login(now.minusMonths(11).minusDays(1), null);
		assertThat(service.findToNotice()).contains(ME);
		assertThat(service.notice(ME)).isTrue();
		assertThat(service.findToNotice()).doesNotContain(ME); // 한 번만
		assertThat(service.notice(ME)).isFalse();

		login(now.minusYears(2), now.minusDays(29)); // 안내가 늦었으면 30일을 기다림
		assertThat(service.findToDormant()).doesNotContain(ME);
		assertThat(service.makeDormant(ME)).isFalse();
		login(now.minusYears(1).plusDays(1), now.minusDays(40));
		assertThat(service.findToDormant()).doesNotContain(ME);
		assertThat(service.makeDormant(ME)).isFalse();

		String auto = loginService.startAutoLogin(ME, "PC_WEB", "198.51.100.7", null);
		login(now.minusYears(1).minusDays(1), now.minusDays(31));
		assertThat(service.findToDormant()).contains(ME);
		assertThat(service.makeDormant(ME)).isTrue();
		assertThat(status()).isEqualTo("DORMANT");
		assertThat(lastHistory()).isEqualTo("ACTIVE>DORMANT SYSTEM");
		assertThat(loginService.sessionStamp(ME)).isNull(); // 남아 있던 로그인도 끝남
		assertThat(jdbc.queryForObject("SELECT revoked_at IS NOT NULL FROM member_session WHERE member_id = ?", Boolean.class, ME)).isTrue();
		assertThat(auto).isNotBlank();
	}

	@Test
	void 한_번도_로그인하지_않은_회원은_가입일부터_센다() {
		login(null, null);
		assertThat(service.findToNotice()).doesNotContain(ME);
		jdbc.update("UPDATE member_account SET created_at = ? WHERE member_id = ?", LocalDateTime.now().minusMonths(12), ME);
		assertThat(service.findToNotice()).contains(ME);
		assertThat(service.notice(ME)).isTrue();
	}

	@Test
	void 휴면_해제_링크는_한_번만_24시간_안에() {
		assertThatThrownBy(() -> service.requestRelease(ME)).isInstanceOf(MemberInfoException.class); // 휴면이 아님
		jdbc.update("UPDATE member_account SET status = 'DORMANT' WHERE member_id = ?", ME);
		login(LocalDateTime.now().minusYears(2), LocalDateTime.now().minusDays(60));

		String first = service.requestRelease(ME).token();
		String token = service.requestRelease(ME).token();
		assertThatThrownBy(() -> service.checkRelease(first)).hasMessageContaining("잘못된 링크"); // 마지막 링크만
		assertThat(jdbc.queryForObject("SELECT token_hash FROM member_token WHERE member_id = ?", String.class, ME)).isNotEqualTo(token);
		assertThat(service.checkRelease(token)).isEqualTo(ME);
		assertThat(status()).isEqualTo("DORMANT"); // 여는 것만으로는 안 풀림

		jdbc.update("UPDATE member_token SET expires_at = ? WHERE member_id = ?", LocalDateTime.now().minusMinutes(1), ME);
		assertThatThrownBy(() -> service.release(token)).hasMessageContaining("유효 시간");
		jdbc.update("UPDATE member_token SET expires_at = ? WHERE member_id = ?", LocalDateTime.now().plusHours(1), ME);

		assertThat(service.release(token)).isEqualTo(ME);
		assertThat(status()).isEqualTo("ACTIVE");
		assertThat(lastHistory()).isEqualTo("DORMANT>ACTIVE CUSTOMER");
		assertThat(service.findToDormant()).doesNotContain(ME); // 풀자마자 다시 휴면이 되지 않게
		assertThatThrownBy(() -> service.release(token)).hasMessageContaining("이미 쓴 링크");
	}
}
