package com.fashionmall.member.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.common.crypto.PersonalDataCrypto;
import com.fashionmall.common.practice.PracticeAccount;
import com.fashionmall.member.domain.MemberAccount;
import com.fashionmall.member.domain.MemberToken;
import com.fashionmall.member.dto.VerifiedIdentity;
import com.fashionmall.member.mapper.MemberInfoMapper;
import com.fashionmall.member.mapper.MemberMapper;
import com.fashionmall.member.mapper.MemberRecoveryMapper;

/**
 * 아이디 찾기 · 비밀번호 재설정.
 * <ul>
 * <li>아이디 찾기: 휴대폰 본인인증 결과(CI)로 탈퇴하지 않은 회원을 찾아 아이디를 그대로 보여 줌(본인인증을 거쳤으므로)</li>
 * <li>비밀번호 재설정: 아이디 + 가입 이메일이 맞으면 회원 인증 토큰(PASSWORD_RESET, 30분, DB에는 SHA-256만)을 만들어
 * 메일로 링크를 보냄(연습용: 메일 서버가 없어 링크를 화면에 보여 줌). 링크에서 새 비밀번호를 정하면 토큰은 사용 처리,
 * 비밀번호 이력·재사용 금지는 비밀번호 변경과 같고, 로그인 잠금을 풀고 모든 기기의 자동 로그인을 끊음</li>
 * </ul>
 */
@Service
public class MemberRecoveryService {

	public static final String PASSWORD_RESET = "PASSWORD_RESET";
	public static final int RESET_MINUTES = 30;

	private final MemberRecoveryMapper recoveryMapper;
	private final MemberMapper memberMapper;
	private final MemberInfoMapper infoMapper;
	private final PersonalDataCrypto crypto;
	private final PasswordEncoder passwordEncoder;
	private final Clock clock;

	private final PracticeAccount practice;

	public MemberRecoveryService(MemberRecoveryMapper recoveryMapper, MemberMapper memberMapper, MemberInfoMapper infoMapper,
			PersonalDataCrypto crypto, PasswordEncoder passwordEncoder, Clock clock, PracticeAccount practice) {
		this.practice = practice;
		this.recoveryMapper = recoveryMapper;
		this.memberMapper = memberMapper;
		this.infoMapper = infoMapper;
		this.crypto = crypto;
		this.passwordEncoder = passwordEncoder;
		this.clock = clock;
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock);
	}

	// ---------------------------------------------------------------- 아이디 찾기

	/** @param providers 연동한 소셜 제공자 (소셜로 로그인하던 회원이 알아보게) */
	public record FoundId(String memberId, LocalDateTime joinedAt, String status, List<String> providers) {
	}

	@Transactional(readOnly = true)
	public FoundId findId(VerifiedIdentity identity) {
		MemberAccount a = recoveryMapper.findByCiHash(crypto.hmac(identity.ci()));
		if (a == null) {
			throw new MemberInfoException("본인인증한 정보로 가입한 회원이 없습니다.");
		}
		return new FoundId(a.getMemberId(), a.getCreatedAt(), a.getStatus(), recoveryMapper.findProviders(a.getMemberId()));
	}

	// ---------------------------------------------------------------- 비밀번호 재설정

	/** 재설정 링크용 토큰 (원문은 메일로만, 연습용으로 화면에) */
	public record ResetLink(String token, String email, LocalDateTime expiresAt) {
	}

	@Transactional
	public ResetLink requestReset(String memberId, String email) {
		// 틀려도 예외로 알려 주지 않고 null: 화면 응답이 같아야 회원인지 아닌지 알 수 없음 (보안 기준서 3.4)
		String id = memberId == null ? "" : memberId.strip().toLowerCase();
		String e = email == null ? "" : email.strip();
		MemberAccount a = id.isEmpty() ? null : infoMapper.lockAccount(id);
		// 실습용 공용 계정은 재설정 불가: 링크가 화면에 보이는 연습용 기능이라 비밀번호를 몰라도 바꿀 수 있게 됨
		if (a == null || practice.is(id) || "WITHDRAWN".equals(a.getStatus()) || !e.equalsIgnoreCase(a.getEmail())) {
			return null;
		}
		LocalDateTime now = now();
		String token = MemberLoginService.newToken();
		recoveryMapper.deleteUnusedTokens(id, PASSWORD_RESET);
		LocalDateTime expires = now.plusMinutes(RESET_MINUTES);
		recoveryMapper.insertToken(id, PASSWORD_RESET, MemberLoginService.sha256(token), expires, now);
		return new ResetLink(token, a.getEmail(), expires);
	}

	/** 링크를 열었을 때: 쓸 수 있는 토큰이면 아이디와 남은 시간 */
	public record ResetTarget(String memberId, LocalDateTime expiresAt) {
	}

	@Transactional(readOnly = true)
	public ResetTarget checkReset(String token) {
		MemberToken t = token == null || token.isBlank() ? null : recoveryMapper.findToken(MemberLoginService.sha256(token));
		return new ResetTarget(usable(t).getMemberId(), t.getExpiresAt());
	}

	private MemberToken usable(MemberToken t) {
		if (t == null || !PASSWORD_RESET.equals(t.getTokenType())) {
			throw new MemberInfoException("잘못된 링크입니다. 비밀번호 재설정을 다시 요청해 주세요.");
		}
		if (t.getUsedAt() != null) {
			throw new MemberInfoException("이미 쓴 링크입니다. 비밀번호 재설정을 다시 요청해 주세요.");
		}
		if (!now().isBefore(t.getExpiresAt())) {
			throw new MemberInfoException("링크 유효 시간(" + RESET_MINUTES + "분)이 지났습니다. 비밀번호 재설정을 다시 요청해 주세요.");
		}
		return t;
	}

	/** 새 비밀번호로 바꿈. 끊은 자동 로그인 세션 수 */
	@Transactional
	public int reset(String token, String next, String confirm) {
		MemberToken t = usable(token == null || token.isBlank() ? null : recoveryMapper.findTokenForUpdate(MemberLoginService.sha256(token)));
		String memberId = t.getMemberId();
		MemberAccount a = infoMapper.lockAccount(memberId);
		if (a == null || "WITHDRAWN".equals(a.getStatus())) {
			throw new MemberInfoException("잘못된 링크입니다. 비밀번호 재설정을 다시 요청해 주세요.");
		}
		String problem = MemberRules.passwordProblem(next, memberId);
		if (problem != null) {
			throw new MemberInfoException(problem);
		}
		if (!next.equals(confirm)) {
			throw new MemberInfoException("새 비밀번호가 서로 다릅니다.");
		}
		if (a.getPasswordHash() != null && passwordEncoder.matches(next, a.getPasswordHash())) {
			throw new MemberInfoException("지금 비밀번호와 다른 비밀번호를 입력해 주세요.");
		}
		for (String old : infoMapper.findPasswordHistory(memberId)) {
			if (passwordEncoder.matches(next, old)) {
				throw new MemberInfoException("최근에 쓴 비밀번호는 다시 쓸 수 없습니다. (지금 비밀번호와 직전 "
						+ MemberInfoService.PASSWORD_HISTORY_KEEP + "개)");
			}
		}
		LocalDateTime now = now();
		if (a.getPasswordHash() != null) {
			infoMapper.insertPasswordHistory(memberId, a.getPasswordHash());
			infoMapper.deleteOldPasswordHistory(memberId, MemberInfoService.PASSWORD_HISTORY_KEEP);
		}
		infoMapper.updatePassword(memberId, passwordEncoder.encode(next));
		recoveryMapper.useToken(memberId, t.getTokenNo(), now);
		recoveryMapper.clearLoginLock(memberId);
		return infoMapper.revokeSessions(memberId, null, now, memberId);
	}

}
