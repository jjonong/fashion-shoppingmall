package com.fashionmall.benefit.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

/** 생일 쿠폰을 줄 월-일 (DB 없이) */
class BirthdayRangeTest {

	@Test
	void 연말연시와_2월_29일() {
		assertThat(BenefitScheduleService.birthdays(LocalDate.of(2027, 1, 2))).containsExactly("01-02", "01-01", "12-31", "12-30", "12-29",
				"12-28", "12-27");
		assertThat(BenefitScheduleService.birthdays(LocalDate.of(2027, 2, 28))).contains("02-28", "02-29");
		assertThat(BenefitScheduleService.birthdays(LocalDate.of(2027, 3, 3))).contains("02-28", "02-29");
		assertThat(BenefitScheduleService.birthdays(LocalDate.of(2028, 2, 28))).doesNotContain("02-29");
		assertThat(BenefitScheduleService.birthdays(LocalDate.of(2028, 2, 29))).contains("02-29", "02-28");
	}
}
