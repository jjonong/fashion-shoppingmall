package com.fashionmall.admin.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.admin.dto.AdminCouponView;
import com.fashionmall.admin.dto.AdminCouponView.CouponInput;
import com.fashionmall.admin.dto.AdminCouponView.TargetInput;
import com.fashionmall.admin.mapper.AdminCouponMapper;
import com.fashionmall.admin.web.AdminPrincipal;
import com.fashionmall.benefit.domain.Coupon;
import com.fashionmall.benefit.domain.CouponTarget;
import com.fashionmall.benefit.service.CouponIssueService;

/**
 * 쿠폰 만들기·고치기·발급 중지·발급 종료, 회원에게 지급·회수.
 * 할인 조건은 쿠폰 정의에 있어서, 한 장이라도 발급한 뒤에는 이미 받은 회원의 조건이 바뀌지 않게 이름·수량·발급 종료일시만 고친다.
 */
@Service
public class AdminCouponService {

	private static final int PAGE_SIZE = 20;
	private static final int MAX_TARGETS = 100;
	private static final int MAX_MEMBERS = 100;
	private static final long MAX_AMOUNT = 1_000_000;
	private static final Set<String> STATES = Set.of("ISSUING", "SCHEDULED", "PAUSED", "SOLD_OUT", "ENDED");
	private static final Set<String> ISSUE_TYPES = Set.of("DOWNLOAD", "AUTO", "CODE", "ADMIN");

	private final AdminCouponMapper mapper;
	private final CouponIssueService issueService;
	private final AdminLoginService loginService;
	private final Clock clock;

	public AdminCouponService(AdminCouponMapper mapper, CouponIssueService issueService, AdminLoginService loginService, Clock clock) {
		this.mapper = mapper;
		this.issueService = issueService;
		this.loginService = loginService;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public AdminCouponView.Page coupons(String state, String issueType, String q, int page) {
		String st = state != null && STATES.contains(state) ? state : null;
		String type = issueType != null && ISSUE_TYPES.contains(issueType) ? issueType : null;
		String query = q == null || q.isBlank() ? null : q.strip();
		LocalDateTime now = now();
		int total = mapper.count(st, type, query, now);
		int pages = Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
		int p = Math.min(Math.max(page, 1), pages);
		return new AdminCouponView.Page(mapper.find(st, type, query, now, PAGE_SIZE, (p - 1) * PAGE_SIZE), total, p, pages);
	}

	@Transactional(readOnly = true)
	public AdminCouponView.Refs refs() {
		return new AdminCouponView.Refs(mapper.findBrands(), mapper.findCategories(), mapper.findGrades());
	}

	@Transactional(readOnly = true)
	public AdminCouponView.Detail coupon(String code) {
		Coupon c = found(mapper.findCoupon(code));
		return new AdminCouponView.Detail(c, c.getBrandId() == null ? null : mapper.findBrandName(c.getBrandId()), mapper.findState(code, now()),
				c.getIssuedCount() > 0, mapper.findStats(code), mapper.findTargets(code));
	}

	// ---------------------------------------------------------------- 만들기 · 고치기

	/** @return 쿠폰 코드 (CP + 연월 + 4자리 일련번호) */
	@Transactional
	public String create(AdminPrincipal me, CouponInput in) {
		need(in);
		Coupon c = new Coupon();
		c.setCreatedBy(me.actor());
		c.setUpdatedBy(me.actor());
		fill(c, in, null);
		String prefix = "CP" + now().format(DateTimeFormatter.ofPattern("yyyyMM"));
		String max = mapper.findMaxCode(prefix);
		c.setCouponCode(prefix + String.format("%04d", max == null ? 1 : Integer.parseInt(max.substring(prefix.length())) + 1));
		save(() -> mapper.insert(c));
		targets(c, in.targets(), me);
		loginService.logAccess(me, "UPDATE", null, null, "쿠폰 만들기 " + c.getCouponCode() + " " + c.getCouponName());
		return c.getCouponCode();
	}

	@Transactional
	public String edit(AdminPrincipal me, String code, CouponInput in) {
		need(in);
		Coupon c = found(mapper.lockCoupon(code));
		LocalDateTime oldEnd = c.getIssueEndAt();
		c.setUpdatedBy(me.actor());
		if (c.getIssuedCount() > 0) {
			c.setCouponName(AdminAccountService.text(in.couponName(), 100, "쿠폰 이름"));
			c.setIssueLimitCount(limit(in.issueLimitCount()));
			if (c.getIssueLimitCount() != null && c.getIssueLimitCount() < c.getIssuedCount()) {
				throw new AdminException(String.format("이미 %,d장을 발급해서 총 발급 수량을 그보다 줄일 수 없습니다.", c.getIssuedCount()));
			}
			c.setPerMemberLimit(perMember(in.perMemberLimit()));
			c.setIssueEndAt(in.issueEndAt());
			period(c, oldEnd);
			mapper.update(c);
		} else {
			fill(c, in, oldEnd);
			save(() -> mapper.update(c));
			mapper.deleteTargets(code);
			targets(c, in.targets(), me);
		}
		loginService.logAccess(me, "UPDATE", null, null, "쿠폰 고치기 " + code + " " + c.getCouponName());
		return "쿠폰을 저장했습니다.";
	}

	/** PAUSE(발급 중지) / RESUME(다시 발급) / END(발급 종료: 종료일시를 지금으로). 이미 받은 쿠폰은 기한까지 쓸 수 있음 */
	@Transactional
	public String changeState(AdminPrincipal me, String code, String action) {
		Coupon c = found(mapper.lockCoupon(code));
		String state = mapper.findState(code, now());
		if ("ENDED".equals(state)) {
			throw new AdminException("발급이 끝난 쿠폰입니다.");
		}
		String done;
		if ("PAUSE".equals(action) && "ACTIVE".equals(c.getStatus())) {
			mapper.updateStatus(code, "PAUSED", me.actor());
			done = "발급 중지";
		} else if ("RESUME".equals(action) && "PAUSED".equals(c.getStatus())) {
			mapper.updateStatus(code, "ACTIVE", me.actor());
			done = "다시 발급";
		} else if ("END".equals(action)) {
			if (!c.getIssueStartAt().isBefore(now())) {
				throw new AdminException("아직 발급을 시작하지 않은 쿠폰입니다. 발급을 중지하거나 발급 기간을 수정해 주십시오.");
			}
			c.setIssueEndAt(now());
			c.setUpdatedBy(me.actor());
			mapper.update(c);
			done = "발급 종료";
		} else {
			throw new AdminException("현재 상태에서는 처리할 수 없습니다. 페이지를 새로고침해 주십시오.");
		}
		loginService.logAccess(me, "UPDATE", null, null, "쿠폰 " + done + " " + code + " " + c.getCouponName());
		return done + " 처리했습니다.";
	}

	private void fill(Coupon c, CouponInput in, LocalDateTime oldEnd) {
		c.setCouponName(AdminAccountService.text(in.couponName(), 100, "쿠폰 이름"));
		c.setCouponType(one(in.couponType(), Set.of("PRODUCT", "CART", "SHIPPING"), "쿠폰 유형"));
		String brand = blank(in.brandId());
		if (brand != null && mapper.findBrands().stream().noneMatch(b -> b.code().equals(brand))) {
			throw new AdminException("브랜드를 선택해 주십시오.");
		}
		c.setBrandId(brand);

		c.setDiscountType(one(in.discountType(), Set.of("RATE", "AMOUNT"), "할인 방식"));
		boolean rate = "RATE".equals(c.getDiscountType());
		int value = in.discountValue() == null ? 0 : in.discountValue();
		if (rate ? value < 1 || value > 100 : value < 100 || value > MAX_AMOUNT) {
			throw new AdminException(rate ? "할인율은 1~100%로 입력해 주십시오." : String.format("할인 금액은 100원~%,d원으로 입력해 주십시오.", MAX_AMOUNT));
		}
		c.setDiscountValue(value);
		c.setMaxDiscountAmount(rate ? in.maxDiscountAmount() : null);
		if (c.getMaxDiscountAmount() != null && (c.getMaxDiscountAmount() < 100 || c.getMaxDiscountAmount() > MAX_AMOUNT)) {
			throw new AdminException(String.format("최대 할인 금액은 100원~%,d원으로 입력하거나 공란으로 두십시오.", MAX_AMOUNT));
		}
		long min = in.minOrderAmount() == null ? 0 : in.minOrderAmount();
		if (min < 0 || min > 10_000_000) {
			throw new AdminException("최소 주문 금액은 0원~10,000,000원으로 입력해 주십시오.");
		}
		c.setMinOrderAmount(min);

		c.setBurdenType(one(in.burdenType(), Set.of("PLATFORM", "BRAND", "SHARED"), "비용 부담"));
		if (!"PLATFORM".equals(c.getBurdenType()) && brand == null) {
			throw new AdminException("브랜드가 할인을 부담하는 쿠폰은 브랜드를 선택해야 합니다.");
		}
		BigDecimal burden = switch (c.getBurdenType()) {
			case "PLATFORM" -> BigDecimal.ZERO;
			case "BRAND" -> BigDecimal.valueOf(100);
			default -> in.brandBurdenRate();
		};
		if (burden == null || burden.scale() > 2 || ("SHARED".equals(c.getBurdenType())
				&& (burden.signum() <= 0 || burden.compareTo(BigDecimal.valueOf(100)) >= 0))) {
			throw new AdminException("브랜드 부담 비율은 0보다 크고 100보다 작게, 소수점 둘째 자리까지 입력해 주십시오.");
		}
		c.setBrandBurdenRate(burden);

		c.setIssueType(one(in.issueType(), ISSUE_TYPES, "발급 방식"));
		boolean auto = "AUTO".equals(c.getIssueType());
		c.setAutoIssueType(auto ? one(in.autoIssueType(), Set.of("JOIN", "BIRTHDAY", "GRADE", "REVIEW"), "자동 발급 조건") : null);
		String grade = blank(in.gradeCode());
		if (grade == null ? "GRADE".equals(c.getAutoIssueType()) : mapper.findGrades().stream().noneMatch(g -> g.code().equals(grade))) {
			throw new AdminException("회원 등급을 선택해 주십시오.");
		}
		c.setGradeCode(grade);
		String promo = "CODE".equals(c.getIssueType()) ? Objects.toString(in.promoCode(), "").strip().toUpperCase() : null;
		if (promo != null && !promo.matches("[A-Z0-9]{4,30}")) {
			throw new AdminException("쿠폰 번호는 영문·숫자 4~30자로 입력해 주십시오.");
		}
		c.setPromoCode(promo);
		c.setIssueLimitCount(limit(in.issueLimitCount()));
		c.setPerMemberLimit(perMember(in.perMemberLimit()));

		if (in.issueStartAt() == null) {
			throw new AdminException("발급 시작일시를 선택해 주십시오.");
		}
		c.setIssueStartAt(in.issueStartAt());
		c.setIssueEndAt(in.issueEndAt());
		if ((in.validDays() == null) == (in.validEndAt() == null)) {
			throw new AdminException("사용 기한은 받은 날부터 며칠 또는 정한 날짜 중 하나로 설정해 주십시오.");
		}
		if (in.validDays() != null && (in.validDays() < 1 || in.validDays() > 365)) {
			throw new AdminException("사용 가능 일수는 1~365일로 입력해 주십시오.");
		}
		c.setValidDays(in.validDays());
		c.setValidEndAt(in.validEndAt());
		if (c.getValidEndAt() != null && !c.getValidEndAt().isAfter(now())) {
			throw new AdminException("사용 종료일시는 현재 시각 이후로 지정해야 합니다.");
		}
		period(c, oldEnd);
	}

	/** 발급 종료일시: 시작 뒤, 바꿨으면 지금 뒤, 사용 종료일시보다 늦지 않게 */
	private void period(Coupon c, LocalDateTime oldEnd) {
		LocalDateTime end = c.getIssueEndAt();
		if (c.getValidEndAt() != null && !c.getIssueStartAt().isBefore(c.getValidEndAt())) {
			throw new AdminException("사용 종료일시는 발급 시작일시보다 뒤여야 합니다.");
		}
		if (end == null) {
			return;
		}
		if (!end.isAfter(c.getIssueStartAt())) {
			throw new AdminException("발급 종료일시는 시작일시보다 뒤여야 합니다.");
		}
		if (!end.equals(oldEnd) && !end.isAfter(now())) {
			throw new AdminException("발급 종료일시는 현재 시각 이후로 지정해야 합니다. 즉시 종료하려면 발급 종료를 선택해 주십시오.");
		}
		if (c.getValidEndAt() != null && end.isAfter(c.getValidEndAt())) {
			throw new AdminException("발급 종료일시가 사용 종료일시보다 늦을 수 없습니다.");
		}
	}

	private void targets(Coupon c, List<TargetInput> in, AdminPrincipal me) {
		List<TargetInput> list = in == null ? List.of() : in;
		if (list.size() > MAX_TARGETS) {
			throw new AdminException("적용 대상은 " + MAX_TARGETS + "개까지 정할 수 있습니다.");
		}
		Set<String> categories = new HashSet<>();
		mapper.findCategories().forEach(x -> categories.add(x.code()));
		Set<String> seen = new HashSet<>();
		int no = 1;
		for (TargetInput t : list) {
			String category = t == null ? null : blank(t.categoryCode());
			String product = t == null ? null : blank(t.productCode());
			if ((category == null) == (product == null)) {
				throw new AdminException("적용 대상마다 카테고리나 상품 하나를 선택해 주십시오.");
			}
			if (category != null && !categories.contains(category)) {
				throw new AdminException("적용 대상 카테고리를 다시 선택해 주십시오.");
			}
			if (product != null) {
				String brand = mapper.findProductBrand(product);
				if (brand == null) {
					throw new AdminException("없는 상품 코드입니다: " + product);
				}
				if (c.getBrandId() != null && !c.getBrandId().equals(brand)) {
					throw new AdminException("이 브랜드의 상품이 아닙니다: " + product);
				}
			}
			if (!seen.add(category + "|" + product)) {
				throw new AdminException("같은 적용 대상이 두 번 있습니다.");
			}
			CouponTarget row = new CouponTarget();
			row.setCouponCode(c.getCouponCode());
			row.setTargetNo(no++);
			row.setCategoryCode(category);
			row.setProductCode(product);
			row.setIsExcluded(Boolean.TRUE.equals(t.excluded()) ? "Y" : "N");
			row.setCreatedBy(me.actor());
			row.setUpdatedBy(me.actor());
			mapper.insertTarget(row);
		}
	}

	// ---------------------------------------------------------------- 회원에게 지급 · 회수

	/** 운영자 지급 쿠폰을 회원들에게 한 장씩. 줄 수 없는 회원은 건너뛰고 이유를 돌려줌 */
	@Transactional
	public AdminCouponView.Given give(AdminPrincipal me, String code, List<String> memberIds, String reason) {
		String why = AdminAccountService.text(reason, 200, "지급 사유");
		Set<String> ids = new TreeSet<>(); // 늘 같은 순서로 잠금
		for (String id : memberIds == null ? List.<String>of() : memberIds) {
			if (id != null && !id.isBlank()) {
				ids.add(id.strip().toLowerCase());
			}
		}
		if (ids.isEmpty() || ids.size() > MAX_MEMBERS) {
			throw new AdminException("회원 아이디를 1~" + MAX_MEMBERS + "명까지 입력해 주십시오.");
		}
		Coupon c = found(mapper.findCoupon(code));
		if (!"ADMIN".equals(c.getIssueType())) {
			throw new AdminException("발급 방식이 운영자 지급인 쿠폰만 줄 수 있습니다.");
		}
		List<AdminCouponView.Failed> failed = new ArrayList<>();
		issueService.issueByAdmin(code, ids, me.actor()).forEach((id, problem) -> {
			if (problem == null) {
				loginService.logAccess(me, "UPDATE", id, null, "쿠폰 지급 " + code + ". 사유: " + why);
			} else {
				failed.add(new AdminCouponView.Failed(id, problem));
			}
		});
		int count = ids.size() - failed.size();
		return new AdminCouponView.Given(count, failed, count + "명에게 지급했습니다." + (failed.isEmpty() ? "" : " " + failed.size() + "명은 지급하지 못했습니다."));
	}

	/** 한 회원이 받은 이 쿠폰 (없는 회원도 빈 목록) */
	@Transactional(readOnly = true)
	public AdminCouponView.HeldBy held(String code, String memberId) {
		found(mapper.findCoupon(code));
		String id = AdminAccountService.text(memberId, 20, "회원 아이디").toLowerCase();
		return new AdminCouponView.HeldBy(id, mapper.findHeld(id, code));
	}

	/** 아직 쓰지 않은 쿠폰만 회수. 회수한 쿠폰도 회원당 발급 수에 들어감 */
	@Transactional
	public String revoke(AdminPrincipal me, String code, String memberId, Integer no, String reason) {
		String why = AdminAccountService.text(reason, 200, "회수 사유");
		String id = AdminAccountService.text(memberId, 20, "회원 아이디").toLowerCase();
		if (no == null || mapper.revoke(id, no, code, now(), me.actor()) == 0) {
			throw new AdminException("미사용 쿠폰만 회수할 수 있습니다.");
		}
		loginService.logAccess(me, "UPDATE", id, null, "쿠폰 회수 " + code + ". 사유: " + why);
		return "쿠폰을 회수했습니다.";
	}

	// ---------------------------------------------------------------- 도우미

	private LocalDateTime now() {
		return LocalDateTime.now(clock).withNano(0);
	}

	private static Coupon found(Coupon c) {
		if (c == null) {
			throw new AdminException.NotFound();
		}
		return c;
	}

	private static void need(CouponInput in) {
		if (in == null) {
			throw new AdminException("쿠폰 정보를 입력해 주십시오.");
		}
	}

	private static void save(Runnable r) {
		try {
			r.run();
		} catch (DuplicateKeyException e) {
			throw new AdminException(String.valueOf(e.getMessage()).contains("uk_coupon_promo_code") ? "이미 사용 중인 쿠폰 번호입니다."
					: "다른 운영자가 동시에 쿠폰을 만들었습니다. 다시 저장해 주십시오.");
		}
	}

	private static String blank(String s) {
		return s == null || s.isBlank() ? null : s.strip();
	}

	private static String one(String v, Set<String> allowed, String label) {
		if (v == null || !allowed.contains(v)) {
			throw new AdminException(label + "을(를) 선택해 주십시오.");
		}
		return v;
	}

	private static Integer limit(Integer v) {
		if (v != null && (v < 1 || v > 1_000_000)) {
			throw new AdminException("총 발급 수량은 1~1,000,000장으로 입력하거나 공란으로 두십시오.");
		}
		return v;
	}

	private static Integer perMember(Integer v) {
		if (v == null || v < 1 || v > 10) {
			throw new AdminException("회원당 발급 수는 1~10장으로 입력해 주십시오.");
		}
		return v;
	}
}
