package com.fashionmall.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.member.service.MemberGradeService;

/** 회원 등급 월 산정 (기초 데이터 주문으로, 2026-12-01 산정 = 6월 1일 ~ 11월 30일). 날짜는 고정 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class MemberGradeServiceTest {

	static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

	@Autowired
	MemberGradeService service;
	@Autowired
	JdbcTemplate jdbc;
	@MockitoBean
	Clock clock;

	private void at(LocalDateTime t) {
		given(clock.getZone()).willReturn(SEOUL);
		given(clock.instant()).willReturn(t.atZone(SEOUL).toInstant());
	}

	private Map<String, Object> last(String memberId) {
		return jdbc.queryForMap("SELECT * FROM member_grade_history WHERE member_id = ? ORDER BY history_no DESC LIMIT 1", memberId);
	}

	private String grade(String memberId) {
		return jdbc.queryForObject("SELECT grade_code FROM member_account WHERE member_id = ?", String.class, memberId);
	}

	private int coupons(String memberId, String coupon) {
		return jdbc.queryForObject("SELECT COUNT(*) FROM member_coupon WHERE member_id = ? AND coupon_code = ?", Integer.class, memberId, coupon);
	}

	@Test
	void 여섯_달_배송_완료_금액으로_등급을_정하고_등급_쿠폰을_준다() {
		at(LocalDateTime.of(2026, 12, 3, 9, 0)); // 1일에 서버가 꺼져 있었어도
		assertThat(service.findUngraded()).contains("doha90");
		assertThat(service.grade("doha90")).isTrue();
		// 10/9 259,000 + 139,000, 10/26 289,000, 11/20 398,000
		Map<String, Object> h = last("doha90");
		assertThat(h).containsEntry("change_type", "MONTHLY").containsEntry("purchase_score", 1_085_000L)
				.containsEntry("total_score", 1_085_000L).containsEntry("prev_grade_code", "BLACK").containsEntry("grade_code", "GOLD")
				.containsEntry("created_by", "SYSTEM");
		assertThat(h.get("score_from").toString()).isEqualTo("2026-06-01");
		assertThat(h.get("score_to").toString()).isEqualTo("2026-11-30");
		assertThat(h.get("applied_at").toString()).startsWith("2026-12-01T00:00");
		assertThat(grade("doha90")).isEqualTo("GOLD");
		assertThat(coupons("doha90", "CP2026120008")).isEqualTo(1);
		assertThat(coupons("doha90", "CP2026120009")).isZero(); // BLACK 쿠폰은 아님

		// 같은 달에 다시 돌려도 그대로
		assertThat(service.findUngraded()).doesNotContain("doha90");
		assertThat(service.grade("doha90")).isFalse();
		assertThat(coupons("doha90", "CP2026120008")).isEqualTo(1);
	}

	@Test
	void 쿠폰과_포인트로_깎은_금액과_취소한_상품은_점수에서_빠지고_이벤트_적립은_더한다() {
		at(LocalDateTime.of(2026, 12, 1, 0, 0));
		service.grade("jiwoo01");
		int event = jdbc.queryForObject("SELECT COALESCE(SUM(change_point), 0) FROM member_point_history"
				+ " WHERE member_id = 'jiwoo01' AND change_type = 'EARN_EVENT'", Integer.class);
		assertThat(event).isPositive();
		// 코트 398,000 − 5,977 − 1,794, 셔츠 169,000 − 2,537 − 761 (니트는 취소)
		assertThat(last("jiwoo01")).containsEntry("purchase_score", 390_229L + 165_702L).containsEntry("activity_score", (long) event)
				.containsEntry("grade_code", "BLUE");
	}

	@Test
	void 반품한_상품은_빠지고_주문이_없으면_GREEN() {
		at(LocalDateTime.of(2026, 12, 1, 0, 0));
		service.grade("minseo22"); // 239,000 배송 완료, 219,000 반품
		assertThat(last("minseo22")).containsEntry("purchase_score", 239_000L).containsEntry("grade_code", "BLUE");
	}

	@Test
	void 산정_기간이_지난_주문은_빠져_등급이_내려간다() {
		at(LocalDateTime.of(2027, 5, 1, 0, 10)); // 2026-11-01 ~ 2027-04-30: 11/20 배송분만
		service.grade("doha90");
		assertThat(last("doha90")).containsEntry("purchase_score", 398_000L).containsEntry("grade_code", "BLUE");
		at(LocalDateTime.of(2027, 6, 1, 0, 10)); // 2026-12-01부터: 없음
		service.grade("doha90");
		assertThat(last("doha90")).containsEntry("total_score", 0L).containsEntry("prev_grade_code", "BLUE").containsEntry("grade_code", "GREEN");
	}

	@Test
	void 이번_달에_예외_승급한_회원과_이번_달_가입한_회원은_건드리지_않는다() {
		at(LocalDateTime.of(2026, 12, 3, 9, 0));
		jdbc.update("INSERT INTO member_grade_history (member_id, history_no, prev_grade_code, grade_code, change_type, reason, applied_at, created_by, updated_by)"
				+ " VALUES ('hyunwoo88', 90, 'GOLD', 'BLACK', 'PROMOTION', '제휴 카드', '2026-12-02 10:00:00', 'A:admin01', 'A:admin01')");
		jdbc.update("UPDATE member_account SET created_at = '2026-12-01 00:00:00' WHERE member_id = 'seojun7'");
		assertThat(service.findUngraded()).doesNotContain("hyunwoo88", "seojun7");
		assertThat(service.grade("hyunwoo88")).isFalse();
	}

	@Test
	void 휴면_회원은_산정만_하고_쿠폰은_주지_않는다() {
		at(LocalDateTime.of(2026, 12, 3, 9, 0));
		jdbc.update("UPDATE member_account SET status = 'DORMANT' WHERE member_id = 'doha90'");
		assertThat(service.grade("doha90")).isTrue();
		assertThat(coupons("doha90", "CP2026120008")).isZero();
	}

	@Test
	void 등급_화면은_다음_달_예상과_남은_점수를_보여_준다() {
		at(LocalDateTime.of(2026, 12, 23, 9, 0)); // 다음 산정 = 7월 1일부터
		MemberGradeService.Status s = service.status("doha90");
		assertThat(s.nextScore()).isEqualTo(1_085_000L);
		assertThat(s.nextGradeName()).isEqualTo("GOLD");
		assertThat(s.upGradeName()).isEqualTo("BLACK");
		assertThat(s.upScore()).isEqualTo(415_000L);
		assertThat(s.score()).isEqualTo(1_680_000L); // 기초 데이터 11월 산정
	}
}
