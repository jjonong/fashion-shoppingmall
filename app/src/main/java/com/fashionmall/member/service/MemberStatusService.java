package com.fashionmall.member.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.member.domain.MemberAccount;
import com.fashionmall.member.domain.MemberLogin;
import com.fashionmall.member.domain.MemberToken;
import com.fashionmall.member.mapper.MemberInfoMapper;
import com.fashionmall.member.mapper.MemberLoginMapper;
import com.fashionmall.member.mapper.MemberRecoveryMapper;
import com.fashionmall.member.mapper.MemberStatusMapper;

/**
 * 날짜로 바뀌는 회원 상태.
 * <ul>
 * <li>휴면: 마지막 로그인 11개월에 안내 → 1년이 지났고 안내한 지 30일이 지나면 휴면 전환(자동 로그인도 끊음)</li>
 * <li>휴면 해제: 비밀번호를 맞힌 회원이 가입 이메일로 받은 링크(회원 인증 토큰 DORMANT_RELEASE, 24시간, 한 번)로 직접</li>
 * <li>정지 기간이 끝나면 다시 이용 중으로 (기한 없는 정지는 운영자만 풂)</li>
 * </ul>
 */
@Service
public class MemberStatusService {

	public static final String DORMANT_RELEASE = "DORMANT_RELEASE";
	public static final int RELEASE_HOURS = 24;
	static final int NOTICE_MONTHS = 11;
	static final int DORMANT_YEARS = 1;
	static final int NOTICE_DAYS = 30;

	private final MemberStatusMapper mapper;
	private final MemberInfoMapper infoMapper;
	private final MemberLoginMapper loginMapper;
	private final MemberRecoveryMapper recoveryMapper;
	private final Clock clock;

	public MemberStatusService(MemberStatusMapper mapper, MemberInfoMapper infoMapper, MemberLoginMapper loginMapper,
			MemberRecoveryMapper recoveryMapper, Clock clock) {
		this.mapper = mapper;
		this.infoMapper = infoMapper;
		this.loginMapper = loginMapper;
		this.recoveryMapper = recoveryMapper;
		this.clock = clock;
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock).withNano(0);
	}

	// ---------------------------------------------------------------- 운영자의 이용 정지 · 해제

	/**
	 * 이용 정지 (이미 정지 중이면 기간 변경). 자동 로그인도 끊고, 로그인해 있는 브라우저는 다음 요청에서 로그아웃됨.
	 *
	 * @param days 정지 일수, null이면 운영자가 풀 때까지
	 */
	@Transactional
	public void suspend(String memberId, Integer days, String reason, String actor) {
		MemberAccount a = infoMapper.lockAccount(memberId);
		if (a == null || !("ACTIVE".equals(a.getStatus()) || "SUSPENDED".equals(a.getStatus()))) {
			throw new MemberInfoException("이용 중이거나 정지 중인 회원만 정지할 수 있습니다.");
		}
		if (days != null && (days < 1 || days > 365)) {
			throw new MemberInfoException("정지 기간은 1~365일로 정해 주세요.");
		}
		LocalDateTime now = now();
		LocalDateTime until = days == null ? null : now.plusDays(days);
		mapper.suspend(memberId, until, actor);
		mapper.insertSuspendHistory(memberId, a.getStatus(), until, reason, actor);
		infoMapper.revokeSessions(memberId, null, now, actor);
	}

	@Transactional
	public void lift(String memberId, String reason, String actor) {
		if (infoMapper.lockAccount(memberId) == null || mapper.changeStatus(memberId, "SUSPENDED", "ACTIVE", actor) == 0) {
			throw new MemberInfoException("정지 중인 회원이 아닙니다.");
		}
		mapper.insertHistory(memberId, "SUSPENDED", "ACTIVE", "ADMIN", reason, actor);
	}

	// ---------------------------------------------------------------- 정지 기간 만료

	@Transactional(readOnly = true)
	public List<String> findSuspensionEnded() {
		return mapper.findSuspensionEnded(now());
	}

	@Transactional
	public boolean endSuspension(String memberId) {
		MemberAccount a = infoMapper.lockAccount(memberId);
		if (a == null || !"SUSPENDED".equals(a.getStatus()) || a.getSuspendedUntil() == null || a.getSuspendedUntil().isAfter(now())) {
			return false; // 그 사이 운영자가 정지를 연장했거나 이미 풀림
		}
		mapper.changeStatus(memberId, "SUSPENDED", "ACTIVE", "SYSTEM");
		mapper.insertHistory(memberId, "SUSPENDED", "ACTIVE", "SYSTEM", "정지 기간 만료", "SYSTEM");
		return true;
	}

	// ---------------------------------------------------------------- 휴면 안내 · 전환

	@Transactional(readOnly = true)
	public List<String> findToNotice() {
		return mapper.findToNotice(now().minusMonths(NOTICE_MONTHS));
	}

	/** 휴면 예정 안내 (메일 서버가 없어 안내한 시각만 기록) */
	@Transactional
	public boolean notice(String memberId) {
		LocalDateTime now = now();
		return mapper.markNotice(memberId, now.minusMonths(NOTICE_MONTHS), now) > 0;
	}

	@Transactional(readOnly = true)
	public List<String> findToDormant() {
		LocalDateTime now = now();
		return mapper.findToDormant(now.minusYears(DORMANT_YEARS), now.minusDays(NOTICE_DAYS));
	}

	@Transactional
	public boolean makeDormant(String memberId) {
		LocalDateTime now = now();
		MemberLogin l = loginMapper.findForUpdate(memberId); // 로그인과 같은 행을 먼저 잠가 그 사이 로그인한 회원은 건너뜀
		if (l == null || l.getDormantNoticeSentAt() == null || l.getDormantNoticeSentAt().isAfter(now.minusDays(NOTICE_DAYS))
				|| (l.getLastLoginAt() != null && l.getLastLoginAt().isAfter(now.minusYears(DORMANT_YEARS)))) {
			return false;
		}
		if (mapper.changeStatus(memberId, "ACTIVE", "DORMANT", "SYSTEM") == 0) {
			return false;
		}
		mapper.insertHistory(memberId, "ACTIVE", "DORMANT", "SYSTEM", "1년 이상 로그인하지 않음", "SYSTEM");
		infoMapper.revokeSessions(memberId, null, now, "SYSTEM");
		return true;
	}

	// ---------------------------------------------------------------- 휴면 해제

	/** @param token 원문은 메일로만 (연습용으로 화면에) */
	public record ReleaseLink(String token, String email) {
	}

	/** 해제 링크 만들기: 로그인 화면에서 비밀번호를 맞힌 회원만 부름 */
	@Transactional
	public ReleaseLink requestRelease(String memberId) {
		MemberAccount a = infoMapper.lockAccount(memberId);
		if (a == null || !"DORMANT".equals(a.getStatus())) {
			throw new MemberInfoException("휴면 상태인 계정이 아닙니다. 다시 로그인해 주세요.");
		}
		LocalDateTime now = now();
		String token = MemberLoginService.newToken();
		recoveryMapper.deleteUnusedTokens(memberId, DORMANT_RELEASE);
		recoveryMapper.insertToken(memberId, DORMANT_RELEASE, MemberLoginService.sha256(token), now.plusHours(RELEASE_HOURS), now);
		return new ReleaseLink(token, a.getEmail());
	}

	/** 링크를 열었을 때: 쓸 수 있으면 아이디 (여는 것만으로는 풀지 않음: 메일 프로그램이 미리 열어 볼 수 있어서) */
	@Transactional(readOnly = true)
	public String checkRelease(String token) {
		return usable(token == null || token.isBlank() ? null : recoveryMapper.findToken(MemberLoginService.sha256(token))).getMemberId();
	}

	@Transactional
	public String release(String token) {
		MemberToken t = usable(token == null || token.isBlank() ? null : recoveryMapper.findTokenForUpdate(MemberLoginService.sha256(token)));
		String memberId = t.getMemberId();
		if (mapper.changeStatus(memberId, "DORMANT", "ACTIVE", memberId) == 0) {
			throw new MemberInfoException("휴면 상태인 계정이 아닙니다. 로그인해 주세요.");
		}
		mapper.insertHistory(memberId, "DORMANT", "ACTIVE", "CUSTOMER", "본인이 휴면 해제", memberId);
		mapper.clearNotice(memberId);
		recoveryMapper.useToken(memberId, t.getTokenNo(), now());
		return memberId;
	}

	private MemberToken usable(MemberToken t) {
		if (t == null || !DORMANT_RELEASE.equals(t.getTokenType())) {
			throw new MemberInfoException("잘못된 링크입니다. 로그인 화면에서 휴면 해제를 다시 요청해 주세요.");
		}
		if (t.getUsedAt() != null) {
			throw new MemberInfoException("이미 쓴 링크입니다. 로그인해 주세요.");
		}
		if (!now().isBefore(t.getExpiresAt())) {
			throw new MemberInfoException("링크 유효 시간(" + RELEASE_HOURS + "시간)이 지났습니다. 로그인 화면에서 휴면 해제를 다시 요청해 주세요.");
		}
		return t;
	}
}
