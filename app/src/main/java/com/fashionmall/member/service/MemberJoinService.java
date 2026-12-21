package com.fashionmall.member.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.benefit.domain.MemberPoint;
import com.fashionmall.benefit.mapper.MemberPointMapper;
import com.fashionmall.benefit.service.CouponIssueService;
import com.fashionmall.benefit.service.PointService;
import com.fashionmall.common.crypto.PersonalDataCrypto;
import com.fashionmall.member.domain.MemberAccount;
import com.fashionmall.member.domain.MemberGradeHistory;
import com.fashionmall.member.domain.MemberLogin;
import com.fashionmall.member.domain.MemberNotificationSetting;
import com.fashionmall.member.domain.MemberStatusHistory;
import com.fashionmall.member.domain.MemberStyle;
import com.fashionmall.member.domain.MemberTermsAgreement;
import com.fashionmall.member.domain.Style;
import com.fashionmall.member.domain.Terms;
import com.fashionmall.member.dto.CheckResult;
import com.fashionmall.member.dto.JoinRequest;
import com.fashionmall.member.dto.VerifiedEmail;
import com.fashionmall.member.dto.VerifiedIdentity;
import com.fashionmall.member.mapper.MemberLoginMapper;
import com.fashionmall.member.mapper.MemberMapper;
import com.fashionmall.member.mapper.TermsMapper;

/**
 * 회원가입과 아이디·이메일·닉네임 중복 확인.
 * <p>
 * 가입 한 번에 만드는 행 (한 트랜잭션): 회원 · 회원 로그인 상태 · 회원 상태 이력(ACTIVE, 고객) · 회원 등급 이력(GREEN, 가입) ·
 * 회원 약관 동의(동의한 약관만) · 회원 알림 설정 · 회원 선호 스타일(고른 경우) · 회원 포인트 ·
 * 가입 쿠폰(발급 중인 자동 발급 유형 JOIN 쿠폰) · 가입 축하 포인트(설정 fashionmall.join.welcome-point, 0이면 없음, 이벤트 적립).
 * 이메일은 가입 화면에서 인증번호로 확인한 주소만 받는다(인증 안 된 이메일로 가입한 회원은 없음).
 */
@Service
public class MemberJoinService {

	static final String AGREE_POINT_JOIN = "JOIN";
	static final String TERMS_MARKETING = "MARKETING";

	private final MemberMapper memberMapper;
	private final MemberLoginMapper loginMapper;
	private final TermsMapper termsMapper;
	private final MemberPointMapper pointMapper;
	private final CouponIssueService couponIssueService;
	private final PointService pointService;
	private final int welcomePoint;
	private final PasswordEncoder passwordEncoder;
	private final PersonalDataCrypto crypto;
	private final Clock clock;

	public MemberJoinService(MemberMapper memberMapper, MemberLoginMapper loginMapper, TermsMapper termsMapper,
			MemberPointMapper pointMapper, CouponIssueService couponIssueService, PointService pointService,
			@Value("${fashionmall.join.welcome-point:0}") int welcomePoint, PasswordEncoder passwordEncoder, PersonalDataCrypto crypto,
			Clock clock) {
		this.memberMapper = memberMapper;
		this.loginMapper = loginMapper;
		this.termsMapper = termsMapper;
		this.pointMapper = pointMapper;
		this.couponIssueService = couponIssueService;
		this.pointService = pointService;
		this.welcomePoint = welcomePoint;
		this.passwordEncoder = passwordEncoder;
		this.crypto = crypto;
		this.clock = clock;
	}

	// ---------------------------------------------------------------- 중복 확인

	/** 아이디 중복 확인: 규칙 → 이미 있는 아이디(탈퇴 회원 아이디도 재사용 불가) */
	@Transactional(readOnly = true)
	public CheckResult checkMemberId(String memberId) {
		String id = trim(memberId);
		if (id == null || !MemberRules.MEMBER_ID.matcher(id).matches()) {
			return CheckResult.no("영문 소문자로 시작하는 영문 소문자·숫자 4~20자로 입력해 주세요.");
		}
		if (memberMapper.existsMemberId(id)) {
			return CheckResult.no("이미 사용 중인 아이디입니다.");
		}
		return CheckResult.ok("사용할 수 있는 아이디입니다.");
	}

	/** 이메일 중복 확인: 대소문자를 구분하지 않음(DB 콜레이션) */
	@Transactional(readOnly = true)
	public CheckResult checkEmail(String email) {
		String e = trim(email);
		if (e == null || e.length() > MemberRules.EMAIL_MAX || !MemberRules.EMAIL.matcher(e).matches()) {
			return CheckResult.no("이메일 주소를 확인해 주세요.");
		}
		if (memberMapper.existsEmail(e)) {
			return CheckResult.no("이미 가입된 이메일입니다.");
		}
		return CheckResult.ok("사용할 수 있는 이메일입니다.");
	}

	/** 닉네임 중복 확인: 대소문자를 구분하지 않음, deleted_로 시작할 수 없음 */
	@Transactional(readOnly = true)
	public CheckResult checkNickname(String nickname) {
		String n = trim(nickname);
		if (n == null || !MemberRules.NICKNAME.matcher(n).matches()) {
			return CheckResult.no("2~12자 한글·영문·숫자·_로 입력해 주세요.");
		}
		if (n.toLowerCase().startsWith(MemberRules.WITHDRAWN_NICKNAME_PREFIX)) {
			return CheckResult.no("deleted_로 시작하는 닉네임은 쓸 수 없습니다.");
		}
		if (memberMapper.existsNickname(n)) {
			return CheckResult.no("이미 사용 중인 닉네임입니다.");
		}
		return CheckResult.ok("사용할 수 있는 닉네임입니다.");
	}

	// ---------------------------------------------------------------- 약관

	/** 가입 화면에 보여 줄 지금 시행 중인 약관 (필수 먼저가 아니라 공통 코드 정렬 순서) */
	@Transactional(readOnly = true)
	public List<Terms> joinTerms() {
		return termsMapper.findCurrent(AGREE_POINT_JOIN, now());
	}

	/** 가입 화면 취향 단계에 보여 줄 스타일 (사용 여부 Y, 정렬 순서) */
	@Transactional(readOnly = true)
	public List<Style> joinStyles() {
		return memberMapper.findActiveStyles();
	}

	// ---------------------------------------------------------------- 본인인증

	/**
	 * 본인인증 결과로 가입할 수 있는지 확인 (가입 화면 1단계: 약관·정보 입력 전에 알려 줌).
	 *
	 * @throws MemberJoinException 만 14세 미만·이미 가입한 사람·탈퇴 30일 안 (칸 identity)
	 */
	@Transactional(readOnly = true)
	public void verifyIdentity(VerifiedIdentity identity) {
		checkIdentity(identity, now());
	}

	// ---------------------------------------------------------------- 가입

	/**
	 * 회원가입. 성공하면 회원 아이디를 돌려준다.
	 *
	 * @throws MemberJoinException 가입할 수 없을 때 (칸과 문장)
	 */
	@Transactional
	public String join(JoinRequest req) {
		LocalDateTime now = now();
		VerifiedIdentity identity = req.identity();
		String memberId = trim(req.memberId());
		String email = trim(req.email());
		String nickname = trim(req.nickname());

		// 1. 본인인증 결과 → 나이·같은 사람(CI) 확인 (가입 화면 1단계에서도 확인하지만 저장 직전에 다시)
		String ciHash = checkIdentity(identity, now);

		// 2. 약관: 지금 시행 중인 가입 약관 중 필수는 모두 동의
		List<Terms> terms = termsMapper.findCurrent(AGREE_POINT_JOIN, now);
		Set<String> agreed = req.agreedTerms() == null ? Set.of() : req.agreedTerms();
		for (Terms t : terms) {
			if ("Y".equals(t.getIsRequired()) && !agreed.contains(t.getTermsType())) {
				throw new MemberJoinException("terms", "[필수] " + t.getTermsName() + "에 동의해 주세요.");
			}
		}
		boolean marketing = agreed.contains(TERMS_MARKETING);
		boolean anyChannel = req.smsMarketing() || req.emailMarketing() || req.pushMarketing();
		if (marketing && !anyChannel) {
			throw new MemberJoinException("marketing", "광고 수신 채널을 하나 이상 골라 주세요.");
		}
		if (!marketing && (anyChannel || req.nightPushMarketing())) {
			throw new MemberJoinException("marketing", "광고 수신은 마케팅 정보 수신에 동의해야 고를 수 있습니다.");
		}
		if (req.nightPushMarketing() && !req.pushMarketing()) {
			throw new MemberJoinException("marketing", "야간 광고 푸시는 앱 푸시 광고 수신을 켜야 고를 수 있습니다.");
		}

		// 3. 정보 입력: 중복 확인과 같은 검사 + 비밀번호 + 가입 경로
		requireAvailable("memberId", checkMemberId(memberId));
		requireAvailable("email", checkEmail(email));
		VerifiedEmail verifiedEmail = req.verifiedEmail();
		if (verifiedEmail == null || verifiedEmail.verifiedAt() == null || !email.equalsIgnoreCase(verifiedEmail.email())) {
			throw new MemberJoinException("email", "이메일 인증을 해 주세요.");
		}
		requireAvailable("nickname", checkNickname(nickname));
		String passwordProblem = MemberRules.passwordProblem(req.password(), memberId);
		if (passwordProblem != null) {
			throw new MemberJoinException("password", passwordProblem);
		}
		if (!MemberRules.CHANNELS.contains(req.joinChannel())) {
			throw new MemberJoinException("joinChannel", "가입 경로 값이 올바르지 않습니다.");
		}

		// 4. 취향: 최대 3개, 선택할 수 있는 스타일만
		List<String> styles = new ArrayList<>(new LinkedHashSet<>(req.styleCodes() == null ? List.of() : req.styleCodes()));
		if (styles.size() > MemberRules.MAX_STYLES) {
			throw new MemberJoinException("style", "스타일은 최대 " + MemberRules.MAX_STYLES + "개까지 고를 수 있습니다.");
		}
		if (!styles.isEmpty() && memberMapper.countActiveStyles(styles) != styles.size()) {
			throw new MemberJoinException("style", "고를 수 없는 스타일이 있습니다.");
		}

		// 5. 저장 (회원 먼저: 나머지가 회원을 FK로 참조)
		MemberAccount account = new MemberAccount();
		account.setMemberId(memberId);
		account.setPasswordHash(passwordEncoder.encode(req.password()));
		account.setMemberName(identity.name());
		account.setNickname(nickname);
		account.setEmail(email);
		String phone = digits(identity.phone());
		account.setPhoneEnc(crypto.encrypt(phone));
		account.setPhoneHash(crypto.hmac(phone));
		account.setBirthDate(identity.birthDate());
		account.setGender(identity.gender());
		account.setCiHash(ciHash);
		account.setJoinChannel(req.joinChannel());
		account.setVerifiedAt(identity.verifiedAt());
		account.setEmailVerifiedAt(verifiedEmail.verifiedAt());
		stamp(account, memberId);
		try {
			memberMapper.insertAccount(account);
		} catch (DuplicateKeyException e) {
			// 중복 확인과 저장 사이에 다른 사람이 먼저 가입한 경우: PK·UNIQUE가 막음
			throw duplicateAfterCheck(e);
		}

		MemberLogin login = new MemberLogin();
		login.setMemberId(memberId);
		login.setCreatedBy(memberId);
		login.setUpdatedBy(memberId);
		loginMapper.insertLogin(login);

		MemberStatusHistory status = new MemberStatusHistory();
		status.setMemberId(memberId);
		status.setHistoryNo(1);
		status.setStatus("ACTIVE");
		status.setActorType("CUSTOMER");
		status.setReason("회원 가입");
		status.setCreatedBy(memberId);
		status.setUpdatedBy(memberId);
		memberMapper.insertStatusHistory(status);

		MemberGradeHistory grade = new MemberGradeHistory();
		grade.setMemberId(memberId);
		grade.setHistoryNo(1);
		grade.setGradeCode(account.getGradeCode());
		grade.setChangeType("JOIN");
		grade.setAppliedAt(now);
		grade.setCreatedBy("SYSTEM");
		grade.setUpdatedBy("SYSTEM");
		memberMapper.insertGradeHistory(grade);

		List<MemberTermsAgreement> agreements = new ArrayList<>();
		for (Terms t : terms) {
			if (agreed.contains(t.getTermsType())) {
				MemberTermsAgreement a = new MemberTermsAgreement();
				a.setMemberId(memberId);
				a.setAgreementNo(agreements.size() + 1);
				a.setTermsType(t.getTermsType());
				a.setVersion(t.getVersion());
				a.setIsAgreed("Y");
				a.setIpAddress(req.ipAddress());
				a.setCreatedBy(memberId);
				a.setUpdatedBy(memberId);
				agreements.add(a);
			}
		}
		termsMapper.insertAgreements(agreements); // 필수 약관이 있어 비어 있지 않음

		MemberNotificationSetting setting = new MemberNotificationSetting();
		setting.setMemberId(memberId);
		setting.setIsSmsMarketing(yn(req.smsMarketing()));
		setting.setIsEmailMarketing(yn(req.emailMarketing()));
		setting.setIsPushMarketing(yn(req.pushMarketing()));
		setting.setIsNightPushMarketing(yn(req.nightPushMarketing()));
		setting.setMarketingAgreedAt(anyChannel ? now : null);
		setting.setCreatedBy(memberId);
		setting.setUpdatedBy(memberId);
		memberMapper.insertNotificationSetting(setting);

		if (!styles.isEmpty()) {
			List<MemberStyle> rows = new ArrayList<>();
			for (String code : styles) {
				MemberStyle s = new MemberStyle();
				s.setMemberId(memberId);
				s.setStyleCode(code);
				s.setCreatedBy(memberId);
				s.setUpdatedBy(memberId);
				rows.add(s);
			}
			memberMapper.insertStyles(rows);
		}

		MemberPoint point = new MemberPoint();
		point.setMemberId(memberId);
		point.setCreatedBy(memberId);
		point.setUpdatedBy(memberId);
		pointMapper.insert(point);
		pointService.earnEvent(memberId, welcomePoint, "신규 가입 축하 적립", "SYSTEM", now);
		couponIssueService.issueJoinCoupons(memberId, now);

		return memberId;
	}

	// ---------------------------------------------------------------- 도우미

	/** 본인인증 결과 확인: 값·나이·같은 사람(CI)·탈퇴 30일. 통과하면 CI 검색값을 돌려준다 */
	private String checkIdentity(VerifiedIdentity identity, LocalDateTime now) {
		if (identity == null || identity.name() == null || identity.phone() == null || identity.birthDate() == null
				|| identity.ci() == null || identity.verifiedAt() == null) {
			throw new MemberJoinException("identity", "휴대폰 본인인증을 먼저 해 주세요.");
		}
		if (!"F".equals(identity.gender()) && !"M".equals(identity.gender())) {
			throw new MemberJoinException("identity", "본인인증 결과의 성별 값이 올바르지 않습니다.");
		}
		LocalDate today = now.toLocalDate();
		if (Period.between(identity.birthDate(), today).getYears() < MemberRules.MIN_AGE) {
			throw new MemberJoinException("identity", "만 " + MemberRules.MIN_AGE + "세 미만은 가입할 수 없습니다.");
		}
		String ciHash = crypto.hmac(identity.ci());
		if (memberMapper.existsCi(ciHash)) {
			throw new MemberJoinException("identity", "이미 가입한 회원입니다. 아이디 찾기를 이용해 주세요.");
		}
		if (memberMapper.existsWithdrawnCiSince(ciHash, now.minusDays(MemberRules.REJOIN_BLOCK_DAYS))) {
			throw new MemberJoinException("identity", "탈퇴 후 " + MemberRules.REJOIN_BLOCK_DAYS + "일이 지나야 다시 가입할 수 있습니다.");
		}
		return ciHash;
	}

	private void requireAvailable(String field, CheckResult result) {
		if (!result.available()) {
			throw new MemberJoinException(field, result.message());
		}
	}

	/**
	 * 중복 확인 뒤 저장 전에 다른 사람이 먼저 가입해 PK·UNIQUE에 걸린 경우, 걸린 키 이름으로 칸을 정한다.
	 * (다시 조회하면 MySQL 반복 읽기 스냅샷이 다른 트랜잭션의 새 행을 보지 못해 키 이름을 씀)
	 */
	private static MemberJoinException duplicateAfterCheck(DuplicateKeyException e) {
		String message = String.valueOf(e.getMostSpecificCause().getMessage());
		if (message.contains("uk_member_email")) {
			return new MemberJoinException("email", "이미 가입된 이메일입니다.");
		}
		if (message.contains("uk_member_nickname")) {
			return new MemberJoinException("nickname", "이미 사용 중인 닉네임입니다.");
		}
		if (message.contains("uk_member_ci")) {
			return new MemberJoinException("identity", "이미 가입한 회원입니다. 아이디 찾기를 이용해 주세요.");
		}
		if (message.contains("PRIMARY")) {
			return new MemberJoinException("memberId", "이미 사용 중인 아이디입니다.");
		}
		throw e;
	}

	private static void stamp(MemberAccount account, String actor) {
		account.setCreatedBy(actor);
		account.setUpdatedBy(actor);
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock).withNano(0);
	}

	private static String trim(String s) {
		if (s == null) {
			return null;
		}
		String t = s.strip();
		return t.isEmpty() ? null : t;
	}

	private static String digits(String phone) {
		return phone.replaceAll("[^0-9]", "");
	}

	private static String yn(boolean b) {
		return b ? "Y" : "N";
	}

}
