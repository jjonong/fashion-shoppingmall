package com.fashionmall;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

/** 테스트에서 시각을 옮기는 시계. 뒤쪽 배치 스레드가 동시에 읽어도 되도록 Mockito 가짜 대신 씀 */
public class MovingClock extends Clock {

	private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
	private volatile Instant now = Instant.now();

	public void set(LocalDateTime t) {
		now = t.atZone(SEOUL).toInstant();
	}

	public void set(Instant t) {
		now = t;
	}

	@Override
	public Instant instant() {
		return now;
	}

	@Override
	public ZoneId getZone() {
		return SEOUL;
	}

	@Override
	public Clock withZone(ZoneId zone) {
		return Clock.fixed(now, zone);
	}
}
