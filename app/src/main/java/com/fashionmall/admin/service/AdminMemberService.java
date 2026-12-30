package com.fashionmall.admin.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.admin.dto.AdminMemberView;
import com.fashionmall.admin.mapper.AdminMemberMapper;
import com.fashionmall.admin.web.AdminPrincipal;
import com.fashionmall.common.crypto.PersonalDataCrypto;
import com.fashionmall.common.practice.PracticeAccount;
import com.fashionmall.member.domain.MemberAccount;
import com.fashionmall.member.mapper.MemberAddressMapper;
import com.fashionmall.member.mapper.MemberMapper;
import com.fashionmall.member.service.MemberGradeService;
import com.fashionmall.member.service.MemberStatusService;
import com.fashionmall.order.service.OrderSheetService;

/**
 * 운영자 회원 관리. 이름·이메일·휴대폰·생년월일은 가려서 보내고, 원래 값은 가림 해제 권한 + 사유가 있을 때만.
 * 회원 상세 조회·가림 해제·상태나 등급 변경은 모두 운영자 접속 기록에 회원 아이디와 함께 남는다.
 */
@Service
public class AdminMemberService {

	private static final int PAGE_SIZE = 20;
	private static final Set<String> STATUSES = Set.of("ACTIVE", "DORMANT", "SUSPENDED", "WITHDRAWN");

	private final AdminMemberMapper mapper;
	private final AdminLoginService loginService;
	private final MemberMapper memberMapper;
	private final MemberAddressMapper addressMapper;
	private final MemberStatusService statusService;
	private final MemberGradeService gradeService;
	private final PersonalDataCrypto crypto;

	private final PracticeAccount practice;

	public AdminMemberService(AdminMemberMapper mapper, AdminLoginService loginService, MemberMapper memberMapper,
			MemberAddressMapper addressMapper, MemberStatusService statusService,
			MemberGradeService gradeService, PersonalDataCrypto crypto, PracticeAccount practice) {
		this.practice = practice;
		this.mapper = mapper;
		this.loginService = loginService;
		this.memberMapper = memberMapper;
		this.addressMapper = addressMapper;
		this.statusService = statusService;
		this.gradeService = gradeService;
		this.crypto = crypto;
	}

	@Transactional(readOnly = true)
	public AdminMemberView.Page search(String q, String status, String grade, int page) {
		String query = q == null || q.isBlank() ? null : q.strip();
		String digits = query == null ? "" : query.replaceAll("[\\s-]", "");
		String phoneHash = digits.matches("01\\d{8,9}") ? crypto.hmac(digits) : null;
		String st = status != null && STATUSES.contains(status) ? status : null;
		String gr = grade == null || grade.isBlank() ? null : grade;
		int total = mapper.count(query, phoneHash, st, gr);
		int pages = Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
		int p = Math.min(Math.max(page, 1), pages);
		return new AdminMemberView.Page(
				mapper.find(query, phoneHash, st, gr, PAGE_SIZE, (p - 1) * PAGE_SIZE).stream().map(AdminMemberService::mask).toList(),
				AdminCatalogService.counts(mapper.countByStatus(query, phoneHash, gr), "ACTIVE", "DORMANT", "SUSPENDED", "WITHDRAWN"), total, p, pages, grades());
	}

	/** 탈퇴 회원: 개인정보는 이미 파기해서 아이디·날짜·사유만 */
	@Transactional(readOnly = true)
	public AdminMemberView.WithdrawalPage withdrawals(String reason, int page) {
		List<AdminMemberView.WithdrawReason> reasons = mapper.withdrawReasons();
		String code = reasons.stream().map(AdminMemberView.WithdrawReason::code).filter(c -> c.equals(reason)).findFirst().orElse(null);
		int total = reasons.stream().filter(r -> code == null || r.code().equals(code)).mapToInt(AdminMemberView.WithdrawReason::count).sum();
		int pages = Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
		int p = Math.min(Math.max(page, 1), pages);
		return new AdminMemberView.WithdrawalPage(mapper.findWithdrawals(code, PAGE_SIZE, (p - 1) * PAGE_SIZE), reasons, total, p, pages);
	}

	@Transactional(readOnly = true)
	public AdminMemberView.GradePage gradePage() {
		return new AdminMemberView.GradePage(mapper.gradeRows(), mapper.gradeBenefits());
	}

	/** 등급 기준: 최소 점수는 다음 달 1일 산정부터, 적립률은 저장한 뒤의 주문부터 (이미 한 주문의 적립 예정 포인트는 그대로) */
	@Transactional
	public String editGrade(AdminPrincipal me, String gradeCode, AdminMemberView.GradeBody b) {
		mapper.lockGrades();
		List<AdminMemberView.GradeRow> all = mapper.gradeRows();
		int i = 0;
		while (i < all.size() && !all.get(i).gradeCode().equals(gradeCode)) {
			i++;
		}
		if (i == all.size()) {
			throw new AdminException.NotFound();
		}
		if (b.minScore() == null || b.minScore() < 0 || b.minScore() > 100_000_000) {
			throw new AdminException("최소 점수는 0~1억으로 입력해 주십시오.");
		}
		if (i == 0 && b.minScore() != 0) {
			throw new AdminException("가장 낮은 등급의 최소 점수는 0점이어야 합니다.");
		}
		if (i > 0 && b.minScore() <= all.get(i - 1).minScore() || i < all.size() - 1 && b.minScore() >= all.get(i + 1).minScore()) {
			throw new AdminException("최소 점수는 아래 등급보다 높고 위 등급보다 낮아야 합니다.");
		}
		if (b.pointRate() == null || b.pointRate().signum() < 0 || b.pointRate().compareTo(BigDecimal.TEN) > 0
				|| b.pointRate().stripTrailingZeros().scale() > 2) {
			throw new AdminException("구매 적립률은 0~10%, 소수 둘째 자리까지 입력해 주십시오.");
		}
		String slogan = b.slogan() == null || b.slogan().isBlank() ? null : AdminAccountService.text(b.slogan(), 100, "소개 문구");
		mapper.updateGrade(gradeCode, new AdminMemberView.GradeBody(b.minScore(), b.pointRate(), slogan), me.actor());
		return all.get(i).gradeName() + " 등급을 저장했습니다.";
	}

	/** 회원 상세 (여는 것이 기록으로 남음) */
	@Transactional
	public AdminMemberView.Detail view(AdminPrincipal me, String memberId) {
		AdminMemberView.MemberRow row = row(memberId);
		String id = row.memberId();
		MemberAccount a = memberMapper.findById(id);
		loginService.logAccess(me, "VIEW", id, null, "회원 상세 조회");
		return new AdminMemberView.Detail(mask(row), OrderSheetService.maskPhone(decrypt(a.getPhoneEnc())), a.getBirthDate().getYear(), a.getGender(),
				a.getJoinChannel(), a.getGradeCode(), a.getWithdrawnAt(), mapper.lockedUntil(id), mapper.summary(id),
				"WITHDRAWN".equals(a.getStatus()) ? null : gradeService.status(id), grades(), mapper.statuses(id), mapper.grades(id),
				mapper.logins(id, 10).stream().map(l -> new AdminMemberView.Login(l.loginMethod(), l.result(), l.channel(), maskIp(l.ipAddress()),
						l.createdAt())).toList(),
				mapper.orders(id, 10));
	}

	@Transactional
	public AdminMemberView.Unmasked unmask(AdminPrincipal me, String memberId, String reason) {
		if (!me.can("MEMBER_VIEW")) {
			throw new AdminException("회원 조회 권한이 필요합니다.");
		}
		String why = AdminAccountService.text(reason, 200, "사유");
		AdminMemberView.MemberRow row = row(memberId);
		if ("WITHDRAWN".equals(row.status())) {
			throw new AdminException("탈퇴한 회원의 개인정보는 이미 파기했습니다.");
		}
		MemberAccount a = memberMapper.findById(row.memberId());
		loginService.logAccess(me, "UNMASK", row.memberId(), null, "이름·이메일·휴대폰·생년월일·배송지 가림 해제. 사유: " + why);
		return new AdminMemberView.Unmasked(a.getMemberName(), a.getEmail(), decrypt(a.getPhoneEnc()), a.getBirthDate(),
				addressMapper.findByMember(row.memberId()).stream().map(d -> new AdminMemberView.Address(d.getRecipientName(),
						decrypt(d.getRecipientPhoneEnc()), d.getZipcode(), d.getAddress1(), d.getAddress2(), "Y".equals(d.getIsDefault()))).toList());
	}

	/** @param days 정지 일수, null이면 운영자가 풀 때까지 */
	@Transactional
	public void suspend(AdminPrincipal me, String memberId, Integer days, String reason) {
		String id = row(memberId).memberId();
		if (practice.is(id)) {
			throw new AdminException(PracticeAccount.BLOCKED);
		}
		statusService.suspend(id, days, AdminAccountService.text(reason, 200, "사유"), me.actor());
		loginService.logAccess(me, "UPDATE", id, null, "이용 정지 (" + (days == null ? "기한 없음" : days + "일") + ")");
	}

	@Transactional
	public void lift(AdminPrincipal me, String memberId, String reason) {
		String id = row(memberId).memberId();
		statusService.lift(id, AdminAccountService.text(reason, 200, "사유"), me.actor());
		loginService.logAccess(me, "UPDATE", id, null, "이용 정지 해제");
	}

	@Transactional
	public void changeGrade(AdminPrincipal me, String memberId, String gradeCode, String reason) {
		String id = row(memberId).memberId();
		gradeService.adjust(id, gradeCode, AdminAccountService.text(reason, 200, "사유"), me.actor());
		loginService.logAccess(me, "UPDATE", id, null, "회원 등급 조정 → " + gradeCode);
	}

	private AdminMemberView.MemberRow row(String memberId) {
		AdminMemberView.MemberRow r = mapper.findOne(memberId);
		if (r == null) {
			throw new AdminException.NotFound();
		}
		return r;
	}

	private List<AdminMemberView.Grade> grades() {
		return memberMapper.findActiveGrades().stream().map(g -> new AdminMemberView.Grade(g.getGradeCode(), g.getGradeName())).toList();
	}

	/** 예시 데이터의 가짜 암호문처럼 풀 수 없으면 빈 값 */
	private String decrypt(String enc) {
		try {
			return enc == null ? null : crypto.decrypt(enc);
		} catch (RuntimeException e) {
			return null;
		}
	}

	private static AdminMemberView.MemberRow mask(AdminMemberView.MemberRow r) {
		boolean gone = "WITHDRAWN".equals(r.status()); // 이미 '탈퇴회원'으로 바뀐 값
		return new AdminMemberView.MemberRow(r.memberId(), r.nickname(), gone ? r.memberName() : maskName(r.memberName()),
				gone ? "" : maskEmail(r.email()), r.gradeName(), r.status(), r.suspendedUntil(), r.joinedAt(), r.lastLoginAt());
	}

	/** 홍길동 → 홍*동, 이산 → 이* */
	static String maskName(String s) {
		int n = s.length();
		return n < 2 ? "*" : n == 2 ? s.charAt(0) + "*" : s.charAt(0) + "*".repeat(n - 2) + s.charAt(n - 1);
	}

	/** jiwoo@mail.com → ji***@mail.com */
	static String maskEmail(String s) {
		int at = s.lastIndexOf('@');
		return s.substring(0, Math.min(at > 2 ? 2 : 1, s.length())) + "***" + (at < 0 ? "" : s.substring(at));
	}

	/** 203.0.113.10 → 203.0.113.*, IPv6도 마지막 칸 */
	static String maskIp(String s) {
		int i = Math.max(s.lastIndexOf('.'), s.lastIndexOf(':'));
		return i < 0 ? "*" : s.substring(0, i + 1) + "*";
	}
}
