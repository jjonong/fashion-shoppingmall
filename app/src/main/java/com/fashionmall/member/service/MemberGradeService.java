package com.fashionmall.member.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.benefit.service.CouponIssueService;
import com.fashionmall.member.domain.MemberAccount;
import com.fashionmall.member.domain.MemberGrade;
import com.fashionmall.member.domain.MemberGradeHistory;
import com.fashionmall.member.mapper.MemberGradeMapper;
import com.fashionmall.member.mapper.MemberInfoMapper;
import com.fashionmall.member.mapper.MemberMapper;

/**
 * 회원 등급 월 산정: 매월 1일, 지난 6개월(6개월 전 1일 ~ 전월 말일)의 구매 금액 + 활동포인트로 등급을 정하고 그 등급의 이번 달 쿠폰을 준다.
 * 1일에 서버가 꺼져 있었으면 다음에 켤 때 이번 달 것을 산정한다(지난달 것은 건너뜀: 등급은 지금 것만 쓰임).
 * 이번 달에 예외 승급·관리자 조정이 있었던 회원은 그 등급을 그대로 둔다.
 */
@Service
public class MemberGradeService {

	static final int MONTHS = 6;

	private final MemberGradeMapper mapper;
	private final MemberMapper memberMapper;
	private final MemberInfoMapper infoMapper;
	private final CouponIssueService couponService;
	private final Clock clock;

	public MemberGradeService(MemberGradeMapper mapper, MemberMapper memberMapper, MemberInfoMapper infoMapper,
			CouponIssueService couponService, Clock clock) {
		this.mapper = mapper;
		this.memberMapper = memberMapper;
		this.infoMapper = infoMapper;
		this.couponService = couponService;
		this.clock = clock;
	}

	/** 이번 달 등급을 아직 산정하지 않은 회원 */
	@Transactional(readOnly = true)
	public List<String> findUngraded() {
		return mapper.findUngraded(YearMonth.now(clock).atDay(1).atStartOfDay());
	}

	/** 한 회원의 이번 달 등급 산정. 이미 했으면 false */
	@Transactional
	public boolean grade(String memberId) {
		LocalDateTime now = LocalDateTime.now(clock);
		YearMonth month = YearMonth.from(now);
		LocalDateTime applied = month.atDay(1).atStartOfDay();
		MemberAccount a = infoMapper.lockAccount(memberId);
		if (a == null || "WITHDRAWN".equals(a.getStatus()) || mapper.existsAppliedSince(memberId, applied)) {
			return false;
		}
		LocalDate from = month.minusMonths(MONTHS).atDay(1);
		long purchase = mapper.purchaseScore(memberId, from.atStartOfDay(), applied);
		long activity = mapper.activityScore(memberId, from.atStartOfDay(), applied);
		String grade = gradeFor(memberMapper.findActiveGrades(), purchase + activity).getGradeCode();

		MemberGradeHistory h = new MemberGradeHistory();
		h.setMemberId(memberId);
		h.setHistoryNo(mapper.nextHistoryNo(memberId));
		h.setPrevGradeCode(a.getGradeCode());
		h.setGradeCode(grade);
		h.setChangeType("MONTHLY");
		h.setPurchaseScore(purchase);
		h.setActivityScore(activity);
		h.setTotalScore(purchase + activity);
		h.setScoreFrom(from);
		h.setScoreTo(month.atDay(1).minusDays(1));
		h.setAppliedAt(applied);
		h.setCreatedBy("SYSTEM");
		h.setUpdatedBy("SYSTEM");
		memberMapper.insertGradeHistory(h);
		if (!grade.equals(a.getGradeCode())) {
			mapper.updateGrade(memberId, grade, "SYSTEM");
		}
		if ("ACTIVE".equals(a.getStatus())) {
			couponService.issueAuto(memberId, CouponIssueService.AUTO_GRADE, applied, now);
		}
		return true;
	}

	/** 운영자가 등급을 직접 바꿈: 다음 달 1일 산정 전까지 유지. 올렸으면 새 등급의 이번 달 쿠폰도 줌(이번 달에 이미 받은 쿠폰은 제외) */
	@Transactional
	public void adjust(String memberId, String gradeCode, String reason, String actor) {
		MemberAccount a = infoMapper.lockAccount(memberId);
		if (a == null || "WITHDRAWN".equals(a.getStatus())) {
			throw new MemberInfoException("탈퇴한 회원의 등급은 바꿀 수 없습니다.");
		}
		List<String> codes = memberMapper.findActiveGrades().stream().map(MemberGrade::getGradeCode).toList(); // 낮은 등급부터
		if (!codes.contains(gradeCode)) {
			throw new MemberInfoException("등급을 골라 주세요.");
		}
		if (gradeCode.equals(a.getGradeCode())) {
			throw new MemberInfoException("지금 등급과 같습니다.");
		}
		LocalDateTime now = LocalDateTime.now(clock).withNano(0);
		MemberGradeHistory h = new MemberGradeHistory();
		h.setMemberId(memberId);
		h.setHistoryNo(mapper.nextHistoryNo(memberId));
		h.setPrevGradeCode(a.getGradeCode());
		h.setGradeCode(gradeCode);
		h.setChangeType("ADMIN");
		h.setReason(reason);
		h.setAppliedAt(now);
		h.setCreatedBy(actor);
		h.setUpdatedBy(actor);
		memberMapper.insertGradeHistory(h);
		mapper.updateGrade(memberId, gradeCode, actor);
		if ("ACTIVE".equals(a.getStatus()) && codes.indexOf(gradeCode) > codes.indexOf(a.getGradeCode())) {
			couponService.issueAuto(memberId, CouponIssueService.AUTO_GRADE, YearMonth.from(now).atDay(1).atStartOfDay(), now);
		}
	}

	/** 점수로 정한 등급: 최소 점수를 넘는 가장 높은 등급 (grades는 낮은 등급부터) */
	static MemberGrade gradeFor(List<MemberGrade> grades, long score) {
		MemberGrade found = grades.get(0);
		for (MemberGrade g : grades) {
			if (score >= g.getMinScore()) {
				found = g;
			}
		}
		return found;
	}

	/**
	 * 등급 화면의 점수.
	 *
	 * @param score 이번 달 등급을 정한 점수 (아직 산정한 적이 없으면 null, from·to도)
	 * @param nextScore 다음 달 산정에 들어갈 지금까지의 점수
	 * @param nextGradeName 지금까지의 점수로 본 다음 달 등급
	 * @param upGradeName 그보다 한 단계 위 등급 (가장 높으면 null)
	 * @param upScore 그 등급까지 남은 점수
	 */
	public record Status(Long score, LocalDate from, LocalDate to, long nextScore, String nextGradeName, String upGradeName, long upScore) {
	}

	@Transactional(readOnly = true)
	public Status status(String memberId) {
		LocalDateTime now = LocalDateTime.now(clock);
		LocalDateTime from = YearMonth.from(now).minusMonths(MONTHS - 1L).atDay(1).atStartOfDay();
		LocalDateTime to = now.plusSeconds(1);
		long next = mapper.purchaseScore(memberId, from, to) + mapper.activityScore(memberId, from, to);
		List<MemberGrade> grades = memberMapper.findActiveGrades();
		MemberGrade expected = gradeFor(grades, next);
		MemberGrade up = grades.stream().filter(g -> g.getMinScore() > next).findFirst().orElse(null);
		MemberGradeHistory last = mapper.findLastMonthly(memberId);
		return new Status(last == null ? null : last.getTotalScore(), last == null ? null : last.getScoreFrom(),
				last == null ? null : last.getScoreTo(), next, expected.getGradeName(), up == null ? null : up.getGradeName(),
				up == null ? 0 : up.getMinScore() - next);
	}
}
