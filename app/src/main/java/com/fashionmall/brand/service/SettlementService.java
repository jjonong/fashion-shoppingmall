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
 * <li>지급: 정산 계좌로 이체하고 계좌를 정산서에 남김 (운영자 페이지가 없어 연습용 버튼)
 * </ol>
 * 이미 정산한 판매가 환불되면(구매 확정 뒤 판매자 사유 반품) 환불이 끝난 달에 − 줄로 빼고, 정산 금액이 0원보다 적으면 다음 정산에 조정으로 넘김.
 * 수수료 = 할인 전 상품 금액 × 주문 때 수수료율(원 미만 버림), 부가세 10%. 쿠폰은 브랜드가 부담한 금액만 뺌.
 */
@Service
public class SettlementService {

	private static final DateTimeFormatter YM = DateTimeFormatter.ofPattern("yyyyMM");
	private static final String SYSTEM = "SYSTEM";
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

	// ---------------------------------------------------------------- 확정 · 지급

	/** 대표 관리자가 정산서를 확인해 확정 */
	@Transactional
	public PartnerClaimView.Done confirm(PartnerUser user, String ym) {
		SettlementRows.Sheet s = lock(user, ym);
		if (!"CALCULATED".equals(s.status())) {
			throw new PartnerException("HELD".equals(s.status()) ? "보류된 정산은 확정할 수 없습니다. 보류 사유를 확인해 주세요." : "이미 확정한 정산입니다.");
		}
		mapper.confirm(user.sellerId(), ym, now(), user.actor());
		loginService.logUpdate(user, null, "정산 확정 " + ym);
		return new PartnerClaimView.Done(String.format("정산을 확정했습니다. 지급 예정일은 %s입니다.", s.payDueDate()));
	}

	/** 연습용: 운영자의 정산금 이체 대신. 지금 정산 계좌를 정산서에 복사해 남김 */
	@Transactional
	public PartnerClaimView.Done demoPay(PartnerUser user, String ym) {
		SettlementRows.Sheet s = lock(user, ym);
		if (!"CONFIRMED".equals(s.status())) {
			throw new PartnerException("확정한 정산만 지급할 수 있습니다.");
		}
		if (s.settleAmount() <= 0) {
			throw new PartnerException("지급할 금액이 없습니다. 0원보다 적으면 다음 정산에서 뺍니다.");
		}
		SettlementRows.Account a = mapper.findAccount(user.sellerId());
		if (a == null || a.settleHolderVerifiedAt() == null) {
			throw new PartnerException("정산 계좌의 예금주를 확인하기 전이라 지급할 수 없습니다.");
		}
		mapper.pay(user.sellerId(), ym, a, now(), "A:demo");
		return new PartnerClaimView.Done(String.format("%,d원을 정산 계좌로 지급했습니다(연습용).", s.settleAmount()));
	}

	private SettlementRows.Sheet lock(PartnerUser user, String ym) {
		requireMaster(user);
		SettlementRows.Sheet s = mapper.lockSheet(user.sellerId(), ym);
		if (s == null) {
			throw new PartnerException.NotFound();
		}
		return s;
	}

	private static void requireMaster(PartnerUser user) {
		if (!user.master()) {
			throw new PartnerException.Forbidden("정산은 대표 관리자만 볼 수 있습니다.");
		}
	}
}
