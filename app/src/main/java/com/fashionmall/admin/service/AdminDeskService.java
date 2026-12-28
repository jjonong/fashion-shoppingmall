package com.fashionmall.admin.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.admin.dto.AdminView;
import com.fashionmall.admin.mapper.AdminMapper;
import com.fashionmall.admin.web.AdminPrincipal;
import com.fashionmall.brand.service.PartnerProductService;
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
	private final Clock clock;

	public AdminDeskService(AdminMapper mapper, PartnerProductService products, DemoPhotos photos, AdminOrderService orders, Clock clock) {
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
				mapper.countJoinedMembers());
		return new AdminView.Dashboard(todos, stats, me.can("PRODUCT_INSPECT") ? mapper.findInspectLogs(8) : List.of(),
				mapper.findLogs(me.adminId(), null, 5, 0));
	}

	@Transactional(readOnly = true)
	public AdminView.InspectPage inspects(String status, String q, int page) {
		String st = "ALL".equals(status) ? null : status != null && INSPECT.contains(status) ? status : "PENDING";
		String query = q == null || q.isBlank() ? null : q.strip();
		int total = mapper.countInspect(st, query);
		int pages = Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
		int p = Math.min(Math.max(page, 1), pages);
		return new AdminView.InspectPage(mapper.findInspect(st, query, PAGE_SIZE, (p - 1) * PAGE_SIZE).stream()
				.map(r -> new AdminView.InspectItem(r, INSPECT_TEXT.get(r.inspectStatus()), photos.product(r.productCode(), 0, 120, 160))).toList(),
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
		return new AdminView.InspectDetail(row, names.getOrDefault("CATEGORY:" + edit.form().categoryCode(), row.categoryName()), edit, names);
	}

	/** 승인, 반려(사유), 이미 승인한 상품의 승인 취소(사유) */
	@Transactional
	public void decide(AdminPrincipal me, String productCode, Boolean approve, String reason) {
		if (approve == null) {
			throw new AdminException("승인 또는 반려를 골라 주세요.");
		}
		products.inspectByAdmin(productCode, approve, approve ? null : AdminAccountService.text(reason, 200, "반려 사유"), me.actor());
	}
}
