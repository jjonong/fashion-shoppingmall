package com.fashionmall.benefit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.benefit.service.BenefitScheduleService;
import com.fashionmall.benefit.service.PointException;
import com.fashionmall.benefit.service.PointService;
import com.fashionmall.member.service.MemberJoinService;

/** 포인트 소멸 · 쿠폰 만료 · 생일 쿠폰 배치 (테스트 DB, 롤백). 가입 축하 3,000P와 가입 쿠폰 3장이 있는 새 회원 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class BenefitScheduleTest {

	static final String ME = "schedule01";

	@Autowired
	BenefitScheduleService service;
	@Autowired
	PointService pointService;
	@Autowired
	MemberJoinService joinService;
	@Autowired
	JdbcTemplate jdbc;

	@BeforeEach
	void 가입() {
		joinService.join(BenefitServiceTest.join(ME));
	}

	private int balance() {
		return pointService.balance(ME);
	}

	private void expiresAt(LocalDateTime at) {
		jdbc.update("UPDATE member_point_history SET expires_at = ? WHERE member_id = ? AND change_type = 'EARN_EVENT'", at, ME);
	}

	@Test
	void 기한이_지난_적립분에_남은_포인트만_소멸하고_두_번_돌려도_한_번() {
		LocalDateTime now = LocalDateTime.now();
		pointService.earnEvent(ME, 700, "새 이벤트", "SYSTEM", now);
		jdbc.update("UPDATE member_point_history SET expires_at = ?, remaining_point = 2500 WHERE member_id = ? AND change_point = 3000",
				now.minusMinutes(1), ME);
		jdbc.update("UPDATE member_point SET point_balance = 3200 WHERE member_id = ?", ME); // 500P는 이미 썼음

		assertThat(service.findPointExpiryMembers()).contains(ME);
		assertThat(service.expirePoints(ME)).isEqualTo(2500);
		assertThat(balance()).isEqualTo(700);
		assertThat(jdbc.queryForMap("SELECT change_point, after_point_balance, created_by FROM member_point_history"
				+ " WHERE member_id = ? AND change_type = 'EXPIRE'", ME)).containsEntry("change_point", -2500)
				.containsEntry("after_point_balance", 700).containsEntry("created_by", "SYSTEM");
		assertThat(service.findPointExpiryMembers()).doesNotContain(ME);
		assertThat(service.expirePoints(ME)).isZero();
		assertThat(balance()).isEqualTo(700);
	}

	@Test
	void 아직_기한이_남은_포인트는_소멸하지_않는다() {
		expiresAt(LocalDateTime.now().plusMinutes(5));
		assertThat(service.findPointExpiryMembers()).doesNotContain(ME);
		assertThat(service.expirePoints(ME)).isZero();
		assertThat(balance()).isEqualTo(3000);
	}

	@Test
	void 배치가_돌기_전이라도_지난_포인트는_쓸_수_없다() {
		expiresAt(LocalDateTime.now().minusMinutes(1));
		assertThatThrownBy(() -> pointService.use(ME, 1000, "20261104000001", LocalDateTime.now())).isInstanceOf(PointException.class);
	}

	@Test
	void 기한이_지난_쿠폰만_만료로_바꾼다() {
		jdbc.update("UPDATE member_coupon SET expires_at = ? WHERE member_id = ? AND member_coupon_no = 1", LocalDateTime.now().minusMinutes(1), ME);
		service.expireCoupons();
		assertThat(jdbc.queryForList("SELECT status FROM member_coupon WHERE member_id = ? ORDER BY member_coupon_no", String.class, ME))
				.containsExactly("EXPIRED", "ACTIVE", "ACTIVE");
		assertThat(jdbc.queryForObject("SELECT status FROM member_coupon WHERE member_id = 'jiwoo01' AND member_coupon_no = 1", String.class))
				.isEqualTo("USED"); // 쓴 쿠폰은 그대로
	}

	private int birthdayCoupons() {
		return jdbc.queryForObject("SELECT COUNT(*) FROM member_coupon WHERE member_id = ? AND coupon_code = 'CP2026120010'", Integer.class, ME);
	}

	private void birthday(LocalDate d) {
		// 2월 29일이 아닌 해로 옮겨도 되게 윤년(1996)으로
		jdbc.update("UPDATE member_account SET birth_date = ? WHERE member_id = ?", d.withYear(1996), ME);
	}

	@Test
	void 생일_쿠폰은_일주일_안의_생일에_해마다_한_장() {
		LocalDate today = LocalDate.now();
		birthday(today.plusDays(1));
		assertThat(service.findBirthdayMembers()).doesNotContain(ME);
		birthday(today.minusDays(7));
		assertThat(service.findBirthdayMembers()).doesNotContain(ME);
		birthday(today.minusDays(6)); // 서버가 며칠 꺼져 있었어도
		assertThat(service.findBirthdayMembers()).contains(ME);
		birthday(today);
		assertThat(service.findBirthdayMembers()).contains(ME);
		assertThat(service.issueBirthday(ME)).isEqualTo(1);
		assertThat(birthdayCoupons()).isEqualTo(1);
		assertThat(service.findBirthdayMembers()).doesNotContain(ME);
		assertThat(service.issueBirthday(ME)).isZero();
		// 다음 해 생일에는 다시
		jdbc.update("UPDATE member_coupon SET created_at = ? WHERE member_id = ? AND coupon_code = 'CP2026120010'",
				LocalDateTime.now().minusDays(364), ME);
		assertThat(service.issueBirthday(ME)).isEqualTo(1);
		assertThat(birthdayCoupons()).isEqualTo(2);
	}

	@Test
	void 휴면이나_정지_회원에게는_생일_쿠폰을_주지_않는다() {
		birthday(LocalDate.now());
		jdbc.update("UPDATE member_account SET status = 'DORMANT' WHERE member_id = ?", ME);
		assertThat(service.findBirthdayMembers()).doesNotContain(ME);
	}
}
