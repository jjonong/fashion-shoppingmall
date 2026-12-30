package com.fashionmall.admin.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.admin.dto.AdminStatView;
import com.fashionmall.admin.mapper.AdminMapper;
import com.fashionmall.admin.mapper.AdminStatMapper;
import com.fashionmall.common.photo.DemoPhotos;
import com.fashionmall.visit.StayMapper;

/** 운영자 통계: 매출 달력, 방문, 상품 순위, 검색어. 모두 조회만 하고 회원을 알 수 있는 값은 없음 */
@Service
public class AdminStatService {

	private static final Set<Integer> DAYS = Set.of(7, 30, 90);
	private static final int TOP = 50;

	private final AdminStatMapper mapper;
	private final AdminMapper adminMapper;
	private final StayMapper stayMapper;
	private final DemoPhotos photos;
	private final Clock clock;

	public AdminStatService(AdminStatMapper mapper, AdminMapper adminMapper, StayMapper stayMapper, DemoPhotos photos, Clock clock) {
		this.mapper = mapper;
		this.adminMapper = adminMapper;
		this.stayMapper = stayMapper;
		this.photos = photos;
		this.clock = clock;
	}

	private LocalDate today() {
		return LocalDate.now(clock);
	}

	/** 2026-12 형식. 틀리거나 아직 오지 않은 달이면 이번 달 */
	private YearMonth month(String ym) {
		YearMonth now = YearMonth.from(today());
		try {
			YearMonth m = ym == null ? now : YearMonth.parse(ym);
			return m.isAfter(now) || m.getYear() < 2000 ? now : m;
		} catch (DateTimeParseException e) {
			return now;
		}
	}

	private LocalDate from(int days) {
		return today().minusDays((DAYS.contains(days) ? days : 30) - 1);
	}

	@Transactional(readOnly = true)
	public AdminStatView.Sales sales(String ym) {
		YearMonth m = month(ym);
		YearMonth prev = m.minusMonths(1);
		return new AdminStatView.Sales(m.toString(), mapper.salesDays(m.atDay(1), m.atEndOfMonth()),
				mapper.salesMonths(m.atDay(1).withDayOfYear(1), LocalDate.of(m.getYear(), 12, 31)),
				mapper.salesMonths(prev.atDay(1), prev.atEndOfMonth()).stream().mapToLong(AdminStatView.SalesMonth::net).sum(), today());
	}

	@Transactional(readOnly = true)
	public AdminStatView.Visits visits(String ym) {
		YearMonth m = month(ym);
		LocalDate to = m.atEndOfMonth().isAfter(today()) ? today() : m.atEndOfMonth();
		return new AdminStatView.Visits(m.toString(), adminMapper.findDayStats(m.atDay(1), to), mapper.channels(m.atDay(1), to), stayMapper.pages(m.atDay(1), to), mapper.firstVisit(),
				today());
	}

	/** @param group PRODUCT/BRAND/CATEGORY = 기간 안의 판매, CART/LIKE = 지금 담겨 있는 것 */
	@Transactional(readOnly = true)
	public AdminStatView.Ranking ranking(String group, int days, String sort) {
		LocalDate from = from(days);
		String g = group != null && Set.of("PRODUCT", "BRAND", "CATEGORY", "CART", "LIKE").contains(group) ? group : "PRODUCT";
		List<AdminStatView.Item> items = switch (g) {
			case "CART" -> mapper.carts(TOP).stream().map(this::item).toList();
			case "LIKE" -> mapper.likes(TOP).stream().map(this::item).toList();
			default -> mapper.ranks(g, from, today(), "AMOUNT".equals(sort), TOP).stream()
					.map(r -> new AdminStatView.Item(r, null, "PRODUCT".equals(g) ? photos.product(r.code(), 0, 120, 160) : null)).toList();
		};
		LocalDate prev = from.minusDays(ChronoUnit.DAYS.between(from, today()) + 1);
		return new AdminStatView.Ranking(g, from, today(), items, "CATEGORY".equals(g) ? mapper.cats(prev, from, today()) : null);
	}

	private AdminStatView.Item item(AdminStatView.Interest i) {
		return new AdminStatView.Item(null, i, photos.product(i.productCode(), 0, 120, 160));
	}

	@Transactional(readOnly = true)
	public AdminStatView.Keywords keywords(int days) {
		LocalDate from = from(days);
		return new AdminStatView.Keywords(from, today(), mapper.keywords(from, today(), false, TOP), mapper.keywords(from, today(), true, TOP));
	}
}
