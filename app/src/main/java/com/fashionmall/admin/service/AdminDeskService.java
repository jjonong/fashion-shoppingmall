package com.fashionmall.admin.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.admin.dto.AdminView;
import com.fashionmall.admin.mapper.AdminMapper;
import com.fashionmall.admin.web.AdminPrincipal;
import com.fashionmall.brand.dto.InspectCheck;
import com.fashionmall.brand.dto.PartnerProductView;
import com.fashionmall.brand.service.PartnerProductService;
import com.fashionmall.chat.service.InspectAiService;
import com.fashionmall.common.desk.DeskChartService;
import com.fashionmall.common.desk.SalesGoalService;
import com.fashionmall.common.photo.DemoPhotos;

/** 운영자 대시보드와 상품 검수 */
@Service
public class AdminDeskService {

	private static final int PAGE_SIZE = 20;
	private static final Map<String, String> INSPECT_TEXT = Map.of("PENDING", "검수 대기", "APPROVED", "승인", "REJECTED", "반려");
	private static final Set<String> INSPECT = INSPECT_TEXT.keySet();

	private final AdminMapper mapper;
	private final PartnerProductService products;
	private final DemoPhotos photos;
	private final AdminOrderService orders;
	private final AdminCatalogService catalog;
	private final AdminLoginService loginService;
	private final DeskChartService charts;
	private final SalesGoalService goals;
	private final InspectAiService inspectAi;
	private final Clock clock;

	public AdminDeskService(AdminMapper mapper, PartnerProductService products, DemoPhotos photos, AdminOrderService orders,
			AdminCatalogService catalog, AdminLoginService loginService, DeskChartService charts, SalesGoalService goals, InspectAiService inspectAi, Clock clock) {
		this.inspectAi = inspectAi;
		this.goals = goals;
		this.charts = charts;
		this.catalog = catalog;
		this.loginService = loginService;
		this.orders = orders;
		this.mapper = mapper;
		this.products = products;
		this.photos = photos;
		this.clock = clock;
	}

	/** 그래프로 보여 주는 날 수 (오늘 포함) */
	static final int STAT_DAYS = 30;

	/** 할 일은 권한이 있는 것만. 그래프는 사람을 알 수 없는 개수라 모든 운영자에게 */
	@Transactional(readOnly = true)
	public AdminView.Dashboard dashboard(AdminPrincipal me) {
		LocalDateTime now = LocalDateTime.now(clock);
		List<AdminView.Todo> todos = new ArrayList<>();
		if (me.can("PRODUCT_INSPECT")) {
			todos.add(new AdminView.Todo("INSPECT", "검수 대기 상품", mapper.countPendingProducts()));
		}
		if (me.can("ORDER_MANAGE")) {
			todos.add(new AdminView.Todo("OLD_CANCEL", "하루 넘은 취소 신청", mapper.countOldCancelRequests(now.minusDays(1))));
			todos.add(new AdminView.Todo("CLOSED_CLAIM", "퇴점 브랜드 반품·교환", orders.closedBrandClaims(me)));
			todos.add(new AdminView.Todo("PAID_TODAY", "오늘 결제된 주문", mapper.countPaidOrders(now.toLocalDate().atStartOfDay())));
		}
		if (me.can("SETTLEMENT_MANAGE")) {
			todos.add(new AdminView.Todo("SETTLE_CONFIRMED", "지급할 정산", mapper.countSettlements("CONFIRMED")));
			todos.add(new AdminView.Todo("SETTLE_HELD", "보류된 정산", mapper.countSettlements("HELD")));
		}
		if (me.can("MEMBER_VIEW")) {
			todos.add(new AdminView.Todo("MEMBERS", "이용 중인 회원", mapper.countMembers("ACTIVE")));
			todos.add(new AdminView.Todo("SUSPENDED", "이용 정지 회원", mapper.countMembers("SUSPENDED")));
		}
		if (me.can("ADMIN_MANAGE")) {
			todos.add(new AdminView.Todo("LOCKED", "잠긴 운영자 계정", mapper.countLockedAdmins()));
		}
		AdminView.Stats stats = new AdminView.Stats(mapper.findDayStats(now.toLocalDate().minusDays(STAT_DAYS - 1), now.toLocalDate()),
				mapper.countJoinedMembers(), me.can("ORDER_MANAGE") ? goals.mallDays(STAT_DAYS) : null);
		return new AdminView.Dashboard(cards(me, now), new AdminView.Recents(me.can("ORDER_MANAGE") ? mapper.recentOrders(5) : null,
				me.can("REVIEW_HIDE") ? mapper.recentQuestions(5) : null, me.can("REVIEW_HIDE") ? mapper.recentReviews(5) : null), todos, stats,
				charts.charts(null, me.can("ORDER_MANAGE"), me.can("ORDER_MANAGE") && me.can("SETTLEMENT_MANAGE"), me.can("PRODUCT_INSPECT")), me.can("ORDER_MANAGE") ? goals.mall(me) : null,
				me.can("PRODUCT_INSPECT") ? mapper.findInspectLogs(8) : List.of(),
				mapper.findLogs(me.adminId(), null, 5, 0));
	}

	/** 오늘의 현황: 숫자마다 눌렀을 때 열리는 목록의 개수와 같게 */
	private List<AdminView.Card> cards(AdminPrincipal me, LocalDateTime now) {
		AdminMapper.Desk d = mapper.findDesk(now.toLocalDate().atStartOfDay());
		List<AdminView.Card> cards = new ArrayList<>();
		if (me.can("ORDER_MANAGE")) {
			Map<String, Integer> ship = orders.shippings(me, null, null, 1).counts();
			cards.add(new AdminView.Card("ORDER", List.of(new AdminView.Todo("PAYMENT_WAITING", "결제 대기", d.paymentWaiting()),
					new AdminView.Todo("ORDERED", "신규 주문", ship.get("ORDERED")), new AdminView.Todo("PREPARING", "상품 준비중", ship.get("PREPARING")),
					new AdminView.Todo("SHIPPING", "배송중", ship.get("SHIPPING")))));
			cards.add(new AdminView.Card("CLAIM", List.of(new AdminView.Todo("CANCEL", "취소 요청", d.cancelRequested()),
					new AdminView.Todo("RETURN", "반품 요청", d.returnRequested()), new AdminView.Todo("EXCHANGE", "교환 요청", d.exchangeRequested()))));
		}
		if (me.can("PRODUCT_INSPECT")) {
			Map<String, Integer> goods = catalog.goods(null, null, null, null, 1).counts();
			cards.add(new AdminView.Card("PRODUCT", List.of(new AdminView.Todo("ON_SALE", "판매중", goods.get("ON_SALE")),
					new AdminView.Todo("SOLD_OUT", "품절", goods.get("SOLD_OUT")), new AdminView.Todo("RESTOCK", "재입고 대기", d.restockWaiting()))));
		}
		if (me.can("REVIEW_HIDE")) {
			cards.add(new AdminView.Card("FEEDBACK", List.of(new AdminView.Todo("UNANSWERED", "미답변 상품 문의", d.unanswered()),
					new AdminView.Todo("TODAY_REVIEW", "오늘 올라온 상품 후기", d.todayReviews()))));
		}
		return cards;
	}

	@Transactional(readOnly = true)
	public List<AdminView.Terms> terms() {
		return mapper.findTerms(LocalDateTime.now(clock));
	}

	/** 모든 회원의 포인트 내역. 한 회원의 내역은 회원 아이디 전체를 적어야 하고 여는 것이 접속 기록에 남음 */
	@Transactional
	public AdminView.PointPage points(AdminPrincipal me, String type, String memberId, int days, int page) {
		List<AdminView.PointCode> types = mapper.findPointTypes();
		String t = types.stream().map(AdminView.PointCode::code).filter(c -> c.equals(type)).findFirst().orElse(null);
		String id = memberId == null || memberId.isBlank() ? null : memberId.strip().toLowerCase();
		LocalDateTime from = LocalDateTime.now(clock).toLocalDate().minusDays((Set.of(7, 30, 90, 365).contains(days) ? days : 30) - 1).atStartOfDay();
		AdminMapper.PointSum sum = mapper.sumPoints(t, id, from);
		int pages = Math.max(1, (sum.total() + PAGE_SIZE - 1) / PAGE_SIZE);
		int p = Math.min(Math.max(page, 1), pages);
		if (id != null && p == 1 && sum.total() > 0) {
			loginService.logAccess(me, "VIEW", id, null, "포인트 내역 조회");
		}
		return new AdminView.PointPage(mapper.findPoints(t, id, from, PAGE_SIZE, (p - 1) * PAGE_SIZE).stream().map(r -> new AdminView.PointRow(r.at(),
				AdminOrderService.showId(me, r.memberId()), r.changeName(), r.changePoint(), r.afterBalance(), r.reason(),
				me.can("ORDER_MANAGE") ? r.orderNo() : null, r.actor().equals("SYSTEM") ? "자동 처리" : r.actor().startsWith("A:") ? r.actor() : "회원"))
				.toList(), types, sum.plus(), sum.minus(), sum.total(), p, pages);
	}

	@Transactional(readOnly = true)
	public AdminView.InspectPage inspects(String status, String q, int page) {
		String st = "ALL".equals(status) ? null : status != null && INSPECT.contains(status) ? status : "PENDING";
		String query = q == null || q.isBlank() ? null : q.strip();
		int total = mapper.countInspect(st, query);
		int pages = Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
		int p = Math.min(Math.max(page, 1), pages);
		List<AdminView.InspectRow> rows = mapper.findInspect(st, query, PAGE_SIZE, (p - 1) * PAGE_SIZE);
		Map<String, PartnerProductView.Edit> waiting = products.views(rows.stream().filter(r -> "PENDING".equals(r.inspectStatus())).map(AdminView.InspectRow::productCode).toList());
		return new AdminView.InspectPage(rows.stream().map(r -> {
			PartnerProductView.Edit e = waiting.get(r.productCode());
			InspectAiService.Report seen = e == null ? null : inspectAi.known(e);
			Integer checks = e == null ? null : (int) Stream.concat(e.checks().stream(), seen == null ? Stream.empty() : seen.checks().stream()).filter(InspectCheck::warn).count();
			return new AdminView.InspectItem(r, INSPECT_TEXT.get(r.inspectStatus()), photos.product(r.productCode(), 0, 120, 160), checks, seen != null);
		}).toList(),
				total, p, pages, st == null ? "ALL" : st);
	}

	@Transactional(readOnly = true)
	public AdminView.InspectDetail inspect(String productCode) {
		AdminView.InspectRow row = mapper.findInspectRow(productCode);
		if (row == null) {
			throw new AdminException.NotFound();
		}
		var edit = products.view(productCode);
		Map<String, String> names = products.codeNames();
		return new AdminView.InspectDetail(row, names.getOrDefault("CATEGORY:" + edit.form().categoryCode(), row.categoryName()), edit, names, inspectAi.enabled());
	}

	/** 승인, 반려(사유), 이미 승인한 상품의 승인 취소(사유) */
	@Transactional
	public void decide(AdminPrincipal me, String productCode, Boolean approve, String reason) {
		if (approve == null) {
			throw new AdminException("승인 또는 반려를 선택해 주십시오.");
		}
		products.inspectByAdmin(productCode, approve, approve ? null : AdminAccountService.text(reason, 200, "반려 사유"), me.actor());
	}
}
