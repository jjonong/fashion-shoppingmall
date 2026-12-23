package com.fashionmall.benefit.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.benefit.domain.Coupon;
import com.fashionmall.benefit.domain.MemberCoupon;
import com.fashionmall.benefit.dto.CodeCount;
import com.fashionmall.benefit.dto.IssuableCoupon;
import com.fashionmall.benefit.mapper.BenefitMapper;
import com.fashionmall.benefit.mapper.CouponMapper;
import com.fashionmall.member.domain.MemberAccount;
import com.fashionmall.member.mapper.MemberInfoMapper;
import com.fashionmall.member.mapper.MemberMapper;

/**
 * 쿠폰 발급: 자동 발급(가입·매월 등급·생일·첫 리뷰), 내려받기(상품 상세·마이페이지), 쿠폰 번호 입력.
 * 한 회원의 발급은 회원 행을 잠가 차례로(두 번 눌러도 회원당 발급 수를 넘지 않게), 선착순 수량은 조건부 UPDATE.
 */
@Service
public class CouponIssueService {

	public static final String AUTO_JOIN = "JOIN";
	public static final String AUTO_GRADE = "GRADE";
	public static final String AUTO_BIRTHDAY = "BIRTHDAY";
	public static final String AUTO_REVIEW = "REVIEW";

	/** 받을 수 있는 쿠폰 한 장의 화면 값. state: AVAILABLE / DOWNLOADED(회원당 수만큼 받음) / SOLD_OUT / GRADE(등급이 아님) */
	public record Offer(String couponCode, String couponName, String couponType, String discountText, long minOrderAmount,
			String brandNameEn, LocalDateTime issueEndAt, LocalDateTime expiresAt, String gradeCode, String state) {
	}

	private final CouponMapper couponMapper;
	private final BenefitMapper benefitMapper;
	private final MemberInfoMapper infoMapper;
	private final MemberMapper memberMapper;
	private final Clock clock;

	public CouponIssueService(CouponMapper couponMapper, BenefitMapper benefitMapper, MemberInfoMapper infoMapper, MemberMapper memberMapper,
			Clock clock) {
		this.couponMapper = couponMapper;
		this.benefitMapper = benefitMapper;
		this.infoMapper = infoMapper;
		this.memberMapper = memberMapper;
		this.clock = clock;
	}

	/** 가입 쿠폰 */
	public int issueJoinCoupons(String memberId, LocalDateTime now) {
		return issueAuto(memberId, AUTO_JOIN, null, now);
	}

	/**
	 * 자동 발급: 이 유형의 발급 중인 쿠폰을 회원 등급에 맞는 것만. 회원당 발급 수는 since부터 센다
	 * (가입·리뷰는 평생이라 null, 등급은 이번 달, 생일은 올해 생일).
	 *
	 * @return 발급한 장 수
	 */
	@Transactional
	public int issueAuto(String memberId, String autoType, LocalDateTime since, LocalDateTime now) {
		MemberAccount m = infoMapper.lockAccount(memberId);
		int issued = 0;
		for (Coupon c : couponMapper.findAutoIssue(autoType, now)) {
			if (c.getGradeCode() != null && !c.getGradeCode().equals(m.getGradeCode())) {
				continue;
			}
			if (c.getValidEndAt() != null && !now.isBefore(c.getValidEndAt())) {
				continue; // 사용 기한이 끝난 쿠폰
			}
			if (couponMapper.countIssuedSince(memberId, c.getCouponCode(), since) >= c.getPerMemberLimit()) {
				continue;
			}
			if (couponMapper.increaseIssued(c.getCouponCode()) == 0) {
				continue; // 선착순 소진
			}
			insert(memberId, c.getCouponCode(), c.getValidDays() != null
					? now.toLocalDate().plusDays(c.getValidDays()).atTime(LocalTime.of(23, 59, 59))
					: c.getValidEndAt(), "SYSTEM");
			issued++;
		}
		return issued;
	}

	// ---------------------------------------------------------------- 내려받기 · 쿠폰 번호

	/**
	 * 지금 내려받을 수 있는 쿠폰
	 *
	 * @param memberId 비회원이면 null (모두 AVAILABLE)
	 * @param filter 상품 상세면 그 상품에 쓸 수 있는 쿠폰만
	 */
	@Transactional(readOnly = true)
	public List<Offer> offers(String memberId, Predicate<IssuableCoupon> filter) {
		LocalDateTime now = LocalDateTime.now(clock);
		Map<String, Long> mine = new HashMap<>();
		String grade = null;
		if (memberId != null) {
			for (CodeCount c : benefitMapper.findIssuedCounts(memberId)) {
				mine.put(c.code(), c.count());
			}
			MemberAccount m = memberMapper.findById(memberId);
			grade = m == null ? null : m.getGradeCode();
		}
		String g = grade;
		return benefitMapper.findDownloadable(now).stream().filter(filter).map(c -> {
			String state = mine.getOrDefault(c.getCouponCode(), 0L) >= c.getPerMemberLimit() ? "DOWNLOADED"
					: c.soldOut() ? "SOLD_OUT"
					: c.getGradeCode() != null && memberId != null && !c.getGradeCode().equals(g) ? "GRADE"
					: "AVAILABLE";
			return offer(c, now, state);
		}).toList();
	}

	/** 내려받기 */
	@Transactional
	public Offer download(String memberId, String couponCode) {
		IssuableCoupon c = couponCode == null ? null : benefitMapper.findIssuable(couponCode);
		if (c == null || !"DOWNLOAD".equals(c.getIssueType())) {
			throw new BenefitException("받을 수 없는 쿠폰입니다.");
		}
		return issue(memberId, c);
	}

	/** 쿠폰 번호 입력 (대소문자 무시) */
	@Transactional
	public Offer register(String memberId, String promoCode) {
		String code = promoCode == null ? "" : promoCode.strip();
		if (code.isEmpty()) {
			throw new BenefitException("쿠폰 번호를 입력해 주세요.");
		}
		IssuableCoupon c = code.length() > 30 ? null : benefitMapper.findByPromoCode(code);
		if (c == null) {
			throw new BenefitException("쿠폰 번호를 다시 확인해 주세요.");
		}
		return issue(memberId, c);
	}

	/**
	 * 운영자 지급: 회원마다 한 장씩 (받을 수 없는 회원은 이유, 지급했으면 null).
	 * 회원 행을 모두 먼저 잠근 뒤 쿠폰 행을 고친다(내려받기와 같은 순서라 서로 기다리다 멈추지 않게).
	 *
	 * @param memberIds 늘 같은 순서로 정렬된 아이디
	 */
	@Transactional
	public Map<String, String> issueByAdmin(String couponCode, Collection<String> memberIds, String actor) {
		LocalDateTime now = LocalDateTime.now(clock);
		Map<String, MemberAccount> members = new LinkedHashMap<>();
		memberIds.forEach(id -> members.put(id, infoMapper.lockAccount(id)));
		IssuableCoupon c = benefitMapper.findIssuable(couponCode);
		Map<String, String> result = new LinkedHashMap<>();
		members.forEach((id, m) -> {
			String problem = m == null || "WITHDRAWN".equals(m.getStatus()) ? "없는 회원입니다." : !"ACTIVE".equals(m.getStatus()) ? "이용 중인 회원이 아닙니다."
					: problem(m, c, now);
			if (problem == null) {
				insert(m.getMemberId(), couponCode, c.expiresAtIfIssued(now.toLocalDate()), actor);
			}
			result.put(id, problem);
		});
		return result;
	}

	private Offer issue(String memberId, IssuableCoupon c) {
		LocalDateTime now = LocalDateTime.now(clock);
		String problem = problem(infoMapper.lockAccount(memberId), c, now); // 같은 회원의 발급을 차례로
		if (problem != null) {
			throw new BenefitException(problem);
		}
		insert(memberId, c.getCouponCode(), c.expiresAtIfIssued(now.toLocalDate()), memberId);
		return offer(c, now, "DOWNLOADED");
	}

	/** 받을 수 없는 이유. 받을 수 있으면 발급 수를 1 늘리고 null */
	private String problem(MemberAccount m, IssuableCoupon c, LocalDateTime now) {
		if (!"ACTIVE".equals(c.getStatus()) || now.isBefore(c.getIssueStartAt())) {
			return "아직 받을 수 없는 쿠폰입니다.";
		}
		if ((c.getIssueEndAt() != null && !now.isBefore(c.getIssueEndAt())) || (c.getValidEndAt() != null && !now.isBefore(c.getValidEndAt()))) {
			return "발급이 끝난 쿠폰입니다.";
		}
		if (c.getGradeCode() != null && !c.getGradeCode().equals(m.getGradeCode())) {
			return c.getGradeCode() + " 등급 회원만 받을 수 있는 쿠폰입니다.";
		}
		if (couponMapper.countIssuedTo(m.getMemberId(), c.getCouponCode()) >= c.getPerMemberLimit()) {
			return "이미 받은 쿠폰입니다.";
		}
		return couponMapper.increaseIssued(c.getCouponCode()) == 0 ? "준비한 수량이 모두 나간 쿠폰입니다." : null;
	}

	private void insert(String memberId, String couponCode, LocalDateTime expiresAt, String actor) {
		MemberCoupon mc = new MemberCoupon();
		mc.setMemberId(memberId);
		mc.setMemberCouponNo(couponMapper.nextMemberCouponNo(memberId));
		mc.setCouponCode(couponCode);
		mc.setExpiresAt(expiresAt);
		mc.setCreatedBy(actor);
		mc.setUpdatedBy(actor);
		couponMapper.insertMemberCoupon(mc);
	}

	private static Offer offer(IssuableCoupon c, LocalDateTime now, String state) {
		return new Offer(c.getCouponCode(), c.getCouponName(), c.getCouponType(), c.getDiscountText(), c.getMinOrderAmount(),
				c.getBrandNameEn(), c.getIssueEndAt(), c.expiresAtIfIssued(now.toLocalDate()), c.getGradeCode(), state);
	}

	/** 할인 문구: 정률은 % (최대 할인), 정액은 원 */
	public static String discountText(String discountType, int value, Long max) {
		if ("RATE".equals(discountType)) {
			return value + "%" + (max == null ? "" : String.format(" (최대 %,d원)", max));
		}
		return String.format("%,d원", value);
	}
}
