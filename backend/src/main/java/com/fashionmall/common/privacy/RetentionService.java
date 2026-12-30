package com.fashionmall.common.privacy;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.IntUnaryOperator;

import org.springframework.stereotype.Service;

import com.fashionmall.member.service.MemberRules;

/**
 * 보관 기간이 지난 개인정보 파기 (기간은 DB 설계의 보관 기준).
 * 검색 기록(90일)과 재입고 알림(발송 90일 뒤)은 각자의 배치가 지움. 주문·결제·배송 기록(5년)은 아직 없음.
 */
@Service
public class RetentionService {

	/** 로그인 기록: 통신비밀보호법 3개월 */
	static final int LOGIN_HISTORY_MONTHS = 3;
	/** 브랜드 관리자 접속 기록: 개인정보 안전성 확보조치 기준 2년 */
	static final int ACCESS_LOG_YEARS = 2;
	/** 운영자 접속 기록 2년, 권한 이력 3년 (같은 기준) */
	static final int ADMIN_LOG_YEARS = 2;
	static final int ADMIN_ROLE_HISTORY_YEARS = 3;
	/** 일별 방문(브라우저 식별 값이 있음): 90일 */
	static final int VISIT_DAYS = 90;
	/** 자동 로그인 세션: 만료·폐기 뒤 30일 */
	static final int SESSION_DAYS = 30;
	/** 인증 토큰: 만료 뒤 7일 */
	static final int TOKEN_DAYS = 7;
	/** 탈퇴할 때 쓴 의견: 1년 */
	static final int WITHDRAW_TEXT_YEARS = 1;

	private static final int CHUNK = 1000;

	private final RetentionMapper mapper;

	public RetentionService(RetentionMapper mapper) {
		this.mapper = mapper;
	}

	/** @return 종류별 파기한 행 수 (0은 뺌) */
	public Map<String, Integer> purge(LocalDateTime now) {
		Map<String, Integer> done = new LinkedHashMap<>();
		run(done, "로그인 기록", n -> mapper.deleteLoginHistory(now.minusMonths(LOGIN_HISTORY_MONTHS), n));
		run(done, "브랜드 관리자 접속 기록", n -> mapper.deleteBrandAccessLog(now.minusYears(ACCESS_LOG_YEARS), n));
		run(done, "운영자 접속 기록", n -> mapper.deleteAdminAccessLog(now.minusYears(ADMIN_LOG_YEARS), n));
		run(done, "운영자 권한 이력", n -> mapper.deleteAdminRoleHistory(now.minusYears(ADMIN_ROLE_HISTORY_YEARS), n));
		run(done, "일별 방문", n -> mapper.deleteVisits(now.toLocalDate().minusDays(VISIT_DAYS), n));
		run(done, "자동 로그인 세션", n -> mapper.deleteSessions(now.minusDays(SESSION_DAYS), n));
		run(done, "운영자 자동 로그인 세션", n -> mapper.deleteAdminSessions(now.minusDays(SESSION_DAYS), n));
		run(done, "브랜드 관리자 자동 로그인 세션", n -> mapper.deleteBrandUserSessions(now.minusDays(SESSION_DAYS), n));
		run(done, "인증 토큰", n -> mapper.deleteTokens(now.minusDays(TOKEN_DAYS), n));
		run(done, "탈퇴 회원 재가입 확인값", n -> mapper.clearWithdrawnCi(now.minusDays(MemberRules.REJOIN_BLOCK_DAYS), n));
		run(done, "탈퇴 의견", n -> mapper.clearWithdrawText(now.minusYears(WITHDRAW_TEXT_YEARS), n));
		return done;
	}

	/** 1,000행씩 나눠 바로 커밋 (트랜잭션을 묶지 않음) */
	private static void run(Map<String, Integer> done, String name, IntUnaryOperator step) {
		int total = 0;
		int n;
		do {
			n = step.applyAsInt(CHUNK);
			total += n;
		} while (n == CHUNK);
		if (total > 0) {
			done.put(name, total);
		}
	}

}
