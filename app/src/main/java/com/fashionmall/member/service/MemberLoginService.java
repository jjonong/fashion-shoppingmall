package com.fashionmall.member.service;

import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.member.domain.MemberAccount;
import com.fashionmall.member.domain.MemberLogin;
import com.fashionmall.member.domain.MemberLoginHistory;
import com.fashionmall.member.dto.LoginRequest;
import com.fashionmall.member.dto.LoginResult;
import com.fashionmall.member.dto.LoginResultType;
import com.fashionmall.member.mapper.MemberLoginMapper;
import com.fashionmall.member.mapper.MemberMapper;

/**
 * 아이디·비밀번호 로그인.
 * <ol>
 * <li>없는 아이디·탈퇴 회원 → 기록 없이 실패 (화면은 비밀번호 틀림과 같은 문장)</li>
 * <li>회원 로그인 상태 행을 잠금(같은 회원 동시 로그인이 실패 횟수·로그인 번호를 겹치게 쓰지 않게)</li>
 * <li>잠금 해제일시 전이면 잠김</li>
 * <li>비밀번호 확인: 틀리면 연속 실패 +1, 5번째면 30분 잠금(잠글 때 횟수는 0으로 되돌려 풀린 뒤 다시 5번)</li>
 * <li>비밀번호가 맞을 때만 상태를 알려 줌(휴면·이용 정지): 남의 아이디 상태를 비밀번호 없이 알 수 없게</li>
 * <li>성공: 실패 횟수·잠금 초기화, 마지막 로그인일시, 휴면 예정 안내일시 초기화</li>
 * </ol>
 * 실패도 로그인 기록·실패 횟수를 저장해야 해서 예외 대신 결과를 돌려주고 트랜잭션은 커밋한다.
 * 로그인 세션(HttpSession)·자동 로그인은 프론트 단계.
 */
@Service
public class MemberLoginService {

	static final String LOGIN_METHOD_PASSWORD = "PASSWORD";

	private final MemberMapper memberMapper;
	private final MemberLoginMapper loginMapper;
	private final PasswordEncoder passwordEncoder;
	private final Clock clock;

	public MemberLoginService(MemberMapper memberMapper, MemberLoginMapper loginMapper, PasswordEncoder passwordEncoder,
			Clock clock) {
		this.memberMapper = memberMapper;
		this.loginMapper = loginMapper;
		this.passwordEncoder = passwordEncoder;
		this.clock = clock;
	}

	@Transactional
	public LoginResult login(LoginRequest req) {
		String memberId = req.memberId() == null ? "" : req.memberId().strip().toLowerCase();
		MemberAccount account = memberMapper.findById(memberId);
		if (account == null || "WITHDRAWN".equals(account.getStatus())) {
			return result(LoginResultType.NOT_FOUND, null, null, 0);
		}
		MemberLogin login = loginMapper.findForUpdate(memberId);
		if (login == null) { // 탈퇴하지 않은 회원은 가입 때 함께 생기므로 없으면 데이터 오류
			throw new IllegalStateException("회원 로그인 상태 행이 없음: " + memberId);
		}
		LocalDateTime now = LocalDateTime.now(clock).withNano(0);

		if (login.getLockedUntil() != null && login.getLockedUntil().isAfter(now)) {
			record(req, memberId, LoginResultType.LOCKED);
			return result(LoginResultType.LOCKED, account, login, 0);
		}

		if (req.password() == null || account.getPasswordHash() == null
				|| !passwordEncoder.matches(req.password(), account.getPasswordHash())) {
			int fails = login.getLoginFailCount() + 1;
			boolean lockNow = fails >= MemberRules.LOGIN_FAIL_LIMIT;
			login.setLoginFailCount(lockNow ? 0 : fails);
			login.setLockedUntil(lockNow ? now.plusMinutes(MemberRules.LOGIN_LOCK_MINUTES) : null);
			login.setUpdatedBy(memberId);
			loginMapper.updateLogin(login);
			record(req, memberId, LoginResultType.WRONG_PASSWORD);
			if (lockNow) {
				return result(LoginResultType.LOCKED, account, login, 0);
			}
			return result(LoginResultType.WRONG_PASSWORD, account, login, MemberRules.LOGIN_FAIL_LIMIT - fails);
		}

		// 비밀번호가 맞으면 연속 실패는 끊김
		login.setLoginFailCount(0);
		login.setLockedUntil(null);
		login.setUpdatedBy(memberId);

		LoginResultType type = switch (account.getStatus()) {
			case "ACTIVE" -> LoginResultType.SUCCESS;
			case "DORMANT" -> LoginResultType.DORMANT;
			case "SUSPENDED" -> LoginResultType.SUSPENDED;
			default -> throw new IllegalStateException("모르는 회원 상태: " + account.getStatus());
		};
		if (type == LoginResultType.SUCCESS) {
			login.setLastLoginAt(now);
			login.setDormantNoticeSentAt(null); // 다시 로그인하면 휴면 예정 안내를 처음부터
		}
		loginMapper.updateLogin(login);
		record(req, memberId, type);
		return result(type, account, login, 0);
	}

	private void record(LoginRequest req, String memberId, LoginResultType type) {
		MemberLoginHistory h = new MemberLoginHistory();
		h.setMemberId(memberId);
		h.setLoginNo(loginMapper.nextLoginNo(memberId)); // 로그인 상태 행을 잠근 뒤라 겹치지 않음
		h.setLoginMethod(LOGIN_METHOD_PASSWORD);
		h.setLoginResultType(type.name());
		h.setLoginChannel(MemberRules.CHANNELS.contains(req.loginChannel()) ? req.loginChannel() : "PC_WEB");
		h.setIpAddress(req.ipAddress());
		h.setUserAgent(truncate(req.userAgent(), 500));
		h.setCreatedBy(memberId);
		h.setUpdatedBy(memberId);
		loginMapper.insertHistory(h);
	}

	private static LoginResult result(LoginResultType type, MemberAccount account, MemberLogin login, int remaining) {
		boolean success = type == LoginResultType.SUCCESS;
		return new LoginResult(type,
				account == null ? null : account.getMemberId(),
				success ? account.getNickname() : null,
				success ? account.getGradeCode() : null,
				type == LoginResultType.LOCKED ? login.getLockedUntil() : null,
				type == LoginResultType.SUSPENDED ? account.getSuspendedUntil() : null,
				remaining);
	}

	private static String truncate(String s, int max) {
		return s == null || s.length() <= max ? s : s.substring(0, max);
	}

}
