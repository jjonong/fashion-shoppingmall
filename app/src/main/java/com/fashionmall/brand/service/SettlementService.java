package com.fashionmall.brand.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.ToLongFunction;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.brand.dto.PartnerClaimView;
import com.fashionmall.brand.dto.SettlementRows;
import com.fashionmall.brand.dto.SettlementView;
import com.fashionmall.brand.mapper.SettlementMapper;
import com.fashionmall.brand.web.PartnerUser;
import com.fashionmall.common.crypto.PersonalDataCrypto;
import com.fashionmall.order.service.OrderCancelRequestService;
import com.fashionmall.payment.pg.TossCodes;

/**
 * 정산: 입점사마다 한 달에 한 장.
 * <ol>
 * <li>집계: 지난달까지 구매 확정된 판매 + 상품이 모두 끝난 주문의 배송비 + 끝난 반품·교환 배송비 중 아직 정산하지 않은 것
 * ({@link SettlementJob}). 앞달에서 빠진 것이 있으면 다음 집계에 들어감
 * <li>확정: 대표 관리자가 확인
 * <li>지급: 운영자가 정산 계좌로 이체한 뒤 지급 완료로 바꾸고 계좌를 정산서에 남김
 * </ol>
 * 이미 정산한 판매가 환불되면(구매 확정 뒤 판매자 사유 반품) 환불이 끝난 달에 − 줄로 빼고, 정산 금액이 0원보다 적으면 다음 정산에 조정으로 넘김.
 * 수수료 = 할인 전 상품 금액 × 주문 때 수수료율(원 미만 버림), 부가세 10%. 쿠폰은 브랜드가 부담한 금액만 뺌.
 */
@Service
public class SettlementService {

	private static final DateTimeFormatter YM = DateTimeFormatter.ofPattern("yyyyMM");
	private static final String SYSTEM = "SYSTEM";
	private static final long MAX_ADJUST = 100_000_000;
	private static final Map<String, String> STATUS = Map.of("OPEN", "집계 중", "CALCULATED", "확인 대기", "CONFIRMED", "확정", "PAID", "지급 완료",
			"HELD", "보류");
	private static final Map<String, String> TYPE = Map.of("SALE", "판매", "REFUND", "정산 후 환불", "SHIPPING", "배송비", "CLAIM_FEE", "반품·교환 배송비",
			"ADJUST", "조정");

	private final SettlementMapper mapper;
	private final PersonalDataCrypto crypto;
	private final Clock clock;

	private final PartnerLoginService loginService;

	public SettlementService(SettlementMapper mapper, PersonalDataCrypto crypto, Clock clock, PartnerLoginService loginService) {
		this.loginService = loginService;
		this.mapper = mapper;
		this.crypto = crypto;
		this.clock = clock;
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock).withNano(0);
	}

	// ---------------------------------------------------------------- 집계

	/** 지난달 정산서가 아직 없는 입점사 */
	@Transactional(readOnly = true)
	public List<String> pendingSellers() {
		return mapper.findSellersWithout(lastMonth().format(YM));
	}

	public YearMonth lastMonth() {
		return YearMonth.now(clock).minusMonths(1);
	}

	/**
	 * 한 입점사의 한 달 정산서를 만듦. 정산할 것이 없거나 이미 있으면 만들지 않음.
	 * 거래 정지·해지이거나 정산 계좌가 없거나 예금주 확인 전이면 보류로.
	 */
	@Transactional
	public boolean calculate(String sellerId, YearMonth month) {
		if (!month.isBefore(YearMonth.now(clock))) {
			throw new IllegalArgumentException("끝난 달만 정산합니다: " + month);
		}
		String sellerStatus = mapper.lockSeller(sellerId);
		String ym = month.format(YM);
		if (sellerStatus == null || !mapper.settles(sellerId) || mapper.lockSheet(sellerId, ym) != null) {
			return false;
		}
		List<SettlementRows.Line> lines = collect(sellerId, month);
		if (lines.stream().allMatch(l -> "ADJUST".equals(l.settleItemType()))) { // 넘어온 금액만 있으면 다음에 정산할 것이 생길 때까지 둠
			return false;
		}
		SettlementRows.Account account = mapper.findAccount(sellerId);
		String hold = !"ACTIVE".equals(sellerStatus) ? "입점사 거래 정지"
				: account == null ? "정산 계좌 미등록" : account.settleHolderVerifiedAt() == null ? "정산 계좌 예금주 확인 전" : null;
		mapper.insertSheet(sum(sellerId, month, lines, hold == null ? "CALCULATED" : "HELD", hold), SYSTEM);
		int no = 1;
		for (SettlementRows.Line l : lines) {
			mapper.insertLine(sellerId, ym, no++, l, SYSTEM);
		}
		return true;
	}

	/** 이 달 끝까지 정산할 줄 (저장하지 않음) */
	private List<SettlementRows.Line> collect(String sellerId, YearMonth month) {
		LocalDateTime to = month.plusMonths(1).atDay(1).atStartOfDay();
		List<SettlementRows.Line> out = new ArrayList<>();
		for (SettlementRows.Sale s : mapper.findSales(sellerId, to)) {
			int q = s.quantity() - s.cancelledQty();
			if (q <= 0) {
				continue;
			}
			long amount = s.unitPrice() * q;
			long burden = s.burden() - OrderCancelRequestService.share(s.burden(), s.cancelledQty(), s.quantity());
			long commission = BigDecimal.valueOf(amount).multiply(s.commissionRate()).divide(BigDecimal.valueOf(100), 0, RoundingMode.DOWN)
					.longValueExact();
			long vat = commission / 10;
			out.add(new SettlementRows.Line("SALE", s.brandId(), s.brandNameEn(), s.orderNo(), s.itemNo(), null, null, s.productName(), q,
					s.commissionRate(), amount, burden, commission, vat, 0, 0, amount - burden - commission - vat, null));
		}
		mapper.findShippingFees(sellerId, to).forEach(f -> out.add(fee("SHIPPING", f)));
		mapper.findClaimFees(sellerId, to).forEach(f -> out.add(fee("CLAIM_FEE", f)));
		for (SettlementRows.Refund r : mapper.findRefunds(sellerId, to)) {
			SettlementRows.Line l = refund(r);
			if (l != null) {
				out.add(l);
			}
		}
		SettlementRows.Carry prev = mapper.findPrevious(sellerId, month.format(YM));
		if (prev != null && prev.amount() < 0) {
			out.add(new SettlementRows.Line("ADJUST", prev.brandId(), prev.brandNameEn(), null, null, null, null, null, null, null, 0, 0, 0, 0, 0,
					prev.amount(), prev.amount(), prev.settleYm().substring(0, 4) + "년 " + Integer.parseInt(prev.settleYm().substring(4)) + "월 정산 부족분 이월"));
		}
		return out;
	}

	/**
	 * 정산 후 환불: 정산한 판매 줄을 환불 수량만큼 되돌림(− 금액). 몫은 누적 수량 비율의 차이라 나눠 환불해도 합계가 판매 줄과 같음.
	 *
	 * @return 정산하기 전에 이미 뺀 취소면 null
	 */
	private static SettlementRows.Line refund(SettlementRows.Refund r) {
		int before = r.orderQty() - r.settledQty(); // 정산 때 이미 뺀 수량
		int to = r.cancelledQty() - before;
		int from = Math.max(0, to - r.quantity());
		if (to <= from) {
			return null;
		}
		long amount = part(r.productAmount(), from, to, r.settledQty());
		long burden = part(r.burden(), from, to, r.settledQty());
		long commission = part(r.commission(), from, to, r.settledQty());
		long vat = part(r.vat(), from, to, r.settledQty());
		return new SettlementRows.Line("REFUND", r.brandId(), r.brandNameEn(), r.orderNo(), r.itemNo(), null, r.cancelPaymentNo(), r.productName(),
				to - from, r.commissionRate(), -amount, -burden, -commission, -vat, -r.shippingRefund(), 0,
				-(amount - burden - commission - vat) - r.shippingRefund(), null);
	}

	private static long part(long total, int from, int to, int qty) {
		return OrderCancelRequestService.share(total, to, qty) - OrderCancelRequestService.share(total, from, qty);
	}

	private static SettlementRows.Line fee(String type, SettlementRows.Fee f) {
		return new SettlementRows.Line(type, f.brandId(), f.brandNameEn(), f.orderNo(), null, f.claimNo(), null, null, null, null, 0, 0, 0, 0,
				f.amount(), 0, f.amount(), null);
	}

	private static SettlementRows.Sheet sum(String sellerId, YearMonth month, List<SettlementRows.Line> lines, String status, String hold) {
		return new SettlementRows.Sheet(sellerId, month.format(YM), total(lines, SettlementRows.Line::productAmount),
				total(lines, SettlementRows.Line::brandBurdenAmount), total(lines, SettlementRows.Line::commissionAmount),
				total(lines, SettlementRows.Line::commissionVatAmount), total(lines, SettlementRows.Line::shippingFee),
				total(lines, SettlementRows.Line::adjustAmount), total(lines, SettlementRows.Line::settleAmount), status, null, hold,
				payDueDate(month), null, null, null, null, null);
	}

	private static long total(List<SettlementRows.Line> lines, ToLongFunction<SettlementRows.Line> f) {
		return lines.stream().mapToLong(f).sum();
	}

	/** 다음 달 10일, 주말이면 다음 월요일 (공휴일은 보지 않음) */
	static LocalDate payDueDate(YearMonth month) {
		LocalDate d = month.plusMonths(1).atDay(10);
		while (d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY) {
			d = d.plusDays(1);
		}
		return d;
	}

	// ---------------------------------------------------------------- 화면

	/** @param ym 볼 달 (없거나 틀리면 가장 최근 정산서, 정산서가 없으면 이번 달 예상) */
	@Transactional(readOnly = true)
	public SettlementView.Page page(PartnerUser user, String ym) {
		requireMaster(user);
		String seller = user.sellerId();
		List<SettlementRows.Commission> commissions = mapper.findCommissions(seller);
		if (!mapper.settles(seller)) {
			return new SettlementView.Page(false, List.of(), null, null, commissions);
		}
		List<SettlementRows.Sheet> sheets = mapper.findSheets(seller);
		YearMonth thisMonth = YearMonth.now(clock);
		String open = thisMonth.format(YM);
		List<SettlementView.Month> months = new ArrayList<>();
		months.add(new SettlementView.Month(open, STATUS.get("OPEN")));
		sheets.forEach(s -> months.add(new SettlementView.Month(s.settleYm(), STATUS.get(s.status()))));

		SettlementRows.Sheet chosen = open.equals(ym) ? null
				: sheets.stream().filter(s -> s.settleYm().equals(ym)).findFirst().orElse(sheets.isEmpty() ? null : sheets.get(0));
		List<SettlementRows.Line> lines = chosen == null ? collect(seller, thisMonth) : mapper.findLines(seller, chosen.settleYm());
		SettlementRows.Sheet s = chosen == null ? sum(seller, thisMonth, lines, "OPEN", null) : chosen;
		return new SettlementView.Page(true, months, sheet(s, lines), account(mapper.findAccount(seller)), commissions);
	}

	private SettlementView.Sheet sheet(SettlementRows.Sheet s, List<SettlementRows.Line> rows) {
		List<SettlementView.Line> lines = new ArrayList<>();
		for (SettlementRows.Line l : rows) {
			String target = l.orderNo() == null ? null
					: l.orderNo() + (l.itemNo() != null ? "-" + l.itemNo() : l.claimNo() != null ? " 신청 " + l.claimNo() : "");
			lines.add(new SettlementView.Line(lines.size() + 1, l.settleItemType(), TYPE.getOrDefault(l.settleItemType(), l.settleItemType()),
					l.brandId(), l.brandNameEn(), target, l.productName(), l.quantity(), l.commissionRate(), l.productAmount(),
					l.brandBurdenAmount(), l.commissionAmount(), l.commissionVatAmount(), l.shippingFee(), l.adjustAmount(), l.settleAmount(),
					l.reason()));
		}
		String paidTo = s.bankCode() == null ? null
				: bank(s.bankCode()) + " " + mask(s.settleAccountNoEnc()) + " · " + s.settleAccountHolder();
		return new SettlementView.Sheet(s.settleYm(), s.status(), STATUS.get(s.status()), s.productAmount(), s.brandBurdenAmount(),
				s.commissionAmount(), s.commissionVatAmount(), s.shippingFee(), s.adjustAmount(), s.settleAmount(), s.settleConfirmedAt(),
				s.holdReason(), s.payDueDate(), s.payoutAt(), paidTo, s.taxInvoiceNo(), lines);
	}

	private SettlementView.Account account(SettlementRows.Account a) {
		return a == null ? null
				: new SettlementView.Account(bank(a.bankCode()), mask(a.settleAccountNoEnc()), a.settleAccountHolder(), a.settleHolderVerifiedAt());
	}

	private static String bank(String code) {
		return TossCodes.BANK_NAMES.getOrDefault(code, code);
	}

	/** 계좌번호는 뒤 4자리만 */
	private String mask(String enc) {
		try {
			String no = crypto.decrypt(enc).replaceAll("[^0-9]", "");
			return no.length() <= 4 ? "****" : "*".repeat(no.length() - 4) + no.substring(no.length() - 4);
		} catch (RuntimeException e) {
			return "****(예시 데이터)"; // 기초 데이터의 가짜 암호문
		}
	}

	// ---------------------------------------------------------------- 확정

	/** 대표 관리자가 정산서를 확인해 확정 */
	@Transactional
	public PartnerClaimView.Done confirm(PartnerUser user, String ym) {
		SettlementRows.Sheet s = lock(user, ym);
		if (!"CALCULATED".equals(s.status())) {
			throw new PartnerException("HELD".equals(s.status()) ? "보류된 정산은 확정할 수 없습니다. 보류 사유를 확인해 주십시오." : "이미 확정한 정산입니다.");
		}
		mapper.confirm(user.sellerId(), ym, now(), user.actor());
		loginService.logUpdate(user, null, "정산 확정 " + ym);
		return new PartnerClaimView.Done(String.format("정산을 확정했습니다. 지급 예정일은 %s입니다.", s.payDueDate()));
	}

	// ---------------------------------------------------------------- 운영자 (admin 패키지가 권한 확인·접속 기록을 맡음)

	/** 운영자가 보는 정산서 한 장과 정산 계좌 */
	@Transactional(readOnly = true)
	public SettlementView.Page adminPage(String sellerId, String ym) {
		SettlementRows.Sheet s = mapper.findSheets(sellerId).stream().filter(x -> x.settleYm().equals(ym)).findFirst()
				.orElseThrow(PartnerException.NotFound::new);
		return new SettlementView.Page(true, List.of(), sheet(s, mapper.findLines(sellerId, ym)), account(mapper.findAccount(sellerId)),
				mapper.findCommissions(sellerId));
	}

	/**
	 * 정산 계좌로 이체한 뒤 지급 완료로. 지금 정산 계좌를 정산서에 복사해 남김.
	 *
	 * @param amount 운영자가 화면에서 보고 이체한 금액 (그 사이 금액이 바뀌었으면 막음)
	 */
	@Transactional
	public long pay(String sellerId, String ym, Long amount, String actor) {
		SettlementRows.Sheet s = lock(sellerId, ym);
		if (!"CONFIRMED".equals(s.status())) {
			throw new PartnerException("확정한 정산만 지급할 수 있습니다.");
		}
		if (s.settleAmount() <= 0) {
			throw new PartnerException("지급할 금액이 없습니다. 정산 금액이 음수이면 다음 정산에서 차감합니다.");
		}
		if (amount == null || amount != s.settleAmount()) {
			throw new PartnerException("정산 금액이 화면과 다릅니다. 새로 고친 뒤 다시 확인해 주십시오.");
		}
		mapper.pay(sellerId, ym, verifiedAccount(sellerId), now(), actor);
		return s.settleAmount();
	}

	/** 지급을 멈춤 (사유는 브랜드에게도 보임) */
	@Transactional
	public void hold(String sellerId, String ym, String reason, String actor) {
		SettlementRows.Sheet s = lock(sellerId, ym);
		if (!"CALCULATED".equals(s.status()) && !"CONFIRMED".equals(s.status())) {
			throw new PartnerException("HELD".equals(s.status()) ? "이미 보류 중입니다." : "지급한 정산은 보류할 수 없습니다.");
		}
		mapper.changeStatus(sellerId, ym, "HELD", null, reason, actor);
	}

	/** 보류를 풀면 대표 관리자가 (다시) 확정. 계약이 끝나 대표 관리자가 없는 입점사는 바로 확정으로 */
	@Transactional
	public String release(String sellerId, String ym, String actor) {
		String sellerStatus = mapper.lockSeller(sellerId);
		SettlementRows.Sheet s = lock(sellerId, ym);
		if (!"HELD".equals(s.status())) {
			throw new PartnerException("보류 중인 정산이 아닙니다.");
		}
		if ("SUSPENDED".equals(sellerStatus)) {
			throw new PartnerException("거래 정지 중인 입점사입니다. 거래를 재개한 뒤 보류를 해제해 주십시오.");
		}
		verifiedAccount(sellerId);
		boolean ended = "TERMINATED".equals(sellerStatus);
		mapper.changeStatus(sellerId, ym, ended ? "CONFIRMED" : "CALCULATED", ended ? now() : null, null, actor);
		return ended ? "보류 해제 후 정산을 확정했습니다. 계약이 종료된 입점사는 대표 관리자 확인 절차가 생략됩니다." : "보류를 해제했습니다. 대표 관리자가 확정하면 지급할 수 있습니다.";
	}

	/** 조정 줄 추가(±). 확정 전이나 보류 중일 때만: 대표 관리자가 확인한 금액을 몰래 바꾸지 않게 */
	@Transactional
	public void adjust(String sellerId, String ym, String brandId, Long amount, String reason, String actor) {
		SettlementRows.Sheet s = lock(sellerId, ym);
		if (!"CALCULATED".equals(s.status()) && !"HELD".equals(s.status())) {
			throw new PartnerException("PAID".equals(s.status()) ? "지급한 정산은 조정할 수 없습니다. 다음 정산에서 조설정해 주십시오." : "확정한 정산은 먼저 보류한 뒤 조설정해 주십시오.");
		}
		if (amount == null || amount == 0 || Math.abs(amount) > MAX_ADJUST) {
			throw new PartnerException(String.format("조정 금액은 0원이 아닌 ±%,d원 이내로 입력해 주십시오.", MAX_ADJUST));
		}
		String brandName = mapper.findSettledBrand(sellerId, brandId);
		if (brandName == null) {
			throw new PartnerException("브랜드를 선택해 주십시오.");
		}
		if (s.settleAmount() + amount < 0 && mapper.existsAfter(sellerId, ym)) {
			throw new PartnerException("다음 달 정산서가 이미 생성되어 정산 금액을 음수로 변경할 수 없습니다. 다음 달 정산에서 조설정해 주십시오.");
		}
		mapper.insertLine(sellerId, ym, mapper.nextLineNo(sellerId, ym), new SettlementRows.Line("ADJUST", brandId, brandName, null, null, null, null,
				null, null, null, 0, 0, 0, 0, 0, amount, amount, reason), actor);
		mapper.addAdjust(sellerId, ym, amount, actor);
	}

	/** 수수료 세금계산서를 발행한 뒤 국세청 승인번호 기록 */
	@Transactional
	public void saveTaxInvoice(String sellerId, String ym, String no, String actor) {
		SettlementRows.Sheet s = lock(sellerId, ym);
		if (!"CONFIRMED".equals(s.status()) && !"PAID".equals(s.status())) {
			throw new PartnerException("확정한 정산에만 세금계산서를 기록할 수 있습니다.");
		}
		String v = no == null ? "" : no.strip();
		if (!v.matches("\\d{8}-[0-9A-Za-z]{8}-[0-9A-Za-z]{8}")) {
			throw new PartnerException("승인번호는 20261210-41000012-00000101처럼 8자리씩 세 묶음으로 입력해 주십시오.");
		}
		mapper.updateTaxInvoice(sellerId, ym, v, actor);
	}

	/** 화면에 보일 정산 계좌 (없으면 null) */
	@Transactional(readOnly = true)
	public SettlementView.Account accountOf(String sellerId) {
		return account(mapper.findAccount(sellerId));
	}

	/** 이체할 계좌번호 전체 (예시 데이터의 가짜 암호문이면 null) */
	@Transactional(readOnly = true)
	public String accountNo(String sellerId) {
		SettlementRows.Account a = mapper.findAccount(sellerId);
		if (a == null) {
			throw new PartnerException("등록된 정산 계좌가 없습니다.");
		}
		try {
			return crypto.decrypt(a.settleAccountNoEnc());
		} catch (RuntimeException e) {
			return null;
		}
	}

	/** 정산 계좌 등록·변경: 예금주를 다시 확인하기 전까지 지급할 수 없음 */
	@Transactional
	public void saveAccount(String sellerId, String bankCode, String accountNo, String holder, String actor) {
		if (mapper.lockSeller(sellerId) == null) {
			throw new PartnerException.NotFound();
		}
		String no = accountNo == null ? "" : accountNo.replaceAll("[\\s-]", "");
		String name = holder == null ? "" : holder.strip();
		if (bankCode == null || !TossCodes.BANK_NAMES.containsKey(bankCode)) {
			throw new PartnerException("은행을 선택해 주십시오.");
		}
		if (!no.matches("\\d{8,16}")) {
			throw new PartnerException("계좌번호는 숫자 8~16자리로 입력해 주십시오.");
		}
		if (name.isEmpty() || name.length() > 50) {
			throw new PartnerException("예금주를 50자 이내로 입력해 주십시오.");
		}
		mapper.saveAccount(sellerId, bankCode, crypto.encrypt(no), name, actor);
	}

	/** 운영자가 통장 사본의 예금주와 사업자를 대조해 확인 */
	@Transactional
	public void verifyAccount(String sellerId, String actor) {
		if (mapper.verifyAccount(sellerId, now(), actor) == 0) {
			throw new PartnerException("확인할 정산 계좌가 없거나 이미 확인했습니다.");
		}
	}

	private SettlementRows.Account verifiedAccount(String sellerId) {
		SettlementRows.Account a = mapper.findAccount(sellerId);
		if (a == null || a.settleHolderVerifiedAt() == null) {
			throw new PartnerException(a == null ? "정산 계좌를 먼저 등록해 주십시오." : "정산 계좌의 예금주를 먼저 확인해 주십시오.");
		}
		return a;
	}

	private SettlementRows.Sheet lock(String sellerId, String ym) {
		SettlementRows.Sheet s = mapper.lockSheet(sellerId, ym);
		if (s == null) {
			throw new PartnerException.NotFound();
		}
		return s;
	}

	private SettlementRows.Sheet lock(PartnerUser user, String ym) {
		requireMaster(user);
		return lock(user.sellerId(), ym);
	}

	private static void requireMaster(PartnerUser user) {
		if (!user.master()) {
			throw new PartnerException.Forbidden("정산 내역은 대표 관리자만 조회할 수 있습니다.");
		}
	}
}
