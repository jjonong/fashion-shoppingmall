package com.fashionmall.brand.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.fashionmall.brand.domain.BrandUser;
import com.fashionmall.brand.domain.BrandUserAccessLog;
import com.fashionmall.brand.domain.BrandUserLogin;
import com.fashionmall.brand.mapper.PartnerMapper;
import com.fashionmall.brand.web.PartnerUser;
import com.fashionmall.common.practice.PracticeAccount;
import com.fashionmall.common.security.DecoyPassword;
import com.fashionmall.common.security.DeviceLogin;
import com.fashionmall.common.security.DeviceLogin.Desk;
import com.fashionmall.common.security.TempPassword;
import com.fashionmall.member.service.MemberRules;

/**
 * 브랜드 관리자 로그인 (고객 로그인과 계정·세션이 따로).
 * <ol>
 * <li>아이디·비밀번호: 없는 아이디·퇴사 계정은 기록 없이 실패(틀린 비밀번호와 같은 문장), 로그인 상태 행을 잠그고 잠금 해제일시 확인,
 * 틀리면 연속 실패 +1·접속 기록 LOGIN_FAIL, 5번째면 30분 잠금(횟수는 0으로), 이용 정지는 비밀번호가 맞을 때만 알려 줌</li>
 * <li>비밀번호가 맞으면 연속 실패를 끊고 2차 인증(휴대폰 인증번호, 연습용은 화면에 보여 줌)으로. 인증번호는 화면(API) 쪽 세션에</li>
 * <li>인증번호가 맞으면 {@link #complete}: 마지막 로그인일시·접속 기록 LOGIN, 맡은 브랜드를 정해 세션 값</li>
 * </ol>
 * 실패도 실패 횟수·접속 기록을 남겨야 해서 예외 대신 결과를 돌려주고 트랜잭션은 커밋한다.
 */
@Service
public class PartnerLoginService {

	public static final int FAIL_LIMIT = 5;
	public static final int LOCK_MINUTES = 30;

	public enum Result {
		/** 비밀번호가 맞음 → 2차 인증 */
		PASSWORD_OK, NOT_FOUND, WRONG_PASSWORD, LOCKED, SUSPENDED
	}

	/**
	 * @param remaining 잠기기까지 남은 횟수 (틀린 비밀번호)
	 * @param lockedUntil 잠금 해제일시 (잠김)
	 */
	public record LoginResult(Result result, int remaining, LocalDateTime lockedUntil) {
	}

	private final PartnerMapper mapper;
	private final PasswordEncoder passwordEncoder;
	private final DecoyPassword decoy;
	private final Clock clock;

	private final PracticeAccount practice;
	private final DeviceLogin device;

	public PartnerLoginService(PartnerMapper mapper, PasswordEncoder passwordEncoder, DecoyPassword decoy, Clock clock, PracticeAccount practice,
			DeviceLogin device) {
		this.device = device;
		this.practice = practice;
		this.mapper = mapper;
		this.passwordEncoder = passwordEncoder;
		this.decoy = decoy;
		this.clock = clock;
	}

	@Transactional
	public LoginResult checkPassword(String brandUserId, String password, String ip, String userAgent) {
		String id = brandUserId == null ? "" : brandUserId.strip().toLowerCase();
		BrandUser user = id.isEmpty() ? null : mapper.findUser(id);
		if (user == null || "RETIRED".equals(user.getStatus())) {
			decoy.compare(password);
			return new LoginResult(Result.NOT_FOUND, 0, null);
		}
		BrandUserLogin login = mapper.lockLogin(id);
		if (login == null) {
			throw new IllegalStateException("브랜드 관리자 로그인 상태 행이 없음: " + id);
		}
		LocalDateTime now = LocalDateTime.now(clock).withNano(0);
		if (login.getLockedUntil() != null && login.getLockedUntil().isAfter(now)) {
			log(id, "LOGIN_FAIL", null, "잠긴 계정 로그인 시도", ip, userAgent);
			return new LoginResult(Result.LOCKED, 0, login.getLockedUntil());
		}
		if (password == null || user.getPasswordHash() == null || !passwordEncoder.matches(password, user.getPasswordHash())) {
			int fails = login.getLoginFailCount() + 1;
			boolean lockNow = fails >= FAIL_LIMIT;
			login.setLoginFailCount(lockNow ? 0 : fails);
			login.setLockedUntil(lockNow ? now.plusMinutes(LOCK_MINUTES) : null);
			login.setUpdatedBy("B:" + id);
			mapper.updateLogin(login);
			log(id, "LOGIN_FAIL", null, lockNow ? "비밀번호 " + FAIL_LIMIT + "회 틀림, 30분 잠금" : "비밀번호 틀림", ip, userAgent);
			return lockNow ? new LoginResult(Result.LOCKED, 0, login.getLockedUntil())
					: new LoginResult(Result.WRONG_PASSWORD, FAIL_LIMIT - fails, null);
		}
		login.setLoginFailCount(0);
		login.setLockedUntil(null);
		login.setUpdatedBy("B:" + id);
		mapper.updateLogin(login);
		if ("SUSPENDED".equals(user.getStatus())) {
			log(id, "LOGIN_FAIL", null, "이용 정지 계정", ip, userAgent);
			return new LoginResult(Result.SUSPENDED, 0, null);
		}
		return new LoginResult(Result.PASSWORD_OK, 0, null);
	}

	/** 2차 인증을 여러 번 틀려 처음부터 다시: 접속 기록 LOGIN_FAIL */
	@Transactional
	public void codeFailed(String brandUserId, String ip, String userAgent) {
		mapper.lockLogin(brandUserId);
		log(brandUserId, "LOGIN_FAIL", null, "휴대폰 인증번호 " + FAIL_LIMIT + "회 틀림", ip, userAgent);
	}

	/** 임시 비밀번호 로그인: 새 비밀번호를 저장하고 로그인까지. 그 사이 다시 초기화·정지되었으면(확인값이 다르면) null */
	@Transactional
	public Current completeWithPassword(String brandUserId, String stamp, String password, String confirm, String ip, String userAgent) {
		mapper.lockLogin(brandUserId);
		Current now = current(brandUserId);
		if (now == null || !now.stamp().equals(stamp)) {
			return null;
		}
		setPassword(brandUserId, password, confirm, null);
		return complete(brandUserId, ip, userAgent);
	}

	/** 로그인한 브랜드 관리자가 비밀번호 바꾸기. @param keepNo 지금 쓰는 자동 로그인 기기 번호 (없으면 null) */
	@Transactional
	public Current changePassword(PartnerUser me, String current, String password, String confirm, Integer keepNo) {
		if (practice.is(me.brandUserId())) {
			throw new PartnerException(PracticeAccount.BLOCKED);
		}
		mapper.lockLogin(me.brandUserId());
		if (current == null || !passwordEncoder.matches(current, mapper.findUser(me.brandUserId()).getPasswordHash())) {
			throw new PartnerException("현재 비밀번호가 일치하지 않습니다.");
		}
		setPassword(me.brandUserId(), password, confirm, keepNo);
		return current(me.brandUserId());
	}

	/** 새 비밀번호 저장 + 다른 자동 로그인 기기 끊기 */
	private void setPassword(String brandUserId, String password, String confirm, Integer keepNo) {
		String problem = password == null || !password.equals(confirm) ? "새 비밀번호와 확인 입력값이 일치하지 않습니다." : MemberRules.passwordProblem(password, brandUserId);
		if (problem == null && TempPassword.isTemp(password)) {
			problem = "비밀번호는 " + TempPassword.PREFIX + "로 시작할 수 없습니다.";
		}
		if (problem == null && passwordEncoder.matches(password, mapper.findUser(brandUserId).getPasswordHash())) {
			problem = "현재 비밀번호와 다르게 설정해 주십시오.";
		}
		if (problem != null) {
			throw new PartnerException(problem);
		}
		mapper.updatePassword(brandUserId, passwordEncoder.encode(password), LocalDateTime.now(clock).withNano(0), "B:" + brandUserId);
		device.revokeAll(Desk.PARTNER, brandUserId, keepNo, "B:" + brandUserId);
	}

	/** 2차 인증까지 끝남: 마지막 로그인일시·접속 기록 LOGIN, 세션에 둘 값 (그 사이 퇴사·정지되었으면 null) */
	@Transactional
	public Current complete(String brandUserId, String ip, String userAgent) {
		BrandUser user = mapper.findUser(brandUserId);
		if (user == null || !"ACTIVE".equals(user.getStatus())) {
			return null;
		}
		BrandUserLogin login = mapper.lockLogin(brandUserId);
		login.setLastLoginAt(LocalDateTime.now(clock).withNano(0));
		login.setUpdatedBy("B:" + brandUserId);
		mapper.updateLogin(login);
		log(brandUserId, "LOGIN", null, null, ip, userAgent);
		return toCurrent(user);
	}

	/** 자동 로그인: 쿠키의 기기를 확인한 뒤 부름. 마지막 로그인일시·접속 기록만 남김 (정지·퇴사했으면 null) */
	@Transactional
	public Current resume(String brandUserId, String ip, String userAgent) {
		BrandUserLogin login = mapper.lockLogin(brandUserId);
		Current c = login == null ? null : current(brandUserId);
		if (c == null) {
			return null;
		}
		login.setLastLoginAt(LocalDateTime.now(clock).withNano(0));
		login.setUpdatedBy("B:" + brandUserId);
		mapper.updateLogin(login);
		log(brandUserId, "LOGIN", null, "자동 로그인", ip, userAgent);
		return c;
	}

	/**
	 * 지금 쓸 수 있는 관리자
	 *
	 * @param stamp 로그인 세션 확인값 (비밀번호가 바뀌면 달라짐)
	 */
	public record Current(PartnerUser user, String stamp) {
	}

	/** 같은 입점사의 담당자 1명 */
	public record Staff(String brandUserId, String name) {
	}

	/** 대표 관리자가 기기를 볼 수 있는 담당자 (퇴사 제외). 담당자에게는 빈 목록 */
	@Transactional(readOnly = true)
	public List<Staff> staff(PartnerUser me) {
		return me.master() ? mapper.findStaff(me.sellerId()) : List.of();
	}

	/** 요청마다 다시 읽는 계정: 퇴사·이용 정지면 null */
	@Transactional(readOnly = true)
	public Current current(String brandUserId) {
		BrandUser user = mapper.findUser(brandUserId);
		return user == null || !"ACTIVE".equals(user.getStatus()) || user.getPasswordHash() == null ? null : toCurrent(user);
	}

	private Current toCurrent(BrandUser user) {
		boolean master = "MASTER".equals(user.getRoleType());
		return new Current(new PartnerUser(user.getBrandUserId(), user.getBrandUserName(), user.getRoleType(), user.getSellerId(),
				mapper.findSellerName(user.getSellerId()), mapper.findBrands(user.getSellerId(), master ? null : user.getBrandUserId())),
				stamp(user.getPasswordHash()));
	}

	private static String stamp(String passwordHash) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(passwordHash.getBytes(StandardCharsets.UTF_8)));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	/**
	 * 고객 주문·정산을 처리한 접속 기록 UPDATE. 처리와 같은 트랜잭션에서 불러 처리가 취소되면 기록도 없음.
	 *
	 * @param orderNo 처리한 정보주체의 주문 번호 (정산처럼 주문이 없으면 null)
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public void logUpdate(OrderHandler handler, String orderNo, String detail) {
		if (!(handler instanceof PartnerUser user)) {
			return; // 운영자는 운영자 접속 기록에 (AdminOrderService)
		}
		mapper.lockLogin(user.brandUserId());
		var web = RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes a ? a.getRequest() : null;
		log(user.brandUserId(), "UPDATE", orderNo, detail, web == null ? null : web.getRemoteAddr(), web == null ? null : web.getHeader("User-Agent"));
	}

	/** 접속 기록 1행 (로그인 상태 행을 잠근 트랜잭션 안에서) */
	void log(String brandUserId, String type, String orderNo, String detail, String ip, String userAgent) {
		BrandUserAccessLog l = new BrandUserAccessLog();
		l.setBrandUserId(brandUserId);
		l.setAccessType(type);
		l.setOrderNo(orderNo);
		l.setAccessDetail(detail);
		l.setIpAddress(ip == null || ip.isBlank() ? "0.0.0.0" : ip);
		l.setUserAgent(userAgent == null ? null : userAgent.length() > 500 ? userAgent.substring(0, 500) : userAgent);
		l.setCreatedBy("B:" + brandUserId);
		mapper.insertAccessLog(l);
	}
}
