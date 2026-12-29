package com.fashionmall.member.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.time.LocalDateTime;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.common.security.DecoyPassword;
import com.fashionmall.member.domain.MemberAccount;
import com.fashionmall.member.domain.MemberLogin;
import com.fashionmall.member.domain.MemberLoginHistory;
import com.fashionmall.member.domain.MemberSession;
import com.fashionmall.member.domain.MemberSocialAccount;
import com.fashionmall.member.mapper.MemberInfoMapper;
import com.fashionmall.member.dto.AutoLoginResult;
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
 * 로그인 세션(HttpSession)은 화면(API) 쪽, 자동 로그인(로그인 상태 유지)은 {@link #startAutoLogin}·{@link #resumeAutoLogin}.
 */
@Service
public class MemberLoginService {

	static final String LOGIN_METHOD_PASSWORD = "PASSWORD";
	static final String LOGIN_METHOD_AUTO = "AUTO_LOGIN";
	/** 자동 로그인 유지 기한: 마지막 사용 후 30일 (사용할 때마다 연장) */
	public static final int AUTO_LOGIN_DAYS = 30;
	/** 같은 토큰으로 동시에 온 요청(탭 여러 개 등): 먼저 온 요청이 토큰을 바꾼 뒤 이 시간 안이면 바꾸지 않고 로그인만 이어 줌 */
	static final long ROTATE_GRACE_SECONDS = 60;

	private static final SecureRandom RANDOM = new SecureRandom();
	/** 방금 바꾼 토큰 검색값 → (회원 아이디, 바꾼 시각). 서버 메모리에만, 1분 지나면 버림 */
	private final Map<String, Rotated> rotated = new ConcurrentHashMap<>();

	private record Rotated(String memberId, LocalDateTime at) {
	}

	private final MemberMapper memberMapper;
	private final MemberLoginMapper loginMapper;
	private final MemberInfoMapper infoMapper;
	private final PasswordEncoder passwordEncoder;
	private final DecoyPassword decoy;
	private final Clock clock;

	public MemberLoginService(MemberMapper memberMapper, MemberLoginMapper loginMapper, MemberInfoMapper infoMapper,
			PasswordEncoder passwordEncoder, DecoyPassword decoy, Clock clock) {
		this.memberMapper = memberMapper;
		this.loginMapper = loginMapper;
		this.infoMapper = infoMapper;
		this.passwordEncoder = passwordEncoder;
		this.decoy = decoy;
		this.clock = clock;
	}

	@Transactional
	public LoginResult login(LoginRequest req) {
		String memberId = req.memberId() == null ? "" : req.memberId().strip().toLowerCase();
		MemberAccount account = memberMapper.findById(memberId);
		if (account == null || "WITHDRAWN".equals(account.getStatus())) {
			decoy.compare(req.password());
			return result(LoginResultType.NOT_FOUND, null, null, 0);
		}
		MemberLogin login = loginMapper.findForUpdate(memberId);
		if (login == null) { // 탈퇴하지 않은 회원은 가입 때 함께 생기므로 없으면 데이터 오류
			throw new IllegalStateException("회원 로그인 상태 행이 없음: " + memberId);
		}
		LocalDateTime now = LocalDateTime.now(clock).withNano(0);

		if (login.getLockedUntil() != null && login.getLockedUntil().isAfter(now)) {
			record(req, LOGIN_METHOD_PASSWORD, memberId, LoginResultType.LOCKED);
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
			record(req, LOGIN_METHOD_PASSWORD, memberId, LoginResultType.WRONG_PASSWORD);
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
		record(req, LOGIN_METHOD_PASSWORD, memberId, type);
		return result(type, account, login, 0);
	}

	// ---------------------------------------------------------------- 소셜 로그인 (연동한 계정으로)

	/**
	 * 소셜 로그인: 제공자 회원 식별값으로 연동한 회원을 찾음(가입은 아이디·비밀번호로만, 소셜은 가입 뒤 연동). 연동한 회원이 없으면 NOT_FOUND(기록 없음).
	 * 비밀번호를 쓰지 않아 연속 실패 잠금은 보지 않고, 휴면·정지는 알려 줌. 로그인 기록의 로그인 수단은 제공자.
	 */
	@Transactional
	public LoginResult socialLogin(String provider, String providerUserId, LoginRequest req) {
		MemberSocialAccount social = infoMapper.findSocialOwner(provider, providerUserId);
		MemberAccount account = social == null ? null : memberMapper.findById(social.getMemberId());
		if (account == null || "WITHDRAWN".equals(account.getStatus())) {
			return result(LoginResultType.NOT_FOUND, null, null, 0);
		}
		String memberId = account.getMemberId();
		MemberLogin login = loginMapper.findForUpdate(memberId);
		LocalDateTime now = LocalDateTime.now(clock).withNano(0);
		LoginResultType type = switch (account.getStatus()) {
			case "ACTIVE" -> LoginResultType.SUCCESS;
			case "DORMANT" -> LoginResultType.DORMANT;
			case "SUSPENDED" -> LoginResultType.SUSPENDED;
			default -> throw new IllegalStateException("모르는 회원 상태: " + account.getStatus());
		};
		if (type == LoginResultType.SUCCESS) {
			login.setLastLoginAt(now);
			login.setDormantNoticeSentAt(null);
			login.setUpdatedBy(memberId);
			loginMapper.updateLogin(login);
		}
		record(req, provider, memberId, type);
		return result(type, account, login, 0);
	}

	// ---------------------------------------------------------------- 자동 로그인 (로그인 상태 유지)

	/**
	 * 로그인에 성공한 뒤 자동 로그인 세션을 만들고 리프레시 토큰 원문을 돌려준다(원문은 쿠키에만, DB에는 SHA-256).
	 */
	@Transactional
	public String startAutoLogin(String memberId, String channel, String ipAddress, String userAgent) {
		loginMapper.findForUpdate(memberId); // 세션 번호를 겹치지 않게
		LocalDateTime now = LocalDateTime.now(clock).withNano(0);
		String token = newToken();
		MemberSession s = new MemberSession();
		s.setMemberId(memberId);
		s.setSessionNo(loginMapper.nextSessionNo(memberId));
		s.setRefreshTokenHash(sha256(token));
		fill(s, channel, ipAddress, userAgent, now);
		s.setCreatedBy(memberId);
		s.setUpdatedBy(memberId);
		loginMapper.insertSession(s);
		return token;
	}

	/**
	 * 자동 로그인 쿠키로 로그인을 이어 간다: 만료·폐기되지 않은 세션이고 회원이 이용 중이면 새 토큰으로 바꾸고 기한 연장,
	 * 마지막 로그인일시·로그인 기록(AUTO_LOGIN)을 남긴다. 휴면·정지면 세션을 끊고 기록을 남긴다.
	 */
	@Transactional
	public AutoLoginResult resumeAutoLogin(String token, String channel, String ipAddress, String userAgent) {
		if (token == null || token.isBlank() || token.length() > 100) {
			return AutoLoginResult.of(AutoLoginResult.Type.ENDED);
		}
		LocalDateTime now = LocalDateTime.now(clock).withNano(0);
		String hash = sha256(token);
		MemberSession s = loginMapper.findSessionByToken(hash);
		if (s == null) {
			Rotated r = rotated.get(hash);
			rotated.values().removeIf(x -> x.at().isBefore(now.minusSeconds(ROTATE_GRACE_SECONDS)));
			if (r != null && !r.at().isBefore(now.minusSeconds(ROTATE_GRACE_SECONDS))) {
				MemberAccount a = memberMapper.findById(r.memberId());
				if (a != null && "ACTIVE".equals(a.getStatus())) {
					return new AutoLoginResult(AutoLoginResult.Type.SUCCESS, a.getMemberId(), a.getNickname(), a.getGradeCode(), null);
				}
			}
			return AutoLoginResult.of(AutoLoginResult.Type.NOT_FOUND);
		}
		if (s.getRevokedAt() != null || !s.getExpiresAt().isAfter(now)) {
			return AutoLoginResult.of(AutoLoginResult.Type.ENDED);
		}
		String memberId = s.getMemberId();
		MemberAccount account = memberMapper.findById(memberId);
		if (account == null || "WITHDRAWN".equals(account.getStatus())) {
			loginMapper.revokeSession(memberId, s.getSessionNo(), now, "SYSTEM");
			return AutoLoginResult.of(AutoLoginResult.Type.ENDED);
		}
		MemberLogin login = loginMapper.findForUpdate(memberId);
		LoginRequest req = new LoginRequest(memberId, null, channel, ipAddress, userAgent);
		if (!"ACTIVE".equals(account.getStatus())) {
			loginMapper.revokeSession(memberId, s.getSessionNo(), now, "SYSTEM");
			record(req, LOGIN_METHOD_AUTO, memberId, "DORMANT".equals(account.getStatus()) ? LoginResultType.DORMANT : LoginResultType.SUSPENDED);
			return AutoLoginResult.of(AutoLoginResult.Type.ENDED);
		}
		String next = newToken();
		s.setRefreshTokenHash(sha256(next));
		fill(s, channel, ipAddress, userAgent, now);
		s.setUpdatedBy(memberId);
		loginMapper.rotateSession(s);
		rotated.put(hash, new Rotated(memberId, now));

		login.setLastLoginAt(now);
		login.setDormantNoticeSentAt(null);
		login.setUpdatedBy(memberId);
		loginMapper.updateLogin(login);
		record(req, LOGIN_METHOD_AUTO, memberId, LoginResultType.SUCCESS);
		return new AutoLoginResult(AutoLoginResult.Type.SUCCESS, memberId, account.getNickname(), account.getGradeCode(), next);
	}

	/** 로그아웃: 이 기기의 자동 로그인 세션을 끊음 (모르는 토큰이면 아무것도 안 함) */
	@Transactional
	public void endAutoLogin(String token) {
		if (token == null || token.isBlank() || token.length() > 100) {
			return;
		}
		MemberSession s = loginMapper.findSessionByToken(sha256(token));
		if (s != null) {
			loginMapper.revokeSession(s.getMemberId(), s.getSessionNo(), LocalDateTime.now(clock).withNano(0), s.getMemberId());
		}
	}

	private void fill(MemberSession s, String channel, String ipAddress, String userAgent, LocalDateTime now) {
		s.setLoginChannel(MemberRules.CHANNELS.contains(channel) ? channel : "PC_WEB");
		s.setDeviceName(deviceName(userAgent));
		s.setIpAddress(ipAddress == null ? "" : truncate(ipAddress, 45));
		s.setLastUsedAt(now);
		s.setExpiresAt(now.plusDays(AUTO_LOGIN_DAYS));
	}

	/** 로그인 기기 목록에 보일 이름: User-Agent에서 브라우저 · 운영체제만 (예: Chrome on Windows) */
	public static String deviceName(String ua) {
		if (ua == null || ua.isBlank()) {
			return null;
		}
		String browser = ua.contains("Edg/") ? "Edge" : ua.contains("SamsungBrowser") ? "Samsung Internet"
				: ua.contains("Firefox/") ? "Firefox" : ua.contains("Chrome/") ? "Chrome" : ua.contains("Safari/") ? "Safari" : "브라우저";
		String os = ua.contains("iPhone") ? "iPhone" : ua.contains("iPad") ? "iPad" : ua.contains("Android") ? "Android"
				: ua.contains("Windows") ? "Windows" : ua.contains("Mac OS X") ? "Mac" : ua.contains("Linux") ? "Linux" : null;
		return os == null ? browser : browser + " on " + os;
	}

	public static String newToken() {
		byte[] b = new byte[32];
		RANDOM.nextBytes(b);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
	}

	@Transactional(readOnly = true)
	public String currentGrade(String memberId) {
		return memberMapper.findById(memberId).getGradeCode();
	}

	/** 로그인 세션 확인값: 이용 중인 회원의 비밀번호 해시를 다시 해시한 값. 이용 중이 아니면(정지·휴면·탈퇴) null */
	@Transactional(readOnly = true)
	public String sessionStamp(String memberId) {
		MemberAccount a = memberMapper.findById(memberId);
		return a == null || !"ACTIVE".equals(a.getStatus()) || a.getPasswordHash() == null ? null : sha256(a.getPasswordHash());
	}

	/** 무작위 토큰이라 SHA-256으로 충분 (HMAC은 휴대폰 번호처럼 경우의 수가 적은 값) */
	public static String sha256(String token) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	private void record(LoginRequest req, String method, String memberId, LoginResultType type) {
		MemberLoginHistory h = new MemberLoginHistory();
		h.setMemberId(memberId);
		h.setLoginNo(loginMapper.nextLoginNo(memberId)); // 로그인 상태 행을 잠근 뒤라 겹치지 않음
		h.setLoginMethod(method);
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
