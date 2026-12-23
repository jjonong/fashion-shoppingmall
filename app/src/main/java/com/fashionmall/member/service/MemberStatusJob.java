package com.fashionmall.member.service;

import java.util.List;
import java.util.function.Predicate;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 배치: 10분마다 정지 기간이 끝난 회원 해제 · 휴면 전환 · 휴면 예정 안내. 회원마다 따로 트랜잭션. 테스트에서는 끔. */
@Component
@ConditionalOnProperty(name = "fashionmall.member.status-job.enabled", havingValue = "true")
public class MemberStatusJob {

	private static final Logger log = LoggerFactory.getLogger(MemberStatusJob.class);

	private final MemberStatusService service;

	public MemberStatusJob(MemberStatusService service) {
		this.service = service;
	}

	@Scheduled(fixedDelay = 600_000, initialDelay = 20_000)
	public void run() {
		each("정지 기간 만료 해제", service.findSuspensionEnded(), service::endSuspension);
		each("휴면 전환", service.findToDormant(), service::makeDormant);
		each("휴면 예정 안내", service.findToNotice(), service::notice);
	}

	private void each(String name, List<String> members, Predicate<String> work) {
		int done = 0;
		for (String memberId : members) {
			try {
				done += work.test(memberId) ? 1 : 0;
			} catch (RuntimeException e) {
				log.warn("{} 실패: {}", name, memberId, e);
			}
		}
		if (done > 0) {
			log.info("{}: {}명", name, done);
		}
	}
}
