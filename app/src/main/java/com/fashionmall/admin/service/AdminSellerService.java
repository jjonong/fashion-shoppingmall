package com.fashionmall.admin.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.admin.dto.AdminSellerView;
import com.fashionmall.admin.mapper.AdminSellerMapper;
import com.fashionmall.admin.web.AdminPrincipal;
import com.fashionmall.brand.mapper.SettlementMapper;
import com.fashionmall.brand.service.SettlementService;
import com.fashionmall.common.practice.PracticeAccount;
import com.fashionmall.payment.pg.TossCodes;

/**
 * 운영자 입점사 관리와 정산 처리. 금액 계산과 정산 상태 규칙은 {@link SettlementService}가 맡고, 여기서는 목록·입점사 상태·접속 기록을 맡는다.
 * 정산에는 상태 이력 표가 없어 누가 지급·보류·조정했는지는 운영자 접속 기록(UPDATE)에 남긴다.
 */
@Service
public class AdminSellerService {

	/** 입점사 거래 정지로 함께 멈춘 브랜드의 이력 사유: 재개할 때 이 사유로 멈춘 브랜드만 되살림 */
	static final String PAUSE_REASON = "입점사 거래 정지";
	private static final int PAGE_SIZE = 20;
	private static final Set<String> SELLER_STATUS = Set.of("ACTIVE", "SUSPENDED", "TERMINATED");
	private static final Set<String> SHEET_STATUS = Set.of("CALCULATED", "CONFIRMED", "PAID", "HELD");
	private static final Map<String, String> SELLER_TEXT = Map.of("ACTIVE", "거래 재개", "SUSPENDED", "거래 정지", "TERMINATED", "계약 해지");
	private static final Map<String, String> BRAND_TEXT = Map.of("ACTIVE", "운영 재개", "PAUSED", "일시 중지", "CLOSED", "퇴점");

	private final AdminSellerMapper mapper;
	private final SettlementMapper settlementMapper;
	private final SettlementService settlements;
	private final AdminLoginService loginService;
	private final Clock clock;

	private final PracticeAccount practice;

	public AdminSellerService(AdminSellerMapper mapper, SettlementMapper settlementMapper, SettlementService settlements,
			AdminLoginService loginService, Clock clock, PracticeAccount practice) {
		this.practice = practice;
		this.mapper = mapper;
		this.settlementMapper = settlementMapper;
		this.settlements = settlements;
		this.loginService = loginService;
		this.clock = clock;
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock).withNano(0);
	}

	// ---------------------------------------------------------------- 입점사

	@Transactional(readOnly = true)
	public List<AdminSellerView.SellerItem> sellers(String q, String status) {
		Map<String, List<AdminSellerView.BrandMark>> marks = mapper.findMarks().stream()
				.collect(Collectors.groupingBy(AdminSellerView.BrandMark::sellerId));
		return mapper.findSellers(q == null || q.isBlank() ? null : q.strip(), status != null && SELLER_STATUS.contains(status) ? status : null,
				LocalDate.now(clock)).stream().map(s -> new AdminSellerView.SellerItem(s, marks.getOrDefault(s.sellerId(), List.of()))).toList();
	}

	@Transactional(readOnly = true)
	public AdminSellerView.Detail seller(String sellerId) {
		AdminSellerView.Seller s = find(sellerId);
		String id = s.sellerId();
		return new AdminSellerView.Detail(s, settlementMapper.settles(id), mapper.findBrands(id),
				mapper.findUsers(id).stream().map(u -> new AdminSellerView.User(u.brandUserId(), u.brandUserName(),
						AdminMemberService.maskEmail(u.email()), u.roleType(), u.status(), u.lastLoginAt())).toList(),
				settlementMapper.findCommissions(id), settlements.accountOf(id), mapper.findHistories(id), mapper.findSheets(null, null, id, 12, 0),
				new TreeMap<>(TossCodes.BANK_NAMES), mapper.countUnfinished(id, null));
	}

	/** 거래 정지(브랜드도 함께 일시 중지)·재개·계약 해지(되돌릴 수 없음) */
	@Transactional
	public String changeStatus(AdminPrincipal me, String sellerId, String status, String reason) {
		String id = find(sellerId).sellerId();
		String why = AdminAccountService.text(reason, 200, "사유");
		String prev = settlementMapper.lockSeller(id);
		boolean allowed = switch (status == null ? "" : status) {
		case "ACTIVE" -> "SUSPENDED".equals(prev);
		case "SUSPENDED" -> "ACTIVE".equals(prev);
		case "TERMINATED" -> !"TERMINATED".equals(prev);
		default -> false;
		};
		if (!allowed) {
			throw new AdminException("현재 상태에서는 처리할 수 없습니다.");
		}
		boolean end = "TERMINATED".equals(status);
		if (end) {
			if (practice.enabled() && practice.sellerId().equals(id)) {
				throw new AdminException("실습용 계정이 쓰는 입점사라 계약을 해지할 수 없습니다.");
			}
			checkFinished(id, null, "계약을 해지할");
		}
		LocalDateTime now = now();
		mapper.updateSellerStatus(id, status, end ? now : null, me.actor());
		mapper.insertSellerHistory(id, prev, status, why, me.actor());
		if ("ACTIVE".equals(status)) {
			for (String brandId : mapper.findPausedBy(id, PAUSE_REASON)) {
				changeBrand(brandId, "PAUSED", "ACTIVE", "SYSTEM", "입점사 거래 재개", "SYSTEM");
			}
		} else {
			for (AdminSellerView.Brand b : mapper.findBrands(id)) {
				String brandStatus = mapper.lockBrand(id, b.brandId());
				if (end ? !"CLOSED".equals(brandStatus) : "ACTIVE".equals(brandStatus)) {
					changeBrand(b.brandId(), brandStatus, end ? "CLOSED" : "PAUSED", "SYSTEM", end ? "입점사 계약 해지" : PAUSE_REASON, "SYSTEM");
				}
			}
		}
		if (end) {
			mapper.retireUsers(id, now, me.actor());
			mapper.revokeUserSessions(id, now, me.actor());
			for (String ym : mapper.findUnpaidMonths(id)) { // 확정할 대표 관리자가 없어짐: 운영자가 확인하고 보류를 풀면 확정
				settlements.hold(id, ym, "입점사 계약 해지", me.actor());
			}
		}
		loginService.logAccess(me, "UPDATE", null, null, "입점사 " + SELLER_TEXT.get(status) + " " + id);
		return SELLER_TEXT.get(status) + " 처리했습니다.";
	}

	/** 브랜드 하나만 일시 중지·재개·퇴점 */
	@Transactional
	public String changeBrandStatus(AdminPrincipal me, String sellerId, String brandId, String status, String reason) {
		String id = find(sellerId).sellerId();
		String why = AdminAccountService.text(reason, 200, "사유");
		String sellerStatus = settlementMapper.lockSeller(id);
		String prev = mapper.lockBrand(id, brandId);
		if (prev == null) {
			throw new AdminException.NotFound();
		}
		if (status == null || !BRAND_TEXT.containsKey(status) || status.equals(prev) || "CLOSED".equals(prev)) {
			throw new AdminException("현재 상태에서는 처리할 수 없습니다.");
		}
		if ("ACTIVE".equals(status) && !"ACTIVE".equals(sellerStatus)) {
			throw new AdminException("입점사가 거래 정지 중이라 브랜드를 운영할 수 없습니다.");
		}
		if ("ACTIVE".equals(status) && find(id).contractStartDate().isAfter(LocalDate.now(clock))) {
			throw new AdminException("계약 시작일(" + find(id).contractStartDate() + ")부터 운영할 수 있습니다.");
		}
		if ("CLOSED".equals(status)) {
			checkFinished(id, brandId, "퇴점할");
		}
		changeBrand(brandId, prev, status, "ADMIN", why, me.actor());
		loginService.logAccess(me, "UPDATE", null, null, "브랜드 " + BRAND_TEXT.get(status) + " " + brandId);
		return BRAND_TEXT.get(status) + " 처리했습니다.";
	}

	private void changeBrand(String brandId, String prev, String status, String actorType, String reason, String actor) {
		mapper.updateBrandStatus(brandId, status, "CLOSED".equals(status) ? now() : null, actor);
		mapper.insertBrandHistory(brandId, prev, status, actorType, reason, actor);
	}

	private void checkFinished(String sellerId, String brandId, String what) {
		int n = mapper.countUnfinished(sellerId, brandId);
		if (n > 0) {
			throw new AdminException("끝나지 않은 주문 상품과 반품·교환이 " + n + "건 있어 " + what + " 수 없습니다. 신규 주문을 차단하고(정지·일시 중지) 기존 주문이 모두 완료된 후 처리해 주십시오.");
		}
	}

	/** 수수료율은 고치지 않고 적용 시작일을 정해 추가. 아직 시작하지 않은 날짜면 다시 저장해 고칠 수 있음 */
	@Transactional
	public void saveCommission(AdminPrincipal me, String sellerId, LocalDate from, BigDecimal rate, String reason) {
		String id = find(sellerId).sellerId();
		String why = AdminAccountService.text(reason, 200, "사유");
		LocalDate today = LocalDate.now(clock);
		if (from == null || !from.isAfter(today) || from.isAfter(today.plusYears(1))) {
			throw new AdminException("적용 시작일은 내일부터 1년 안으로 설정해 주십시오.");
		}
		checkRate(rate);
		if ("TERMINATED".equals(settlementMapper.lockSeller(id))) {
			throw new AdminException("계약이 끝난 입점사입니다.");
		}
		mapper.saveCommission(id, from, rate, why, me.actor());
		loginService.logAccess(me, "UPDATE", null, null, "입점사 수수료율 " + id + " " + from + "부터 " + rate + "%");
	}

	static void checkRate(BigDecimal rate) {
		if (rate == null || rate.signum() < 0 || rate.compareTo(BigDecimal.valueOf(100)) > 0 || rate.stripTrailingZeros().scale() > 2) {
			throw new AdminException("수수료율은 0~100%, 소수 둘째 자리까지 입력해 주십시오.");
		}
	}

	@Transactional
	public void saveAccount(AdminPrincipal me, String sellerId, String bankCode, String accountNo, String holder) {
		String id = find(sellerId).sellerId();
		settlements.saveAccount(id, bankCode, accountNo, holder, me.actor());
		loginService.logAccess(me, "UPDATE", null, null, "입점사 정산 계좌 변경 " + id);
	}

	private AdminSellerView.Seller find(String sellerId) {
		AdminSellerView.Seller s = mapper.findSeller(sellerId);
		if (s == null) {
			throw new AdminException.NotFound();
		}
		return s;
	}

	// ---------------------------------------------------------------- 정산

	@Transactional(readOnly = true)
	public AdminSellerView.SettlementPage settlements(String ym, String status, int page) {
		String month = ym != null && ym.matches("\\d{6}") ? ym : null;
		String st = status != null && SHEET_STATUS.contains(status) ? status : null;
		AdminSellerView.SheetSum sum = mapper.sumSheets(month, st, null);
		int pages = Math.max(1, (sum.count() + PAGE_SIZE - 1) / PAGE_SIZE);
		int p = Math.min(Math.max(page, 1), pages);
		return new AdminSellerView.SettlementPage(mapper.findSheets(month, st, null, PAGE_SIZE, (p - 1) * PAGE_SIZE), sum.count(), sum.total(), p, pages,
				mapper.findMonths(), LocalDate.now(clock));
	}

	@Transactional(readOnly = true)
	public AdminSellerView.SettlementDetail settlement(String sellerId, String ym) {
		AdminSellerView.Seller s = find(sellerId);
		var data = settlements.adminPage(s.sellerId(), ym);
		AdminSellerView.LastChange c = mapper.findSheetChange(s.sellerId(), ym);
		return new AdminSellerView.SettlementDetail(s, data, mapper.findBrands(s.sellerId()).stream().filter(b -> !"OWN".equals(b.brandType())).toList(),
				c.updatedBy(), c.updatedAt());
	}

	@Transactional
	public String pay(AdminPrincipal me, String sellerId, String ym, Long amount) {
		long paid = settlements.pay(sellerId, ym, amount, me.actor());
		log(me, "정산 지급", sellerId, ym, String.format("%,d원", paid));
		return String.format("%,d원 지급을 기록했습니다.", paid);
	}

	@Transactional
	public String hold(AdminPrincipal me, String sellerId, String ym, String reason) {
		String why = AdminAccountService.text(reason, 200, "보류 사유");
		settlements.hold(sellerId, ym, why, me.actor());
		log(me, "정산 보류", sellerId, ym, why);
		return "지급을 보류했습니다.";
	}

	@Transactional
	public String release(AdminPrincipal me, String sellerId, String ym) {
		String done = settlements.release(sellerId, ym, me.actor());
		log(me, "정산 보류 해제", sellerId, ym, "");
		return done;
	}

	@Transactional
	public String adjust(AdminPrincipal me, String sellerId, String ym, String brandId, Long amount, String reason) {
		String why = AdminAccountService.text(reason, 200, "조정 사유");
		settlements.adjust(sellerId, ym, brandId, amount, why, me.actor());
		log(me, "정산 조정", sellerId, ym, String.format("%+,d원 %s", amount, why));
		return "조정했습니다.";
	}

	@Transactional
	public String taxInvoice(AdminPrincipal me, String sellerId, String ym, String no) {
		settlements.saveTaxInvoice(sellerId, ym, no, me.actor());
		log(me, "세금계산서 승인번호", sellerId, ym, no.strip());
		return "세금계산서 승인번호를 저장했습니다.";
	}

	/** 이체할 때 쓸 계좌번호 전체 (열람 기록) */
	@Transactional
	public String accountNo(AdminPrincipal me, String sellerId) {
		String no = settlements.accountNo(sellerId);
		loginService.logAccess(me, "VIEW", null, null, "입점사 정산 계좌번호 조회 " + sellerId);
		return no;
	}

	@Transactional
	public String verifyAccount(AdminPrincipal me, String sellerId) {
		settlements.verifyAccount(sellerId, me.actor());
		loginService.logAccess(me, "UPDATE", null, null, "정산 계좌 예금주 확인 " + sellerId);
		return "예금주를 확인했습니다.";
	}

	private void log(AdminPrincipal me, String what, String sellerId, String ym, String detail) {
		loginService.logAccess(me, "UPDATE", null, null, (what + " " + sellerId + " " + ym + " " + detail).strip());
	}
}
