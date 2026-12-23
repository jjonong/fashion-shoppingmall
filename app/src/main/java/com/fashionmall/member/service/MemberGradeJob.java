package com.fashionmall.member.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 배치: 1시간마다 이번 달 등급을 아직 산정하지 않은 회원만 산정 (매월 1일 첫 실행에서 모두). 테스트에서는 끔. */
@Component
@ConditionalOnProperty(name = "fashionmall.member.grade-job.enabled", havingValue = "true")
public class MemberGradeJob {

	private static final Logger log = LoggerFactory.getLogger(MemberGradeJob.class);

	private final MemberGradeService service;

	public MemberGradeJob(MemberGradeService service) {
		this.service = service;
	}

	@Scheduled(fixedDelay = 3_600_000, initialDelay = 55_000)
	public void run() {
		int done = 0;
		for (String memberId : service.findUngraded()) {
			try {
				done += service.grade(memberId) ? 1 : 0;
			} catch (RuntimeException e) {
				log.warn("회원 등급 산정 실패: {}", memberId, e);
			}
		}
		if (done > 0) {
			log.info("회원 등급 월 산정: {}명", done);
		}
	}
}
