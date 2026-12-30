package com.fashionmall.admin.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import com.fashionmall.admin.domain.AdminLogin;
import com.fashionmall.admin.domain.AdminRole;
import com.fashionmall.admin.domain.AdminRoleHistory;
import com.fashionmall.admin.domain.AdminUser;
import com.fashionmall.admin.mapper.AdminMapper;
import com.fashionmall.admin.mapper.AdminSellerMapper;
import com.fashionmall.brand.domain.BrandUser;
import com.fashionmall.brand.domain.BrandUserLogin;
import com.fashionmall.brand.mapper.PartnerMapper;
import com.fashionmall.common.crypto.PersonalDataCrypto;
import com.fashionmall.common.security.DeviceLogin;
import com.fashionmall.common.security.DeviceLogin.Desk;
import com.fashionmall.common.practice.PracticeAccount;
import com.fashionmall.member.domain.MemberAccount;
import com.fashionmall.member.dto.JoinRequest;
import com.fashionmall.member.dto.VerifiedEmail;
import com.fashionmall.member.dto.VerifiedIdentity;
import com.fashionmall.member.mapper.MemberInfoMapper;
import com.fashionmall.member.mapper.MemberRecoveryMapper;
import com.fashionmall.member.service.MemberJoinService;
import com.fashionmall.member.service.MemberRules;

/**
 * 서버가 켜질 때 실습용 공용 계정({@link PracticeAccount})을 회원·브랜드 관리자·운영자에 준비한다.
 * 없으면 만들고, 있으면 비밀번호를 설정과 맞추고 로그인 잠금을 푼다. 같은 아이디를 다른 사람이 쓰고 있으면 건드리지 않는다.
 */
@Component
public class PracticeAccountSetup {

	private static final Logger log = LoggerFactory.getLogger(PracticeAccountSetup.class);
	private static final String NAME = "실습계정";
	private static final String PHONE = "01000000000";
	private static final String ACTOR = "SYSTEM";

	private final PracticeAccount practice;
	private final MemberJoinService joinService;
	private final MemberInfoMapper memberMapper;
	private final MemberRecoveryMapper recoveryMapper;
	private final PartnerMapper partnerMapper;
	private final AdminSellerMapper sellerMapper;
	private final AdminMapper adminMapper;
	private final PasswordEncoder passwordEncoder;
	private final PersonalDataCrypto crypto;
	private final TransactionTemplate tx;
	private final Clock clock;

	private final DeviceLogin device;

	public PracticeAccountSetup(PracticeAccount practice, MemberJoinService joinService, MemberInfoMapper memberMapper,
			MemberRecoveryMapper recoveryMapper, PartnerMapper partnerMapper, AdminSellerMapper sellerMapper, AdminMapper adminMapper,
			PasswordEncoder passwordEncoder, PersonalDataCrypto crypto, TransactionTemplate tx, Clock clock, DeviceLogin device) {
		this.device = device;
		this.practice = practice;
		this.joinService = joinService;
		this.memberMapper = memberMapper;
		this.recoveryMapper = recoveryMapper;
		this.partnerMapper = partnerMapper;
		this.sellerMapper = sellerMapper;
		this.adminMapper = adminMapper;
		this.passwordEncoder = passwordEncoder;
		this.crypto = crypto;
		this.tx = tx;
		this.clock = clock;
	}

	/** 준비하지 못해도 쇼핑몰은 켜져야 하므로 로그만 남김 */
	@EventListener(ApplicationReadyEvent.class)
	public void onReady() {
		if (!practice.enabled()) {
			return;
		}
		try {
			tx.executeWithoutResult(s -> prepare());
			log.info("실습용 계정 준비: {}", practice.id());
		} catch (RuntimeException e) {
			log.warn("실습용 계정을 준비하지 못했습니다: {}", e.getMessage());
		}
	}

	void prepare() {
		String problem = MemberRules.MEMBER_ID.matcher(practice.id()).matches() ? MemberRules.passwordProblem(practice.password(), practice.id())
				: "아이디는 영문 소문자로 시작하는 영문 소문자·숫자 4~20자여야 합니다.";
		if (problem != null) {
			throw new IllegalStateException(problem);
		}
		member();
		partner();
		admin();
	}

	private void member() {
		String id = practice.id();
		String ci = "PRACTICE-" + id;
		MemberAccount a = memberMapper.lockAccount(id);
		LocalDateTime now = now();
		if (a == null) {
			String email = id + "@hmall.example";
			joinService.join(new JoinRequest(new VerifiedIdentity(NAME, PHONE, LocalDate.of(1995, 1, 1), "F", ci, now), id, practice.password(),
					email, new VerifiedEmail(email, now), NAME, "PC_WEB", Set.of("SERVICE", "PRIVACY", "AGE_14"), false, false, false, false,
					List.of(), "127.0.0.1"));
			return;
		}
		if (!crypto.hmac(ci).equals(a.getCiHash())) {
			throw new IllegalStateException("다른 회원이 쓰는 아이디입니다.");
		}
		if (!passwordEncoder.matches(practice.password(), a.getPasswordHash())) {
			memberMapper.updatePassword(id, passwordEncoder.encode(practice.password()));
		}
		recoveryMapper.clearLoginLock(id);
	}

	private void partner() {
		String id = practice.id();
		BrandUser u = partnerMapper.findUser(id);
		if (u == null) {
			u = new BrandUser();
			u.setBrandUserId(id);
			u.setSellerId(practice.sellerId());
			u.setPasswordHash(passwordEncoder.encode(practice.password()));
			u.setBrandUserName(NAME);
			u.setEmail(id + ".partner@hmall.example");
			u.setBrandUserPhoneEnc(crypto.encrypt(PHONE));
			u.setBrandUserPhoneHash(crypto.hmac(PHONE));
			u.setRoleType("MASTER");
			u.setPasswordChangedAt(now());
			u.setCreatedBy(ACTOR);
			u.setUpdatedBy(ACTOR);
			sellerMapper.insertUser(u);
			sellerMapper.insertUserLogin(id, ACTOR);
			return;
		}
		if (!ACTOR.equals(u.getCreatedBy()) || "RETIRED".equals(u.getStatus())) {
			throw new IllegalStateException("이미 다른 브랜드 관리자가 쓰거나 퇴사한 아이디입니다.");
		}
		if (!passwordEncoder.matches(practice.password(), u.getPasswordHash())) {
			partnerMapper.updatePassword(id, passwordEncoder.encode(practice.password()), now(), ACTOR);
			device.revokeAll(Desk.PARTNER, id, null, ACTOR);
		}
		BrandUserLogin login = partnerMapper.lockLogin(id);
		login.setLoginFailCount(0);
		login.setLockedUntil(null);
		login.setUpdatedBy(ACTOR);
		partnerMapper.updateLogin(login);
	}

	/** 예전 기초 데이터로 만든 DB(다른 PC)에는 실습 역할이 없으므로 기초 데이터와 같은 값으로 넣음 */
	private void role() {
		if (adminMapper.findRole(PracticeAccount.ROLE) != null) {
			return;
		}
		AdminRole r = new AdminRole();
		r.setRoleCode(PracticeAccount.ROLE);
		r.setRoleName("실습");
		r.setDescription("실습용 공용 계정: 계정 관리·개인정보 가림 해제를 뺀 모든 업무");
		r.setSortOrder(6);
		r.setCreatedBy(ACTOR);
		r.setUpdatedBy(ACTOR);
		adminMapper.insertRole(r);
		for (String p : List.of("MEMBER_VIEW", "MEMBER_MANAGE", "ORDER_MANAGE", "PRODUCT_INSPECT", "SELLER_MANAGE", "SETTLEMENT_MANAGE",
				"REVIEW_HIDE", "BENEFIT_MANAGE")) {
			adminMapper.insertPermission(PracticeAccount.ROLE, p, ACTOR);
		}
	}

	private void admin() {
		role();
		String id = practice.id();
		AdminUser u = adminMapper.findUser(id);
		if (u == null) {
			u = new AdminUser();
			u.setAdminId(id);
			u.setPasswordHash(passwordEncoder.encode(practice.password()));
			u.setAdminName(NAME);
			u.setEmail(id + ".admin@hmall.example");
			u.setRoleCode(PracticeAccount.ROLE);
			u.setStatus("ACTIVE");
			u.setPasswordChangedAt(now());
			u.setCreatedBy(ACTOR);
			u.setUpdatedBy(ACTOR);
			adminMapper.insertUser(u);
			adminMapper.insertLogin(id, ACTOR);
			AdminRoleHistory h = new AdminRoleHistory();
			h.setAdminId(id);
			h.setActionType("GRANT");
			h.setRoleCode(PracticeAccount.ROLE);
			h.setReason("실습용 공용 계정");
			h.setCreatedBy(ACTOR);
			adminMapper.insertHistory(h);
			return;
		}
		if (!PracticeAccount.ROLE.equals(u.getRoleCode()) || "RETIRED".equals(u.getStatus())) {
			throw new IllegalStateException("이미 다른 역할로 쓰거나 퇴사한 운영자 아이디입니다.");
		}
		if (!passwordEncoder.matches(practice.password(), u.getPasswordHash())) {
			u.setPasswordHash(passwordEncoder.encode(practice.password()));
			u.setPasswordChangedAt(now());
			u.setUpdatedBy(ACTOR);
			adminMapper.updateUser(u);
			device.revokeAll(Desk.ADMIN, id, null, ACTOR);
		}
		AdminLogin login = adminMapper.lockLogin(id);
		login.setLoginFailCount(0);
		login.setLockedAt(null);
		login.setUpdatedBy(ACTOR);
		adminMapper.updateLogin(login);
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock).withNano(0);
	}
}
