package com.fashionmall.admin.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.admin.domain.AdminLogin;
import com.fashionmall.admin.domain.AdminRole;
import com.fashionmall.admin.domain.AdminRoleHistory;
import com.fashionmall.admin.domain.AdminUser;
import com.fashionmall.admin.dto.AdminView;
import com.fashionmall.admin.mapper.AdminMapper;
import com.fashionmall.admin.web.AdminPrincipal;
import com.fashionmall.common.security.DeviceLogin;
import com.fashionmall.common.security.DeviceLogin.Desk;
import com.fashionmall.common.security.TempPassword;

/**
 * 운영자 계정·역할 권한 관리 (최고관리자). 권한이 바뀔 때마다 운영자 권한 이력 1행.
 * <ul>
 * <li>자기 계정의 역할·상태·초기화는 변경할 수 없음 → 처리하는 최고관리자가 남아 활동 중인 최고관리자가 늘 1명 이상</li>
 * <li>운영자 계정 관리 권한은 최고관리자만 (다른 역할에 주면 스스로 최고관리자가 될 수 있음), 최고관리자의 권한은 뺄 수 없음</li>
 * </ul>
 */
@Service
public class AdminAccountService {

	static final String SUPER = "SUPER";
	static final String ADMIN_MANAGE = "ADMIN_MANAGE";
	static final Map<String, String> PERMISSIONS = new LinkedHashMap<>();
	static {
		PERMISSIONS.put("MEMBER_VIEW", "회원 조회");
		PERMISSIONS.put("MEMBER_MANAGE", "회원 정지·등급 조정");
		PERMISSIONS.put("PERSONAL_UNMASK", "개인정보 가림 해제");
		PERMISSIONS.put("PERSONAL_DOWNLOAD", "개인정보 다운로드");
		PERMISSIONS.put("ORDER_MANAGE", "주문·취소·반품 처리");
		PERMISSIONS.put("PRODUCT_INSPECT", "상품 검수");
		PERMISSIONS.put("SELLER_MANAGE", "입점사·브랜드 관리");
		PERMISSIONS.put("SETTLEMENT_MANAGE", "정산 조정·지급");
		PERMISSIONS.put("REVIEW_HIDE", "리뷰·문의 숨김");
		PERMISSIONS.put("BENEFIT_MANAGE", "쿠폰·포인트 지급");
		PERMISSIONS.put(ADMIN_MANAGE, "운영자 계정 관리");
	}
	private static final Set<String> LOG_TYPES = Set.of("LOGIN", "LOGIN_FAIL", "VIEW", "UNMASK", "DOWNLOAD", "UPDATE");
	private static final int LOG_PAGE = 30;

	private final AdminMapper mapper;
	private final AdminLoginService loginService;
	private final DeviceLogin device;
	private final PasswordEncoder passwordEncoder;
	private final Clock clock;

	public AdminAccountService(AdminMapper mapper, AdminLoginService loginService, PasswordEncoder passwordEncoder, DeviceLogin device, Clock clock) {
		this.device = device;
		this.mapper = mapper;
		this.loginService = loginService;
		this.passwordEncoder = passwordEncoder;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public AdminView.AccountPage accounts() {
		List<AdminView.Role> roles = mapper.findRoles().stream().map(r -> new AdminView.Role(r.getRoleCode(), r.getRoleName(), r.getDescription(),
				mapper.findActiveIds(r.getRoleCode()).size(), mapper.findPermissions(r.getRoleCode()))).toList();
		return new AdminView.AccountPage(mapper.findAccounts(), mapper.findHistories(50), roles,
				PERMISSIONS.entrySet().stream().map(e -> new AdminView.Permission(e.getKey(), e.getValue())).toList());
	}

	@Transactional(readOnly = true)
	public AdminView.LogPage logs(String adminId, String type, int page) {
		String id = adminId == null || adminId.isBlank() ? null : adminId.strip();
		String t = type != null && LOG_TYPES.contains(type) ? type : null;
		int total = mapper.countLogs(id, t);
		int pages = Math.max(1, (total + LOG_PAGE - 1) / LOG_PAGE);
		int p = Math.min(Math.max(page, 1), pages);
		return new AdminView.LogPage(mapper.findLogs(id, t, LOG_PAGE, (p - 1) * LOG_PAGE), total, p, pages);
	}

	@Transactional
	public AdminView.Issued create(AdminPrincipal me, String adminId, String name, String email, String roleCode, String reason) {
		lock(me);
		String id = AdminLoginService.normalize(adminId);
		if (!id.matches("[a-z][a-z0-9_]{3,19}")) {
			throw new AdminException("아이디는 영문 소문자로 시작하는 영문 소문자·숫자·밑줄 4~20자로 입력해 주십시오.");
		}
		String temp = TempPassword.create();
		AdminUser u = new AdminUser();
		u.setAdminId(id);
		u.setAdminName(text(name, 50, "이름"));
		u.setEmail(email(email));
		u.setRoleCode(role(roleCode).getRoleCode());
		u.setStatus("ACTIVE");
		u.setPasswordHash(passwordEncoder.encode(temp));
		u.setPasswordChangedAt(now());
		u.setCreatedBy(me.actor());
		u.setUpdatedBy(me.actor());
		String why = text(reason, 200, "발급 사유");
		try {
			mapper.insertUser(u);
		} catch (DuplicateKeyException e) {
			throw new AdminException(String.valueOf(e.getMessage()).contains("uk_admin_user_email") ? "이미 사용 중인 이메일입니다."
					: "현재 사용 중이거나 이전에 사용한 아이디입니다.");
		}
		mapper.insertLogin(id, me.actor());
		history(me, id, "GRANT", null, u.getRoleCode(), why);
		return new AdminView.Issued(id, temp, "계정을 발급했습니다.");
	}

	@Transactional
	public void edit(AdminPrincipal me, String adminId, String name, String email) {
		lock(me);
		AdminUser u = active(adminId);
		u.setAdminName(text(name, 50, "이름"));
		u.setEmail(email(email));
		u.setUpdatedBy(me.actor());
		try {
			mapper.updateUser(u);
		} catch (DuplicateKeyException e) {
			throw new AdminException("이미 사용 중인 이메일입니다.");
		}
	}

	@Transactional
	public void changeRole(AdminPrincipal me, String adminId, String roleCode, String reason) {
		lock(me);
		AdminUser u = other(me, adminId);
		if (!"ACTIVE".equals(u.getStatus())) {
			throw new AdminException("사용 중인 계정만 역할을 변경할 수 있습니다.");
		}
		String next = role(roleCode).getRoleCode();
		String prev = u.getRoleCode();
		if (next.equals(prev)) {
			throw new AdminException("현재 역할과 동일합니다.");
		}
		String why = text(reason, 200, "변경 사유");
		u.setRoleCode(next);
		u.setUpdatedBy(me.actor());
		mapper.updateUser(u);
		history(me, u.getAdminId(), "CHANGE", prev, next, why);
	}

	/** 이용 정지·정지 해제·퇴사. 퇴사하면 비밀번호·OTP 비밀키를 비우고 되돌릴 수 없음 */
	@Transactional
	public void changeStatus(AdminPrincipal me, String adminId, String status, String reason) {
		lock(me);
		AdminUser u = other(me, adminId);
		String prev = u.getStatus();
		if (status == null || !Set.of("ACTIVE", "SUSPENDED", "RETIRED").contains(status) || status.equals(prev)) {
			throw new AdminException("변경할 상태를 선택해 주십시오.");
		}
		String why = text(reason, 200, "변경 사유");
		u.setStatus(status);
		if ("RETIRED".equals(status)) {
			u.setRetiredAt(now());
			u.setPasswordHash(null);
			u.setOtpSecretEnc(null);
		}
		u.setUpdatedBy(me.actor());
		mapper.updateUser(u);
		if ("ACTIVE".equals(status)) {
			history(me, u.getAdminId(), "GRANT", null, u.getRoleCode(), why);
			return;
		}
		device.revokeAll(Desk.ADMIN, u.getAdminId(), null, me.actor());
		if ("ACTIVE".equals(prev)) { // 정지 중 퇴사는 이미 말소되어 있음
			history(me, u.getAdminId(), "REVOKE", u.getRoleCode(), null, why);
		}
	}

	@Transactional
	public void unlock(AdminPrincipal me, String adminId) {
		lock(me);
		AdminUser u = other(me, adminId);
		AdminLogin login = mapper.lockLogin(u.getAdminId());
		login.setLoginFailCount(0);
		login.setLockedAt(null);
		login.setUpdatedBy(me.actor());
		mapper.updateLogin(login);
	}

	/** 비밀번호를 잊었거나 휴대폰을 잃어버렸을 때: 임시 비밀번호 발급 + OTP 다시 등록 + 잠금 풀기, 로그인해 있던 세션은 끊김 */
	@Transactional
	public AdminView.Issued reset(AdminPrincipal me, String adminId) {
		unlock(me, adminId);
		AdminUser u = other(me, adminId);
		String temp = TempPassword.create();
		u.setPasswordHash(passwordEncoder.encode(temp));
		u.setPasswordChangedAt(now());
		u.setOtpSecretEnc(null);
		u.setUpdatedBy(me.actor());
		mapper.updateUser(u);
		device.revokeAll(Desk.ADMIN, u.getAdminId(), null, me.actor());
		return new AdminView.Issued(u.getAdminId(), temp, "로그인 정보를 초기화했습니다.");
	}

	/** 다른 운영자의 자동 로그인 기기 (접속 IP 마지막 칸은 가림) */
	@Transactional(readOnly = true)
	public List<DeviceLogin.Row> devices(String adminId) {
		return DeviceLogin.masked(device.list(Desk.ADMIN, active(adminId).getAdminId(), null));
	}

	@Transactional
	public void revokeDevice(AdminPrincipal me, String adminId, int sessionNo) {
		lock(me);
		device.revoke(Desk.ADMIN, active(adminId).getAdminId(), sessionNo, me.actor());
	}

	/** 역할의 권한 바꾸기: 그 역할의 활동 중인 운영자마다 권한 이력 1행 */
	@Transactional
	public void changePermissions(AdminPrincipal me, String roleCode, Collection<String> permissions, String reason) {
		lock(me);
		AdminRole role = role(roleCode);
		if (SUPER.equals(role.getRoleCode())) {
			throw new AdminException("최고관리자의 권한은 변경할 수 없습니다.");
		}
		Set<String> next = new LinkedHashSet<>(permissions == null ? List.of() : permissions);
		if (!PERMISSIONS.keySet().containsAll(next)) {
			throw new AdminException("없는 권한입니다.");
		}
		if (next.contains(ADMIN_MANAGE)) {
			throw new AdminException("운영자 계정 관리는 최고관리자만 할 수 있습니다.");
		}
		Set<String> prev = Set.copyOf(mapper.findPermissions(role.getRoleCode()));
		List<String> changes = new ArrayList<>();
		for (Map.Entry<String, String> e : PERMISSIONS.entrySet()) {
			if (next.contains(e.getKey()) && !prev.contains(e.getKey())) {
				mapper.insertPermission(role.getRoleCode(), e.getKey(), me.actor());
				changes.add("+" + e.getValue());
			} else if (!next.contains(e.getKey()) && prev.contains(e.getKey())) {
				mapper.deletePermission(role.getRoleCode(), e.getKey());
				changes.add("−" + e.getValue());
			}
		}
		if (changes.isEmpty()) {
			throw new AdminException("바뀐 권한이 없습니다.");
		}
		String why = text(reason, 60, "변경 사유");
		String detail = String.join(", ", changes);
		String line = "역할 권한 변경: " + detail;
		String tail = " / " + why;
		String history = (line.length() + tail.length() > 200 ? line.substring(0, 200 - tail.length()) : line) + tail;
		for (String id : mapper.findActiveIds(role.getRoleCode())) {
			history(me, id, "CHANGE", role.getRoleCode(), role.getRoleCode(), history);
		}
		// 그 역할의 운영자가 없어도 누가 바꿨는지 남도록 처리한 최고관리자의 접속 기록에도
		loginService.logAccess(me, "UPDATE", null, null, role.getRoleName() + " " + line + tail);
	}

	/** 한 번에 하나씩 + 잠근 뒤 처리하는 사람이 아직 최고관리자인지 다시 확인 (두 최고관리자가 동시에 서로를 내리는 경우) */
	private void lock(AdminPrincipal me) {
		mapper.lockAccounts();
		AdminUser now = mapper.findUser(me.adminId());
		if (now == null || !"ACTIVE".equals(now.getStatus()) || !SUPER.equals(now.getRoleCode())) {
			throw new AdminException("최고관리자만 처리할 수 있습니다.");
		}
	}

	private AdminUser active(String adminId) {
		AdminUser u = mapper.findUser(adminId);
		if (u == null) {
			throw new AdminException.NotFound();
		}
		if ("RETIRED".equals(u.getStatus())) {
			throw new AdminException("퇴사한 계정은 변경할 수 없습니다.");
		}
		return u;
	}

	private AdminUser other(AdminPrincipal me, String adminId) {
		AdminUser u = active(adminId);
		if (u.getAdminId().equals(me.adminId())) {
			throw new AdminException("자기 계정은 다른 최고관리자가 처리해야 합니다.");
		}
		return u;
	}

	private AdminRole role(String roleCode) {
		AdminRole r = roleCode == null ? null : mapper.findRole(roleCode);
		if (r == null || !"Y".equals(r.getIsActive())) {
			throw new AdminException("역할을 선택해 주십시오.");
		}
		return r;
	}

	private void history(AdminPrincipal me, String adminId, String action, String prev, String next, String reason) {
		AdminRoleHistory h = new AdminRoleHistory();
		h.setAdminId(adminId);
		h.setActionType(action);
		h.setPrevRoleCode(prev);
		h.setRoleCode(next);
		h.setReason(reason);
		h.setCreatedBy(me.actor());
		mapper.insertHistory(h);
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock).withNano(0);
	}

	static String email(String s) {
		String e = text(s, 100, "이메일");
		if (!e.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) {
			throw new AdminException("이메일을 확인해 주십시오.");
		}
		return e;
	}

	static String text(String s, int max, String label) {
		String t = s == null ? "" : s.strip();
		if (t.isEmpty()) {
			throw new AdminException(label + "을(를) 입력해 주십시오.");
		}
		if (t.length() > max) {
			throw new AdminException(label + "은(는) " + max + "자까지 적을 수 있습니다.");
		}
		return t;
	}
}
