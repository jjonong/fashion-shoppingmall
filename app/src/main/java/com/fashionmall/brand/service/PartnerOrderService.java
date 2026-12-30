package com.fashionmall.brand.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.brand.dto.PartnerRows;
import com.fashionmall.brand.dto.PartnerView;
import com.fashionmall.brand.mapper.PartnerMapper;
import com.fashionmall.brand.web.PartnerUser;
import com.fashionmall.common.crypto.PersonalDataCrypto;
import com.fashionmall.common.desk.DeskChartService;
import com.fashionmall.delivery.mapper.ClaimMapper;
import com.fashionmall.order.domain.Orders;
import com.fashionmall.order.dto.CancelView;
import com.fashionmall.order.mapper.OrderMapper;
import com.fashionmall.order.service.OrderCancelRequestService;
import com.fashionmall.order.service.OrderException;

/**
 * 브랜드 관리자 센터: 대시보드, 주문·출고(상품 준비중 처리·송장 입력·연습용 집하/배송 완료), 받는 분 열람(접속 기록), 취소 신청 승인·거부.
 * 모든 조회·처리는 맡은 브랜드 안에서만, 맡지 않은 브랜드의 주문·출고는 없는 것과 같이 404.
 * <ul>
 * <li>상품 준비중 처리: 주문 접수 상품을 상품 준비중으로(주문 상세 상태 이력 BRAND) + 남은 수량으로 출고 준비 출고 1건</li>
 * <li>송장 입력: 출고 준비(또는 송장 입력 상태에서 고치기) → 송장 입력. 담은 상품에 처리 전 취소 신청이 있으면 막음(신청 먼저)</li>
 * <li>주문 뒤 배송지가 바뀌었으면 받는 분을 다시 열어 본 뒤에만 송장 입력 (열람 접속 기록으로 판단)</li>
 * <li>집하·배송 완료(연습용): 택배사 웹훅 대신 버튼. 배송 추적 이력 + 출고 상태 + 주문 상세 상태(처리 주체 SYSTEM),
 * 주문 상세는 남은 수량이 모두 배송 완료 출고에 담겼을 때 배송 완료</li>
 * </ul>
 */
@Service
public class PartnerOrderService {

	public static final int PAGE_SIZE = 20;
	private static final Pattern INVOICE = Pattern.compile("^[0-9]{8,20}$");

	static final Map<String, String> ITEM_STATUS = Map.of("ORDERED", "주문 접수", "PREPARING", "상품 준비중", "SHIPPING", "배송중",
			"DELIVERED", "배송 완료", "CONFIRMED", "구매 확정", "CANCELLED", "취소 완료", "RETURNED", "반품 완료");
	static final Map<String, String> SHIPMENT_STATUS = Map.of("READY", "출고 준비", "INVOICED", "송장 입력", "SHIPPING", "배송중",
			"DELIVERED", "배송 완료");
	static final Map<String, String> CANCEL_STATUS = Map.of("REQUESTED", "승인 대기", "COMPLETED", "취소 완료", "REJECTED", "거부",
			"WITHDRAWN", "고객 철회");
	static final Map<String, String> CANCEL_REASON = Map.of("CHANGE_MIND", "단순 변심", "OUT_OF_STOCK", "품절", "DELAY", "배송 지연",
			"ADMIN", "관리자 처리", "ETC", "기타");
	static final Map<String, String> REQUESTER = Map.of("CUSTOMER", "고객", "BRAND", "브랜드", "ADMIN", "운영자");
	static final Map<String, String> SETTLE_STATUS = Map.of("CALCULATED", "확인 대기", "CONFIRMED", "지급 예정", "HELD", "보류");
	public static final Set<String> ORDER_FILTERS = Set.of("NEW", "READY", "INVOICED", "SHIPPING", "DELIVERED");

	private final PartnerMapper mapper;
	private final OrderMapper orderMapper;
	private final ClaimMapper claimMapper;
	private final OrderCancelRequestService cancelService;
	private final PartnerLoginService loginService;
	private final PersonalDataCrypto crypto;
	private final DeskChartService charts;
	private final Clock clock;

	private final com.fashionmall.common.desk.SalesGoalService goals;

	public PartnerOrderService(PartnerMapper mapper, OrderMapper orderMapper, ClaimMapper claimMapper,
			OrderCancelRequestService cancelService, PartnerLoginService loginService, PersonalDataCrypto crypto, DeskChartService charts, Clock clock, com.fashionmall.common.desk.SalesGoalService goals) {
		this.goals = goals;
		this.charts = charts;
		this.mapper = mapper;
		this.orderMapper = orderMapper;
		this.claimMapper = claimMapper;
		this.cancelService = cancelService;
		this.loginService = loginService;
		this.crypto = crypto;
		this.clock = clock;
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock).withNano(0);
	}

	// ---------------------------------------------------------------- 대시보드

	/** 그래프로 보여 주는 날 수 (오늘 포함) */
	private static final int STAT_DAYS = 30;

	public PartnerView.Dashboard dashboard(PartnerUser user, String brandId) {
		Set<String> scope = user.scope(brandId);
		PartnerRows.Settle s = user.master() ? mapper.findOpenSettle(user.sellerId()) : null;
		List<PartnerView.Recent> recent = mapper.recentItems(scope, 8).stream()
				.map(i -> new PartnerView.Recent(i.orderNo(), i.brandNameEn(), i.productName(), option(i.brandColorName(), i.sizeLabel()),
						i.quantity(), ITEM_STATUS.getOrDefault(i.status(), i.status()), (i.salePrice() + i.extraPrice()) * i.quantity(),
						i.orderedAt()))
				.toList();
		java.time.LocalDate today = java.time.LocalDate.now(clock);
		return new PartnerView.Dashboard(mapper.counts(scope),
				new PartnerView.Stats(mapper.findDayStats(scope, today.minusDays(STAT_DAYS - 1), today), mapper.countLikes(scope)),
				charts.charts(scope, true, false, true), goals.brands(user, brandId),
				s == null ? null : new PartnerView.Settle(s.settleYm(), SETTLE_STATUS.getOrDefault(s.status(), s.status()), s.settleAmount(),
						s.payDueDate()),
				recent);
	}

	// ---------------------------------------------------------------- 주문·출고 목록

	public PartnerView.OrderPage orders(PartnerUser user, String brandId, String status, String q, int page) {
		Set<String> scope = user.scope(brandId);
		String st = status != null && ORDER_FILTERS.contains(status) ? status : null;
		String query = q == null || q.isBlank() ? null : q.replaceAll("[^0-9]", "");
		if (query != null && query.isEmpty()) {
			query = null;
		}
		int total = mapper.countOrderBrands(scope, st, query);
		int pages = Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
		int p = Math.min(Math.max(page, 1), pages);
		List<PartnerRows.OrderBrandRow> rows = mapper.findOrderBrands(scope, st, query, (p - 1) * PAGE_SIZE, PAGE_SIZE);
		List<PartnerView.OrderRow> out = new ArrayList<>();
		if (!rows.isEmpty()) {
			List<String> orderNos = rows.stream().map(PartnerRows.OrderBrandRow::orderNo).distinct().toList();
			Map<String, List<PartnerRows.ItemLine>> items = new HashMap<>();
			mapper.findItems(orderNos, scope).forEach(i -> items.computeIfAbsent(i.orderNo() + "|" + i.brandId(), k -> new ArrayList<>()).add(i));
			Map<String, List<PartnerRows.ShipmentRow>> ships = new HashMap<>();
			mapper.findShipments(orderNos, scope)
					.forEach(s -> ships.computeIfAbsent(s.orderNo() + "|" + s.brandId(), k -> new ArrayList<>()).add(s));
			Map<String, List<PartnerRows.ShipmentItem>> shipItems = new HashMap<>();
			mapper.findShipmentItems(orderNos, scope)
					.forEach(si -> shipItems.computeIfAbsent(si.orderNo() + "|" + si.shipmentNo(), k -> new ArrayList<>()).add(si));
			for (PartnerRows.OrderBrandRow r : rows) {
				out.add(row(r, items.getOrDefault(r.orderNo() + "|" + r.brandId(), List.of()),
						ships.getOrDefault(r.orderNo() + "|" + r.brandId(), List.of()), shipItems));
			}
		}
		return new PartnerView.OrderPage(st == null ? "ALL" : st, p, pages, total, out, mapper.findCarriers());
	}

	private PartnerView.OrderRow row(PartnerRows.OrderBrandRow r, List<PartnerRows.ItemLine> items, List<PartnerRows.ShipmentRow> ships,
			Map<String, List<PartnerRows.ShipmentItem>> shipItems) {
		Map<Integer, PartnerRows.ItemLine> byNo = new LinkedHashMap<>();
		items.forEach(i -> byNo.put(i.itemNo(), i));
		List<PartnerView.Item> itemViews = items.stream()
				.map(i -> new PartnerView.Item(i.itemNo(), i.productCode(), i.productName(), option(i.brandColorName(), i.sizeLabel()),
						i.quantity(), i.cancelledQty(), i.requestedQty(), i.status(), ITEM_STATUS.getOrDefault(i.status(), i.status()),
						(i.salePrice() + i.extraPrice()) * i.quantity()))
				.toList();
		List<PartnerView.Shipment> shipViews = new ArrayList<>();
		for (PartnerRows.ShipmentRow s : ships) {
			List<PartnerRows.ShipmentItem> sis = shipItems.getOrDefault(s.orderNo() + "|" + s.shipmentNo(), List.of());
			boolean pending = sis.stream().anyMatch(si -> byNo.containsKey(si.itemNo()) && byNo.get(si.itemNo()).requestedQty() > 0);
			shipViews.add(new PartnerView.Shipment(s.shipmentNo(), s.claimNo(), s.status(), SHIPMENT_STATUS.getOrDefault(s.status(), s.status()),
					s.carrierCode(), s.carrierName(), s.invoiceNo(), s.invoicedAt(), s.shippedAt(), s.deliveredAt(),
					sis.stream().map(si -> {
						PartnerRows.ItemLine i = byNo.get(si.itemNo());
						return new PartnerView.ShipItem(si.itemNo(), i == null ? "" : i.productName(),
								i == null ? "" : option(i.brandColorName(), i.sizeLabel()), si.quantity());
					}).toList(), pending));
		}
		boolean hasOrdered = "PAID".equals(r.orderStatus()) && items.stream().anyMatch(i -> "ORDERED".equals(i.status()));
		String block = hasOrdered ? prepareBlock(items) : null;
		return new PartnerView.OrderRow(r.orderNo(), r.brandId(), r.brandNameEn(), r.member(), r.orderStatus(), r.orderedAt(),
				r.recipientName(), maskPhone(decryptOrNull(r.recipientPhoneEnc())), r.productAmount(), r.shippingFee(), itemViews, shipViews,
				hasOrdered && block == null, block, r.addressChangedAt());
	}

	private static String prepareBlock(List<PartnerRows.ItemLine> items) {
		if (items.stream().anyMatch(i -> "ORDERED".equals(i.status()) && i.requestedQty() > 0)) {
			return "처리 전 취소 신청이 있습니다. 취소 신청을 먼저 처리해 주십시오.";
		}
		return null;
	}

	// ---------------------------------------------------------------- 받는 분 열람 (접속 기록)

	/** 받는 분 연락처·주소: 열 때마다 접속 기록 VIEW (주문 번호 = 처리한 정보주체) */
	@Transactional
	public PartnerView.Receiver receiver(PartnerUser user, String orderNo, String ip, String userAgent) {
		PartnerRows.Receiver r = orderNo == null ? null : mapper.findReceiver(orderNo, user.brandIds());
		if (r == null) {
			throw new PartnerException.NotFound();
		}
		mapper.lockLogin(user.brandUserId());
		loginService.log(user.brandUserId(), "VIEW", orderNo, "주문 받는 분 연락처·주소 조회", ip, userAgent);
		return new PartnerView.Receiver(r.ordererName(), r.recipientName(), formatPhone(decryptOrNull(r.recipientPhoneEnc())), r.zipcode(),
				r.address1(), r.address2(), r.deliveryRequest());
	}

	// ---------------------------------------------------------------- 상품 준비중 처리 → 출고 준비

	/** @return 만든 출고 번호 */
	@Transactional
	public int prepare(PartnerUser user, String orderNo, String brandId) {
		if (brandId == null || !user.brandIds().contains(brandId)) {
			throw new PartnerException.NotFound();
		}
		Orders o = orderNo == null ? null : orderMapper.lockOrder(orderNo);
		if (o == null) {
			throw new PartnerException.NotFound();
		}
		List<PartnerRows.ItemLine> items = mapper.findItems(List.of(orderNo), Set.of(brandId));
		if (items.isEmpty()) {
			throw new PartnerException.NotFound();
		}
		if (!"PAID".equals(o.getStatus())) {
			throw new PartnerException("결제 완료 상태가 아닌 주문입니다.");
		}
		List<PartnerRows.ItemLine> ordered = items.stream().filter(i -> "ORDERED".equals(i.status())).toList();
		if (ordered.isEmpty()) {
			throw new PartnerException("주문 접수 상태인 상품이 없습니다.");
		}
		String block = prepareBlock(items);
		if (block != null) {
			throw new PartnerException(block);
		}
		String actor = user.actor();
		int shipmentNo = 0;
		for (PartnerRows.ItemLine i : ordered) {
			if (mapper.updateItemStatus(orderNo, i.itemNo(), "ORDERED", "PREPARING", actor) == 0) {
				throw new PartnerException("주문 상태가 변경되었습니다. 페이지를 새로고침해 주십시오.");
			}
			orderMapper.insertItemHistory(orderNo, i.itemNo(), "ORDERED", "PREPARING", "BRAND", "상품 준비 시작", actor);
			int qty = i.remain() - i.shippedQty();
			if (qty <= 0) {
				continue;
			}
			if (shipmentNo == 0) {
				shipmentNo = mapper.nextShipmentNo(orderNo);
				mapper.insertShipment(orderNo, shipmentNo, brandId, actor);
			}
			mapper.insertShipmentItem(orderNo, shipmentNo, i.itemNo(), brandId, qty, actor);
		}
		loginService.logUpdate(user, orderNo, "상품 준비중 처리");
		return shipmentNo;
	}

	// ---------------------------------------------------------------- 송장 입력

	@Transactional
	public void invoice(OrderHandler user, String orderNo, int shipmentNo, String carrierCode, String invoiceNo) {
		String no = invoiceNo == null ? "" : invoiceNo.replaceAll("[\\s-]", "");
		if (carrierCode == null || !mapper.carrierActive(carrierCode)) {
			throw new PartnerException("택배사를 선택해 주십시오.");
		}
		if (!INVOICE.matcher(no).matches()) {
			throw new PartnerException("송장 번호는 숫자 8~20자리로 입력해 주십시오.");
		}
		Orders o = lockOrder(orderNo);
		PartnerRows.ShipmentRow s = lockShipment(user, orderNo, shipmentNo);
		if (!"READY".equals(s.status()) && !"INVOICED".equals(s.status())) {
			throw new PartnerException("이미 배송이 시작된 출고는 송장을 변경할 수 없습니다.");
		}
		if (!"PAID".equals(o.getStatus())) {
			throw new PartnerException("결제 완료 상태가 아닌 주문입니다.");
		}
		List<PartnerRows.ItemLine> items = mapper.findItems(List.of(orderNo), Set.of(s.brandId()));
		Set<Integer> inShipment = new java.util.HashSet<>();
		mapper.findShipmentItems(List.of(orderNo), Set.of(s.brandId())).stream().filter(si -> si.shipmentNo() == shipmentNo)
				.forEach(si -> inShipment.add(si.itemNo()));
		if (inShipment.isEmpty()) {
			throw new PartnerException("출고 대상 상품이 없습니다.");
		}
		if (items.stream().anyMatch(i -> inShipment.contains(i.itemNo()) && i.requestedQty() > 0)) {
			throw new PartnerException("처리 전 취소 신청이 있는 상품입니다. 취소 신청을 먼저 처리해 주십시오.");
		}
		if (mapper.invoiceInUse(orderNo, shipmentNo, carrierCode, no)) {
			throw new PartnerException("같은 택배사·송장 번호로 배송 중인 다른 출고가 있습니다.");
		}
		// 배송지가 바뀐 뒤 이 입점사에서 아직 새 주소를 열어 보지 않았으면, 예전 주소로 뽑은 송장일 수 있어 막음
		if (user instanceof PartnerUser p && s.claimNo() == null && "READY".equals(s.status()) && mapper.addressUnseen(orderNo, p.sellerId())) {
			throw new PartnerException("고객이 배송지를 변경했습니다. [연락처 · 주소 보기]로 새 배송지를 확인한 뒤 송장을 입력해 주십시오.");
		}
		mapper.updateInvoice(orderNo, shipmentNo, carrierCode, no, now(), user.actor());
		loginService.logUpdate(user, orderNo, "출고 " + shipmentNo + "번 송장 " + ("READY".equals(s.status()) ? "입력" : "고치기"));
	}

	// ---------------------------------------------------------------- 연습용 배송 진행 (택배사 웹훅 대신)

	/** 집하: 송장 입력 → 배송중, 담은 상품 중 상품 준비중인 줄은 배송중 */
	@Transactional
	public void demoPickup(OrderHandler user, String orderNo, int shipmentNo) {
		lockOrder(orderNo);
		PartnerRows.ShipmentRow s = lockShipment(user, orderNo, shipmentNo);
		if (!"INVOICED".equals(s.status())) {
			throw new PartnerException("송장을 입력한 출고만 집하 처리할 수 있습니다.");
		}
		LocalDateTime now = now();
		mapper.updateShipmentStatus(orderNo, shipmentNo, "INVOICED", "SHIPPING", now, "SYSTEM");
		mapper.insertTracking(orderNo, shipmentNo, "PICKED_UP", "집하점", "상품을 인수했습니다 (연습용)", now);
		for (int itemNo : itemsOf(orderNo, s)) {
			if (mapper.updateItemStatus(orderNo, itemNo, "PREPARING", "SHIPPING", "SYSTEM") > 0) {
				orderMapper.insertItemHistory(orderNo, itemNo, "PREPARING", "SHIPPING", "SYSTEM", "택배사 집하", "SYSTEM");
			}
		}
	}

	/** 배송 완료: 배송중 → 배송 완료, 남은 수량이 모두 배송 완료 출고에 담긴 줄은 배송 완료 (7일 뒤 자동 구매 확정 대상) */
	@Transactional
	public void demoDeliver(OrderHandler user, String orderNo, int shipmentNo) {
		lockOrder(orderNo);
		PartnerRows.ShipmentRow s = lockShipment(user, orderNo, shipmentNo);
		if (!"SHIPPING".equals(s.status())) {
			throw new PartnerException("배송중인 출고만 배송 완료 처리할 수 있습니다.");
		}
		LocalDateTime now = now();
		mapper.updateShipmentStatus(orderNo, shipmentNo, "SHIPPING", "DELIVERED", now, "SYSTEM");
		mapper.insertTracking(orderNo, shipmentNo, "DELIVERED", "배송지", "배송을 완료했습니다 (연습용)", now);
		if (s.claimNo() != null) { // 교환 재배송: 주문 상세는 이미 배송 완료, 교환 신청을 완료로
			if (claimMapper.updateStatus(orderNo, s.claimNo(), "RESHIPPING", "COMPLETED", null, now, "SYSTEM") > 0) {
				claimMapper.insertHistory(orderNo, s.claimNo(), "RESHIPPING", "COMPLETED", "SYSTEM", "교환 상품 배송 완료", "SYSTEM");
			}
			return;
		}
		Map<Integer, PartnerRows.ItemLine> byNo = new HashMap<>();
		mapper.findItems(List.of(orderNo), Set.of(s.brandId())).forEach(i -> byNo.put(i.itemNo(), i));
		for (int itemNo : itemsOf(orderNo, s)) {
			PartnerRows.ItemLine i = byNo.get(itemNo);
			if (i == null || !"SHIPPING".equals(i.status()) || mapper.deliveredQty(orderNo, itemNo) < i.remain()) {
				continue;
			}
			if (mapper.updateItemStatus(orderNo, itemNo, "SHIPPING", "DELIVERED", "SYSTEM") > 0) {
				orderMapper.insertItemHistory(orderNo, itemNo, "SHIPPING", "DELIVERED", "SYSTEM", "택배사 배송 완료", "SYSTEM");
			}
		}
	}

	private List<Integer> itemsOf(String orderNo, PartnerRows.ShipmentRow s) {
		return mapper.findShipmentItems(List.of(orderNo), Set.of(s.brandId())).stream().filter(si -> si.shipmentNo() == s.shipmentNo())
				.map(PartnerRows.ShipmentItem::itemNo).toList();
	}

	private Orders lockOrder(String orderNo) {
		Orders o = orderNo == null ? null : orderMapper.lockOrder(orderNo);
		if (o == null) {
			throw new PartnerException.NotFound();
		}
		return o;
	}

	private PartnerRows.ShipmentRow lockShipment(OrderHandler user, String orderNo, int shipmentNo) {
		PartnerRows.ShipmentRow s = mapper.lockShipment(orderNo, shipmentNo);
		if (s == null || !user.brandIds().contains(s.brandId())) {
			throw new PartnerException.NotFound();
		}
		return s;
	}

	// ---------------------------------------------------------------- 취소 신청

	public PartnerView.CancelPage cancels(OrderHandler user, String brandId, String status) {
		return cancels(user, brandId, null, status);
	}

	/** @param orderNo 한 주문의 신청만 (null이면 전체, 최근 100건까지) */
	public PartnerView.CancelPage cancels(OrderHandler user, String brandId, String orderNo, String status) {
		Set<String> scope = user.scope(brandId);
		if (scope.isEmpty()) {
			return new PartnerView.CancelPage("ALL", List.of());
		}
		String st = "ALL".equals(status) ? null : "REQUESTED";
		Map<String, List<PartnerRows.CancelItem>> items = new HashMap<>();
		List<PartnerRows.CancelRow> rows = mapper.findCancels(scope, orderNo, st);
		if (!rows.isEmpty()) {
			mapper.findCancelItems(rows.stream().map(PartnerRows.CancelRow::orderNo).distinct().toList(), scope)
					.forEach(i -> items.computeIfAbsent(i.orderNo() + "|" + i.cancelRequestNo(), k -> new ArrayList<>()).add(i));
		}
		List<PartnerView.CancelRequest> out = rows.stream().map(r -> {
			List<PartnerView.CancelLine> lines = items.getOrDefault(r.orderNo() + "|" + r.cancelRequestNo(), List.of()).stream()
					.map(i -> new PartnerView.CancelLine(i.itemNo(), i.productName(), option(i.brandColorName(), i.sizeLabel()), i.quantity(),
							ITEM_STATUS.getOrDefault(i.itemStatus(), i.itemStatus()), (i.salePrice() + i.extraPrice()) * i.quantity()))
					.toList();
			return new PartnerView.CancelRequest(r.orderNo(), r.cancelRequestNo(), r.brandNameEn(),
					REQUESTER.getOrDefault(r.requesterType(), r.requesterType()),
					CANCEL_REASON.getOrDefault(r.cancelReasonType(), r.cancelReasonType()), r.cancelReason(), r.status(),
					CANCEL_STATUS.getOrDefault(r.status(), r.status()), r.rejectReason(), r.createdAt(), r.closedAt(), lines,
					lines.stream().mapToLong(PartnerView.CancelLine::amount).sum());
		}).toList();
		return new PartnerView.CancelPage(st == null ? "ALL" : "REQUESTED", out);
	}

	/** 승인: 신청한 상품을 취소 완료 (환불·재고·쿠폰·포인트는 고객 바로 취소와 같은 순서, 처리 주체 BRAND 또는 ADMIN) */
	@Transactional
	public CancelView.Part approveCancel(OrderHandler user, String orderNo, int requestNo) {
		try {
			CancelView.Part done = cancelService.approve(orderNo, requestNo, user);
			loginService.logUpdate(user, orderNo, "취소 신청 " + requestNo + "번 승인·환불");
			return done;
		} catch (com.fashionmall.payment.service.PaymentService.OrderNotFoundException e) {
			throw new PartnerException.NotFound();
		} catch (OrderException e) {
			throw new PartnerException(e.getMessage());
		}
	}

	@Transactional
	public void rejectCancel(OrderHandler user, String orderNo, int requestNo, String reason) {
		try {
			cancelService.reject(orderNo, requestNo, reason, user);
			loginService.logUpdate(user, orderNo, "취소 신청 " + requestNo + "번 거부");
		} catch (com.fashionmall.payment.service.PaymentService.OrderNotFoundException e) {
			throw new PartnerException.NotFound();
		} catch (OrderException e) {
			throw new PartnerException(e.getMessage());
		}
	}

	// ---------------------------------------------------------------- 표시

	static String option(String color, String size) {
		return (color == null ? "" : color) + (size == null ? "" : "/" + size);
	}

	private String decryptOrNull(String enc) {
		if (enc == null) {
			return null;
		}
		try {
			return crypto.decrypt(enc);
		} catch (RuntimeException e) {
			return null; // 기초 데이터의 가짜 암호문
		}
	}

	static String maskPhone(String digits) {
		if (digits == null || digits.length() < 8) {
			return digits == null ? null : digits;
		}
		return digits.substring(0, 3) + "-****-" + digits.substring(digits.length() - 4);
	}

	static String formatPhone(String digits) {
		if (digits == null) {
			return null;
		}
		if (digits.length() == 11) {
			return digits.substring(0, 3) + "-" + digits.substring(3, 7) + "-" + digits.substring(7);
		}
		if (digits.length() == 10) {
			return digits.substring(0, 3) + "-" + digits.substring(3, 6) + "-" + digits.substring(6);
		}
		return digits;
	}
}
