package com.fashionmall.admin.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.fashionmall.admin.domain.AdminAccessLog;
import com.fashionmall.admin.domain.AdminLogin;
import com.fashionmall.admin.domain.AdminUser;
import com.fashionmall.admin.mapper.AdminMapper;
import com.fashionmall.admin.web.AdminPrincipal;
import com.fashionmall.common.crypto.PersonalDataCrypto;
import com.fashionmall.common.practice.PracticeAccount;
import com.fashionmall.common.security.DecoyPassword;
import com.fashionmall.common.security.DeviceLogin;
import com.fashionmall.common.security.DeviceLogin.Desk;
import com.fashionmall.common.security.TempPassword;
import com.fashionmall.common.security.Totp;
import com.fashionmall.member.service.MemberRules;

/**
 * 운영자 로그인: 아이디·비밀번호 → OTP 앱 번호(처음이면 등록) → 임시 비밀번호면 새 비밀번호.
 * <ul>
 * <li>비밀번호와 OTP 번호 실패를 함께 세어 5번이면 잠김. 시간이 지나도 풀리지 않고 최고관리자가 푼다.
 * 횟수는 로그인이 끝나야 0이 됨(비밀번호를 아는 사람이 OTP 번호를 계속 대입하지 못하게)</li>
 * <li>한 번 쓴 OTP 번호는 다시 못 씀 (서버 메모리, 서버 1대 기준)</li>
 * <li>실패도 횟수·접속 기록을 남겨야 해서 예외 대신 결과를 돌려주고 커밋한다</li>
 * </ul>
 */
@Service
public class AdminLoginService {

	public static final int FAIL_LIMIT = 5;
	/** 비밀번호를 바꾼 지 이만큼 지나면 변경 안내 */
	public static final int PASSWORD_DAYS = 90;
	/** 최고관리자가 발급한 임시 비밀번호의 앞 글자. 이걸로 로그인하면 새 비밀번호를 정해야 끝나고, 새 비밀번호에는 쓸 수 없음 */
	public static final String TEMP_PREFIX = TempPassword.PREFIX;

	public enum Result {
		OK, WRONG, LOCKED, SUSPENDED
	}

	/** @param enroll OTP를 아직 등록하지 않음 */
	public record Checked(Result result, boolean enroll) {
	}

	/** @param stamp 로그인 세션 확인값 (비밀번호나 OTP가 바뀌면 달라짐) */
	public record Current(AdminPrincipal user, String stamp, boolean passwordOld) {
	}

	private final AdminMapper mapper;
	private final PasswordEncoder passwordEncoder;
	private final DecoyPassword decoy;
	private final PersonalDataCrypto crypto;
	private final Clock clock;
	/** 운영자 → 마지막으로 쓴 OTP 시간 칸 */
	private final Map<String, Long> usedSteps = new ConcurrentHashMap<>();

	private final PracticeAccount practice;
	private final DeviceLogin device;

	public AdminLoginService(AdminMapper mapper, PasswordEncoder passwordEncoder, DecoyPassword decoy, PersonalDataCrypto crypto, Clock clock, PracticeAccount practice,
			DeviceLogin device) {
		this.device = device;
		this.practice = practice;
		this.mapper = mapper;
		this.passwordEncoder = passwordEncoder;
		this.decoy = decoy;
		this.crypto = crypto;
		this.clock = clock;
	}

	public static String normalize(String adminId) {
		return adminId == null ? "" : adminId.strip().toLowerCase();
	}

	@Transactional
	public Checked checkPassword(String adminId, String password, String ip, String userAgent) {
		String id = normalize(adminId);
		AdminUser user = id.isEmpty() ? null : mapper.findUser(id);
		if (user == null || "RETIRED".equals(user.getStatus())) {
			decoy.compare(password);
			return new Checked(Result.WRONG, false);
		}
		id = user.getAdminId();
		AdminLogin login = mapper.lockLogin(id);
		if (login.getLockedAt() != null) {
			log(id, "LOGIN_FAIL", null, null, "잠긴 계정 로그인 시도", ip, userAgent);
			return new Checked(Result.LOCKED, false);
		}
		if (password == null || !passwordEncoder.matches(password, user.getPasswordHash())) {
			return new Checked(fail(login, "비밀번호 불일치", ip, userAgent), false);
		}
		if (!"ACTIVE".equals(user.getStatus())) {
			log(id, "LOGIN_FAIL", null, null, "이용 정지 계정", ip, userAgent);
			return new Checked(Result.SUSPENDED, false);
		}
		return new Checked(Result.OK, user.getOtpSecretEnc() == null);
	}

	/** 실습용 공용 계정이면 OTP 단계를 건너뜀 */
	@Transactional(readOnly = true)
	public boolean skipsOtp(String adminId) {
		AdminUser u = mapper.findUser(adminId);
		return u != null && practice.skipsOtp(u.getAdminId(), u.getRoleCode());
	}

	/** @param pendingSecret 등록 중인 비밀키 (이미 등록했으면 null) */
	@Transactional
	public Result checkOtp(String adminId, String pendingSecret, String code, String ip, String userAgent) {
		AdminLogin login = mapper.lockLogin(adminId);
		if (login.getLockedAt() != null) {
			log(adminId, "LOGIN_FAIL", null, null, "잠긴 계정 로그인 시도", ip, userAgent);
			return Result.LOCKED;
		}
		AdminUser user = mapper.findUser(adminId);
		if (!"ACTIVE".equals(user.getStatus())) {
			return Result.SUSPENDED;
		}
		String secret = pendingSecret != null ? pendingSecret : user.getOtpSecretEnc() == null ? null : crypto.decrypt(user.getOtpSecretEnc());
		long step = secret == null ? -1 : Totp.match(secret, code == null ? null : code.strip(), clock.instant());
		if (step < 0 || step <= usedSteps.getOrDefault(adminId, -1L)) {
			return fail(login, "2차 인증번호 불일치", ip, userAgent);
		}
		usedSteps.put(adminId, step);
		return Result.OK;
	}

	private Result fail(AdminLogin login, String what, String ip, String userAgent) {
		int fails = login.getLoginFailCount() + 1;
		boolean lock = fails >= FAIL_LIMIT;
		login.setLoginFailCount(Math.min(fails, FAIL_LIMIT));
		login.setLockedAt(lock ? now() : null);
		login.setUpdatedBy("SYSTEM");
		mapper.updateLogin(login);
		log(login.getAdminId(), "LOGIN_FAIL", null, null, lock ? what + " (" + FAIL_LIMIT + "번째, 잠금)" : what, ip, userAgent);
		return lock ? Result.LOCKED : Result.WRONG;
	}

	/**
	 * 모든 단계가 끝남: 새로 등록한 비밀키·새 비밀번호 저장, 마지막 로그인일시, 접속 기록 LOGIN
	 *
	 * @param newSecret 새로 등록한 비밀키 (없으면 null)
	 * @param newPassword 임시 비밀번호를 바꾼 새 비밀번호 (없으면 null)
	 * @return 그 사이 정지·초기화되었거나 다른 곳에서 먼저 등록했으면 null
	 */
	@Transactional
	public Current complete(String adminId, String newSecret, String newPassword, String ip, String userAgent) {
		AdminLogin login = mapper.lockLogin(adminId);
		AdminUser user = mapper.findUser(adminId);
		if (login.getLockedAt() != null || !"ACTIVE".equals(user.getStatus()) 
				|| !practice.skipsOtp(adminId, user.getRoleCode()) && (user.getOtpSecretEnc() == null) != (newSecret != null)) {
			return null;
		}
		if (newPassword != null) {
			setPassword(user, newPassword);
			device.revokeAll(Desk.ADMIN, adminId, null, "A:" + adminId);
		}
		if (newSecret != null) {
			user.setOtpSecretEnc(crypto.encrypt(newSecret));
		}
		if (newPassword != null || newSecret != null) {
			user.setUpdatedBy("A:" + adminId);
			mapper.updateUser(user);
		}
		login.setLoginFailCount(0);
		login.setLastLoginAt(now());
		login.setUpdatedBy("SYSTEM");
		mapper.updateLogin(login);
		log(adminId, "LOGIN", null, null, newSecret == null ? null : "2차 인증 등록", ip, userAgent);
		return toCurrent(user);
	}

	/**
	 * 자동 로그인: 쿠키의 기기를 확인한 뒤 부름. 마지막 로그인일시·접속 기록만 남기고 실패 횟수는 그대로 둔다
	 * (다른 사람이 틀린 횟수가 지워지지 않게). 잠긴 계정은 자동 로그인도 막음.
	 * 정지·퇴사했거나 잠겼으면 null.
	 */
	@Transactional
	public Current resume(String adminId, String ip, String userAgent) {
		AdminLogin login = mapper.lockLogin(adminId);
		Current c = login == null || login.getLockedAt() != null ? null : current(adminId);
		if (c == null) {
			return null;
		}
		login.setLastLoginAt(now());
		login.setUpdatedBy("SYSTEM");
		mapper.updateLogin(login);
		log(adminId, "LOGIN", null, null, "자동 로그인", ip, userAgent);
		return c;
	}

	/** 새 비밀번호 규칙에 맞는지 (지금 것과 같으면 안 됨) */
	private void setPassword(AdminUser user, String password) {
		String problem = MemberRules.passwordProblem(password, user.getAdminId());
		if (problem == null && password.startsWith(TEMP_PREFIX)) {
			problem = "비밀번호는 " + TEMP_PREFIX + "로 시작할 수 없습니다.";
		}
		if (problem == null && passwordEncoder.matches(password, user.getPasswordHash())) {
			problem = "현재 비밀번호와 다르게 설정해 주십시오.";
		}
		if (problem != null) {
			throw new AdminException(problem);
		}
		user.setPasswordHash(passwordEncoder.encode(password));
		user.setPasswordChangedAt(now());
	}

	/** 로그인한 운영자가 비밀번호 바꾸기: 다른 자동 로그인 기기는 끊음. @param keepNo 지금 쓰는 기기 번호 (없으면 null) */
	@Transactional
	public Current changePassword(AdminPrincipal me, String current, String password, String confirm, Integer keepNo) {
		if (practice.is(me.adminId())) {
			throw new AdminException(PracticeAccount.BLOCKED);
		}
		mapper.lockLogin(me.adminId());
		AdminUser user = mapper.findUser(me.adminId());
		if (current == null || user.getPasswordHash() == null || !passwordEncoder.matches(current, user.getPasswordHash())) {
			throw new AdminException("현재 비밀번호가 일치하지 않습니다.");
		}
		if (password == null || !password.equals(confirm)) {
			throw new AdminException("새 비밀번호와 확인 입력값이 일치하지 않습니다.");
		}
		setPassword(user, password);
		user.setUpdatedBy(me.actor());
		mapper.updateUser(user);
		device.revokeAll(Desk.ADMIN, me.adminId(), keepNo, me.actor());
		return toCurrent(user);
	}

	/** 요청마다 다시 읽는 계정: 퇴사·이용 정지면 null */
	@Transactional(readOnly = true)
	public Current current(String adminId) {
		AdminUser user = mapper.findUser(adminId);
		return user == null || !"ACTIVE".equals(user.getStatus()) 
				|| user.getOtpSecretEnc() == null && !practice.skipsOtp(user.getAdminId(), user.getRoleCode()) ? null : toCurrent(user);
	}

	private Current toCurrent(AdminUser u) {
		return new Current(new AdminPrincipal(u.getAdminId(), u.getAdminName(), u.getRoleCode(), mapper.findRole(u.getRoleCode()).getRoleName(),
				new LinkedHashSet<>(mapper.findPermissions(u.getRoleCode()))), stamp(u.getPasswordHash() + u.getOtpSecretEnc()),
				!practice.is(u.getAdminId()) && u.getPasswordChangedAt().isBefore(now().minusDays(PASSWORD_DAYS)));
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock).withNano(0);
	}

	private static String stamp(String s) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	/**
	 * 개인정보를 처리한 접속 기록 (VIEW·UNMASK·DOWNLOAD·UPDATE). 처리와 같은 트랜잭션에서 불러 처리가 취소되면 기록도 없음.
	 *
	 * @param detail 무엇을 왜 했는지 (개인정보 값은 적지 않음)
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public void logAccess(AdminPrincipal me, String type, String memberId, String orderNo, String detail) {
		mapper.lockLogin(me.adminId());
		var web = RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes a ? a.getRequest() : null;
		log(me.adminId(), type, memberId, orderNo, detail, web == null ? null : web.getRemoteAddr(),
				web == null ? null : web.getHeader("User-Agent"));
	}

	private void log(String adminId, String type, String memberId, String orderNo, String detail, String ip, String userAgent) {
		AdminAccessLog l = new AdminAccessLog();
		l.setAdminId(adminId);
		l.setAccessType(type);
		l.setMemberId(memberId);
		l.setOrderNo(orderNo);
		l.setAccessDetail(detail == null || detail.length() <= 500 ? detail : detail.substring(0, 500));
		l.setIpAddress(ip == null || ip.isBlank() ? "0.0.0.0" : ip);
		l.setUserAgent(userAgent == null || userAgent.length() <= 500 ? userAgent : userAgent.substring(0, 500));
		l.setCreatedBy("A:" + adminId);
		mapper.insertAccessLog(l);
	}
}
