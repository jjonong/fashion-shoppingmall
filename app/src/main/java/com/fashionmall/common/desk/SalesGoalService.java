package com.fashionmall.common.desk;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Collection;
import java.util.List;
import java.util.function.Function;
import java.util.stream.IntStream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.admin.service.AdminException;
import com.fashionmall.admin.web.AdminPrincipal;
import com.fashionmall.brand.service.PartnerException;
import com.fashionmall.brand.web.PartnerUser;

/** 매출 목표와 달성률: 쇼핑몰 전체(최고관리자가 정함)와 브랜드(대표 관리자가 정함). 지난달 목표는 고치지 않음 */
@Service
public class SalesGoalService {

	/** 이번 달부터 정할 수 있는 달 수 */
	static final int MONTHS = 12;
	static final long MIN = 10_000L;
	static final long MAX = 100_000_000_000L;
	private static final int FORECAST_FROM_DAYS = 3;
	private static final DateTimeFormatter YM = DateTimeFormatter.ofPattern("yyyyMM");

	private final SalesGoalMapper mapper;
	private final Clock clock;

	public SalesGoalService(SalesGoalMapper mapper, Clock clock) {
		this.mapper = mapper;
		this.clock = clock;
	}

	/** 목표 하나를 바꾸는 값. amount가 null이면 목표를 없앰 */
	public record Change(String brandId, Long amount) {
	}

	private YearMonth now() {
		return YearMonth.now(clock);
	}

	// ----------------------------------------------------------------- 쇼핑몰 전체

	@Transactional(readOnly = true)
	public SalesGoalView mall(AdminPrincipal me) {
		YearMonth m = now();
		return view(m, mapper.findMallGoal(m.format(YM)), mapper.sumMallSales(m.atDay(1), tomorrow()), 0, List.of(), me.can("ADMIN_MANAGE"));
	}

	/** 오늘까지 days일 동안의 하루 매출 (매출 목표와 같은 기준: 결제 − 환불, 없는 날은 0) */
	@Transactional(readOnly = true)
	public List<Long> mallDays(int days) {
		LocalDate from = tomorrow().minusDays(days);
		var sales = mapper.findMallDaySales(from, tomorrow());
		return from.datesUntil(tomorrow()).map(d -> sales.stream().filter(s -> s.date().equals(d)).mapToLong(SalesGoalMapper.DaySales::amount).sum()).toList();
	}

	@Transactional(readOnly = true)
	public SalesGoalView.Form mallForm() {
		return new SalesGoalView.Form(months(), List.of(new SalesGoalView.Target(null, "쇼핑몰 전체")), mapper.findMallGoals(now().format(YM)));
	}

	@Transactional
	public void saveMall(AdminPrincipal me, String month, Long amount) {
		String ym = month(month, AdminException::new);
		if (amount == null) {
			mapper.deleteMall(ym);
		} else {
			mapper.saveMall(ym, check(amount, AdminException::new), me.actor());
		}
	}

	// ----------------------------------------------------------------- 브랜드

	/** 고른 브랜드의 목표. 여러 브랜드면 목표를 정한 브랜드끼리만 더함 (목표 없는 브랜드의 판매가 섞이면 달성률이 부풀려짐) */
	@Transactional(readOnly = true)
	public SalesGoalView brands(PartnerUser user, String brandId) {
		YearMonth m = now();
		List<SalesGoalView.BrandGoal> all = mapper.findBrandGoals(user.scope(brandId), m.format(YM), m.atDay(1), tomorrow());
		List<SalesGoalView.BrandGoal> set = all.stream().filter(b -> b.goalAmount() != null).toList();
		return view(m, set.isEmpty() ? null : set.stream().mapToLong(SalesGoalView.BrandGoal::goalAmount).sum(),
				(set.isEmpty() ? all : set).stream().mapToLong(SalesGoalView.BrandGoal::salesAmount).sum(), set.size(),
				all.stream().filter(b -> b.goalAmount() == null).map(SalesGoalView.BrandGoal::brandNameEn).toList(), user.master());
	}

	@Transactional(readOnly = true)
	public SalesGoalView.Form brandForm(PartnerUser user, String brandId) {
		master(user);
		Collection<String> scope = user.scope(brandId);
		return new SalesGoalView.Form(months(), user.brands().stream().filter(b -> scope.contains(b.brandId()))
				.map(b -> new SalesGoalView.Target(b.brandId(), b.brandNameEn())).toList(), mapper.findGoalsOfBrands(scope, now().format(YM)));
	}

	@Transactional
	public void saveBrands(PartnerUser user, String month, List<Change> changes) {
		master(user);
		String ym = month(month, PartnerException::new);
		if (changes == null || changes.isEmpty() || changes.size() > 100) {
			throw new PartnerException("목표를 정할 브랜드를 골라 주세요.");
		}
		// 두 사람이 함께 저장해도 같은 순서로 잠그게 브랜드 순서대로
		for (Change c : changes.stream().filter(c -> c != null && c.brandId() != null).sorted(java.util.Comparator.comparing(Change::brandId)).toList()) {
			if (!user.brandIds().contains(c.brandId())) {
				throw new PartnerException.NotFound();
			}
			if (c.amount() == null) {
				mapper.deleteBrand(c.brandId(), ym);
			} else {
				mapper.saveBrand(c.brandId(), ym, check(c.amount(), PartnerException::new), user.actor());
			}
		}
	}

	private static void master(PartnerUser user) {
		if (!user.master()) {
			throw new PartnerException.Forbidden("매출 목표는 대표 관리자만 정할 수 있습니다.");
		}
	}

	// ----------------------------------------------------------------- 공통

	private LocalDate tomorrow() {
		return LocalDate.now(clock).plusDays(1);
	}

	private List<String> months() {
		return IntStream.range(0, MONTHS).mapToObj(i -> now().plusMonths(i).toString()).toList();
	}

	private SalesGoalView view(YearMonth m, Long goal, long sales, int brandCount, List<String> noGoal, boolean editable) {
		double passed = Duration.between(m.atDay(1).atStartOfDay(), LocalDateTime.now(clock)).toMinutes() / 1440.0;
		Long forecast = passed < FORECAST_FROM_DAYS || sales <= 0 ? null : Math.round(sales / passed * m.lengthOfMonth());
		return new SalesGoalView(m.toString(), goal, sales, (int) (passed * 100 / m.lengthOfMonth()), forecast, brandCount, noGoal, editable);
	}

	/** 화면의 2026-12를 저장하는 202612로. 이번 달부터 {@value #MONTHS}달 안만 */
	private String month(String month, Function<String, RuntimeException> error) {
		try {
			YearMonth m = YearMonth.parse(month == null ? "" : month);
			if (m.isBefore(now())) {
				throw error.apply("지난달 목표는 변경할 수 없습니다.");
			}
			if (m.isBefore(now().plusMonths(MONTHS))) {
				return m.format(YM);
			}
		} catch (DateTimeParseException e) {
			// 아래 문장으로
		}
		throw error.apply("목표를 정할 달을 골라 주세요. (이번 달부터 1년 안)");
	}

	private static long check(long amount, Function<String, RuntimeException> error) {
		if (amount < MIN || amount > MAX) {
			throw error.apply("목표 금액은 1만 원에서 1,000억 원 사이로 넣어 주세요.");
		}
		return amount;
	}
}
