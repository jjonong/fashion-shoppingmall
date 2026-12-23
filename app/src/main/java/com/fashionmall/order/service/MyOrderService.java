package com.fashionmall.order.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.benefit.mapper.CouponMapper;
import com.fashionmall.benefit.service.PointService;
import com.fashionmall.common.crypto.PersonalDataCrypto;
import com.fashionmall.common.photo.DemoPhotos;
import com.fashionmall.delivery.domain.DeliveryCarrier;
import com.fashionmall.delivery.domain.DeliveryShipment;
import com.fashionmall.delivery.domain.DeliveryShipmentItem;
import com.fashionmall.delivery.domain.DeliveryTracking;
import com.fashionmall.delivery.service.ClaimService;
import com.fashionmall.member.domain.MemberAccount;
import com.fashionmall.member.domain.MemberGrade;
import com.fashionmall.member.mapper.MemberMapper;
import com.fashionmall.order.domain.OrderBrand;
import com.fashionmall.order.domain.OrderDelivery;
import com.fashionmall.order.domain.OrderItem;
import com.fashionmall.order.domain.Orders;
import com.fashionmall.order.dto.MyItemRow;
import com.fashionmall.order.dto.MyOrderView;
import com.fashionmall.order.mapper.MyOrderMapper;
import com.fashionmall.order.mapper.OrderMapper;
import com.fashionmall.payment.domain.Payment;
import com.fashionmall.payment.domain.PaymentCancelItem;
import com.fashionmall.payment.domain.PaymentCard;
import com.fashionmall.payment.domain.PaymentVaccount;
import com.fashionmall.payment.mapper.PaymentMapper;
import com.fashionmall.payment.pg.TossCodes;
import com.fashionmall.payment.service.PaymentService.OrderNotFoundException;

/**
 * 마이페이지: 주문 내역(기간·상태 거르기, 쪽 나누기), 주문 상세(브랜드별 상품·출고·배송 추적, 결제 내역(원장), 취소 상세, 배송지),
 * 구매 확정(배송 완료 → 구매 확정 + 주문 상세 이력 + 구매 적립). 본인 주문만.
 */
@Service
public class MyOrderService {

	public static final int PAGE_SIZE = 10;
	public static final Set<Integer> PERIODS = Set.of(1, 3, 6, 12);
	public static final Set<String> GROUPS = Set.of("ALL", "ACTIVE", "DELIVERED", "CONFIRMED", "CANCELLED");

	static final Map<String, String> ITEM_STATUS = Map.of("ORDERED", "주문 접수", "PREPARING", "상품 준비중", "SHIPPING", "배송중",
			"DELIVERED", "배송 완료", "CONFIRMED", "구매 확정", "CANCELLED", "취소 완료", "RETURNED", "반품 완료");
	static final Map<String, String> SHIPMENT_STATUS = Map.of("READY", "출고 준비", "INVOICED", "배송 대기", "SHIPPING", "배송중",
			"DELIVERED", "배송 완료");
	static final Map<String, String> TRACKING_EVENT = Map.of("PICKED_UP", "집하", "IN_TRANSIT", "이동중", "OUT_FOR_DELIVERY", "배송 출발",
			"DELIVERED", "배송 완료", "FAILED", "배송 실패");
	static final Map<String, String> CLAIM_STATUS = Map.of("REQUESTED", "신청", "COLLECTING", "회수 중", "COLLECTED", "회수 완료",
			"RESHIPPING", "재배송 중", "COMPLETED", "완료", "REJECTED", "거부", "WITHDRAWN", "철회");
	static final Map<String, String> CANCEL_REASON = Map.of("CHANGE_MIND", "단순 변심", "OUT_OF_STOCK", "품절", "DELAY", "배송 지연",
			"RETURN", "반품", "ADMIN", "관리자 처리", "ETC", "기타");

	private final MyOrderMapper myMapper;
	private final OrderMapper orderMapper;
	private final PaymentMapper paymentMapper;
	private final MemberMapper memberMapper;
	private final CouponMapper couponMapper;
	private final PointService pointService;
	private final DemoPhotos photos;
	private final PersonalDataCrypto crypto;
	private final Clock clock;

	public MyOrderService(MyOrderMapper myMapper, OrderMapper orderMapper, PaymentMapper paymentMapper, MemberMapper memberMapper,
			CouponMapper couponMapper, PointService pointService, DemoPhotos photos, PersonalDataCrypto crypto, Clock clock) {
		this.myMapper = myMapper;
		this.orderMapper = orderMapper;
		this.paymentMapper = paymentMapper;
		this.memberMapper = memberMapper;
		this.couponMapper = couponMapper;
		this.pointService = pointService;
		this.photos = photos;
		this.crypto = crypto;
		this.clock = clock;
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock).withNano(0);
	}

	// ---------------------------------------------------------------- 요약 · 주문 내역

	@Transactional(readOnly = true)
	public MyOrderView.Summary summary(String memberId) {
		if (OrderOwner.isGuest(memberId)) {
			return null; // 비회원은 마이페이지 메뉴가 없음
		}
		MemberAccount m = memberMapper.findById(memberId);
		MemberGrade g = memberMapper.findGradeOf(memberId);
		return new MyOrderView.Summary(m.getNickname(), g.getGradeCode(), g.getGradeName(), g.getSlogan(), pointService.balance(memberId),
				couponMapper.countActive(memberId, now()));
	}

	/** 틀린 기간·상태·쪽은 기본값(3개월·전체·1쪽)으로 */
	@Transactional(readOnly = true)
	public MyOrderView.Page orders(String memberId, int period, String group, int page) {
		int months = PERIODS.contains(period) ? period : 3;
		String g = group != null && GROUPS.contains(group) ? group : "ALL";
		LocalDateTime from = now().toLocalDate().minusMonths(months).atStartOfDay();
		int total = myMapper.countOrders(memberId, from, g);
		int pages = Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
		int p = Math.min(Math.max(page, 1), pages);
		List<Orders> orders = myMapper.findOrders(memberId, from, g, (p - 1) * PAGE_SIZE, PAGE_SIZE);
		Map<String, List<MyItemRow>> rows = new HashMap<>();
		if (!orders.isEmpty()) {
			for (MyItemRow r : myMapper.findItems(orders.stream().map(Orders::getOrderNo).toList())) {
				rows.computeIfAbsent(r.getOrderNo(), k -> new ArrayList<>()).add(r);
			}
		}
		List<MyOrderView.Order> list = orders.stream().map(o -> new MyOrderView.Order(o.getOrderNo(), o.getCreatedAt(), o.getStatus(),
				orderStatusText(o), o.getPayAmount(), rows.getOrDefault(o.getOrderNo(), List.of()).stream().map(r -> item(o, r)).toList()))
				.toList();
		return new MyOrderView.Page(summary(memberId), months, g, list, p, pages, total);
	}

	private String orderStatusText(Orders o) {
		return switch (o.getStatus()) {
		case "PAYMENT_WAITING" -> hasWaitingVaccount(o.getOrderNo()) ? "입금 대기" : "결제 대기";
		case "CANCELLED" -> "주문 취소";
		default -> null; // 결제 완료면 상품마다 상태
		};
	}

	private boolean hasWaitingVaccount(String orderNo) {
		return paymentMapper.findByOrder(orderNo).stream()
				.anyMatch(p -> "WAITING".equals(p.getStatus()) && paymentMapper.findVaccount(orderNo, p.getPaymentNo()) != null);
	}

	private MyOrderView.Item item(Orders o, MyItemRow r) {
		boolean paid = "PAID".equals(o.getStatus());
		String status = r.getStatus();
		String statusText = paid ? ITEM_STATUS.getOrDefault(status, status) : orderStatusText(o);
		List<String> notes = new ArrayList<>();
		if (paid && "CONFIRMED".equals(status) && r.getConfirmedAt() != null) {
			notes.add(r.getConfirmedAt().toLocalDate() + " 확정");
		}
		if (r.getCancelledQty() > 0) {
			notes.add(("CANCELLED".equals(status) || "RETURNED".equals(status) ? "" : r.getCancelledQty() + "개 취소 · ")
					+ String.format("%,d원 환불", r.getRefundAmount()));
		}
		boolean openClaim = r.getClaimStatus() != null && Set.of("REQUESTED", "COLLECTING", "COLLECTED", "RESHIPPING").contains(r.getClaimStatus());
		if (r.getClaimType() != null && !"RETURNED".equals(status)) {
			notes.add(("RETURN".equals(r.getClaimType()) ? "반품 " : "교환 ") + CLAIM_STATUS.getOrDefault(r.getClaimStatus(), ""));
		}
		if (r.getRequestedCancelQty() > 0) {
			notes.add(r.getRequestedCancelQty() + "개 취소 신청 중(브랜드 확인 대기)");
		}
		boolean canCancel = paid && ("ORDERED".equals(status) || "PREPARING".equals(status)) && !r.isShippedOut()
				&& r.getQuantity() - r.getCancelledQty() - r.getRequestedCancelQty() > 0;
		boolean hasReview = r.getReviewStatus() != null && !"DELETED".equals(r.getReviewStatus());
		long unit = r.getSalePrice() + r.getExtraPrice();
		return new MyOrderView.Item(r.getItemNo(), r.getBrandId(), r.getBrandNameEn(), r.getProductCode(), r.getProductName(),
				r.getBrandColorName() + " / " + r.getSizeLabel(), r.getQuantity(), (r.getListPrice() + r.getExtraPrice()) * r.getQuantity(),
				unit * r.getQuantity(), photos.product(r.getProductCode(), 0, 180, 240), status, statusText, String.join(" · ", notes),
				paid && "DELIVERED".equals(status) && !openClaim, paid && "CONFIRMED".equals(status) && r.getReviewStatus() == null && reviewOpen(r),
				hasReview, paid && !openClaim && ("DELIVERED".equals(status) || "CONFIRMED".equals(status) && sellerClaimOpen(r)), canCancel);
	}

	/** 구매 확정한 상품의 판매자 사유(불량·파손·오배송·지연) 반품·교환: 배송 완료 후 90일까지, 하나뿐인 상품을 이미 교환했으면 제외 */
	private boolean sellerClaimOpen(MyItemRow r) {
		int left = r.getQuantity() - r.getCancelledQty() - ("COMPLETED".equals(r.getClaimStatus()) && "EXCHANGE".equals(r.getClaimType()) ? 1 : 0);
		return r.getDeliveredAt() != null && left > 0 && !now().isAfter(r.getDeliveredAt().plusDays(ClaimService.SELLER_DAYS));
	}

	/** 리뷰 작성 기한: 배송 완료(출고 기록이 없으면 구매 확정) 후 90일까지 */
	private boolean reviewOpen(MyItemRow r) {
		LocalDateTime from = r.getDeliveredAt() != null ? r.getDeliveredAt() : r.getConfirmedAt();
		return from != null && !LocalDate.now(clock).isAfter(from.toLocalDate().plusDays(com.fashionmall.community.service.ReviewWriteService.DAYS));
	}

	// ---------------------------------------------------------------- 주문 상세

	@Transactional(readOnly = true)
	public MyOrderView.Detail detail(String memberId, String orderNo) {
		Orders o = orderMapper.findOrder(orderNo);
		if (o == null || memberId == null || !memberId.equals(o.getMemberId())) {
			throw new OrderNotFoundException();
		}
		return build(o, summary(memberId));
	}

	/** 비회원 주문 상세 (주문 번호 + 주문 비밀번호 확인은 GuestOrderService, 회원 주문이면 404) */
	@Transactional(readOnly = true)
	public MyOrderView.Detail guestDetail(String orderNo) {
		Orders o = orderMapper.findOrder(orderNo);
		if (o == null || o.getMemberId() != null) {
			throw new OrderNotFoundException();
		}
		return build(o, null);
	}

	/** 운영자용: 회원·비회원 주문 모두 (볼 수 있는지와 개인정보 가림은 부른 쪽에서) */
	@Transactional(readOnly = true)
	public MyOrderView.Detail anyDetail(String orderNo) {
		Orders o = orderMapper.findOrder(orderNo);
		if (o == null) {
			throw new OrderNotFoundException();
		}
		return build(o, null);
	}

	private MyOrderView.Detail build(Orders o, MyOrderView.Summary summary) {
		String orderNo = o.getOrderNo();
		List<MyItemRow> rows = myMapper.findItems(List.of(orderNo));
		Map<Integer, String> names = new HashMap<>();
		rows.forEach(r -> names.put(r.getItemNo(), r.getProductName()));

		// 출고 · 배송 추적
		Map<String, String> carriers = new HashMap<>();
		for (DeliveryCarrier c : myMapper.findCarriers()) {
			carriers.put(c.getCarrierCode(), c.getCarrierName());
		}
		Map<Integer, List<Integer>> shipItems = new HashMap<>();
		for (DeliveryShipmentItem si : myMapper.findShipmentItems(orderNo)) {
			shipItems.computeIfAbsent(si.getShipmentNo(), k -> new ArrayList<>()).add(si.getItemNo());
		}
		Map<Integer, List<MyOrderView.Tracking>> tracking = new HashMap<>();
		for (DeliveryTracking t : myMapper.findTracking(orderNo)) {
			tracking.computeIfAbsent(t.getShipmentNo(), k -> new ArrayList<>()).add(new MyOrderView.Tracking(
					TRACKING_EVENT.getOrDefault(t.getEventType(), t.getEventType()), t.getEventAt(), t.getEventLocation(), t.getEventMessage()));
		}
		Map<String, List<MyOrderView.Shipment>> shipments = new HashMap<>();
		for (DeliveryShipment s : myMapper.findShipments(orderNo)) {
			shipments.computeIfAbsent(s.getBrandId(), k -> new ArrayList<>()).add(new MyOrderView.Shipment(s.getShipmentNo(),
					(s.getClaimNo() != null ? "교환 재배송 · " : "") + SHIPMENT_STATUS.getOrDefault(s.getStatus(), s.getStatus()),
					s.getCarrierCode() == null ? null : carriers.getOrDefault(s.getCarrierCode(), s.getCarrierCode()), s.getInvoiceNo(),
					s.getShippedAt(), s.getDeliveredAt(), s.getPlannedShipDate() == null ? null : s.getPlannedShipDate().toString(),
					shipItems.getOrDefault(s.getShipmentNo(), List.of()), tracking.getOrDefault(s.getShipmentNo(), List.of())));
		}

		// 브랜드 묶음 (주문 브랜드 순서)
		Map<String, MyOrderView.BrandGroup> groups = new LinkedHashMap<>();
		Map<String, List<MyOrderView.Item>> byBrand = new LinkedHashMap<>();
		for (MyItemRow r : rows) {
			byBrand.computeIfAbsent(r.getBrandId(), k -> new ArrayList<>()).add(item(o, r));
		}
		Map<String, String> brandKo = new HashMap<>();
		rows.forEach(r -> brandKo.put(r.getBrandId(), r.getBrandNameKo()));
		long earn = 0;
		for (OrderBrand b : orderMapper.findBrands(orderNo)) {
			groups.put(b.getBrandId(), new MyOrderView.BrandGroup(b.getBrandId(), b.getBrandNameEn(), brandKo.get(b.getBrandId()),
					b.getShippingFee(), byBrand.getOrDefault(b.getBrandId(), List.of()), shipments.getOrDefault(b.getBrandId(), List.of())));
		}
		for (MyItemRow r : rows) {
			if (!"CANCELLED".equals(r.getStatus()) && !"RETURNED".equals(r.getStatus())) {
				earn += r.getEarnPoint();
			}
		}

		// 결제 내역 (완료된 거래 + 가상계좌 입금 대기) · 취소 상세
		List<Payment> payments = paymentMapper.findByOrder(orderNo);
		Map<Integer, Payment> byNo = new HashMap<>();
		payments.forEach(p -> byNo.put(p.getPaymentNo(), p));
		Map<Integer, List<MyOrderView.CancelLine>> cancelLines = new LinkedHashMap<>();
		for (PaymentCancelItem ci : myMapper.findCancelItems(orderNo)) {
			cancelLines.computeIfAbsent(ci.getPaymentNo(), k -> new ArrayList<>()).add(new MyOrderView.CancelLine(
					names.get(ci.getItemNo()), ci.getQuantity(), ci.getCancelAmount(), ci.getPointRefundAmount(),
					ci.getShippingRefundAmount(), ci.getShippingDeductAmount(), ci.getCouponDeductAmount()));
		}
		List<MyOrderView.Ledger> ledger = new ArrayList<>();
		List<MyOrderView.Cancel> cancels = new ArrayList<>();
		MyOrderView.Vaccount vaccount = null;
		long remain = 0;
		boolean fullCancel = "CANCELLED".equals(o.getStatus());
		for (Payment p : payments) {
			if ("COMPLETED".equals(p.getStatus())) {
				remain += p.getAmount();
				if ("PAY".equals(p.getTxType())) {
					ledger.add(new MyOrderView.Ledger(payLabel(p), p.getCompletedAt(), p.getAmount(), false));
				} else if ("CLAIM_FEE".equals(p.getPaymentType())) {
					ledger.add(new MyOrderView.Ledger("반품·교환 배송비 환불" + (p.getCancelReason() == null ? "" : " · " + p.getCancelReason()),
							p.getCompletedAt(), p.getAmount(), false));
				} else {
					Payment orig = p.getOrigPaymentNo() == null ? null : byNo.get(p.getOrigPaymentNo());
					boolean all = orig != null && orig.getCancelledAmount() != null && orig.getCancelledAmount().equals(orig.getAmount());
					String kind = "RETURN".equals(p.getCancelReasonType()) ? "반품 환불" : (all || fullCancel ? "전체 취소" : "부분 취소");
					ledger.add(new MyOrderView.Ledger(kind + (p.getCancelReason() == null ? "" : " · " + p.getCancelReason()),
							p.getCompletedAt(), p.getAmount(), false));
					cancels.add(new MyOrderView.Cancel(p.getCompletedAt(),
							CANCEL_REASON.getOrDefault(p.getCancelReasonType(), "") + (p.getCancelReason() == null ? "" : " · " + p.getCancelReason()),
							"ACCOUNT_TRANSFER".equals(p.getRefundMethod()) ? "계좌 환불" : refundTo(orig), -p.getAmount(),
							cancelLines.getOrDefault(p.getPaymentNo(), List.of())));
				}
			} else if ("WAITING".equals(p.getStatus()) && "PAY".equals(p.getTxType())) {
				PaymentVaccount v = paymentMapper.findVaccount(orderNo, p.getPaymentNo());
				if (v != null) {
					vaccount = new MyOrderView.Vaccount(TossCodes.bankName(v.getBankCode()), v.getVaccountNo(), v.getDepositDueAt());
					ledger.add(new MyOrderView.Ledger("가상계좌 입금 대기 · " + vaccount.bankName(), p.getCreatedAt(), p.getAmount(), true));
				}
			}
		}

		OrderDelivery d = orderMapper.findDelivery(orderNo);
		MyOrderView.Delivery delivery = d == null ? null
				: new MyOrderView.Delivery(d.getRecipientName(), OrderSheetService.maskPhone(decryptOrNull(d.getRecipientPhoneEnc())),
						d.getZipcode(), d.getAddress1(), d.getAddress2(), d.getDeliveryRequest(),
						OrderAddressService.changeable(o.getStatus(), rows.stream().map(MyItemRow::getStatus).toList(),
								myMapper.findShipments(orderNo).stream().map(DeliveryShipment::getStatus).toList()),
						orderMapper.findDeliveryHistories(orderNo).stream().map(h -> h.getCreatedAt()).findFirst().orElse(null));
		return new MyOrderView.Detail(summary, orderNo, o.getCreatedAt(), o.getStatus(), orderStatusText(o),
				new ArrayList<>(groups.values()), o.getProductAmount(), o.getDiscountAmount(), o.getPointAmount(), o.getShippingFee(),
				o.getPayAmount(), earn, ledger, remain, cancels, delivery, vaccount);
	}

	/** "결제 (신한카드 3개월)" · "결제 (카카오페이)" · "결제 (가상계좌 국민은행)" */
	private String payLabel(Payment p) {
		String what;
		if ("EASY_PAY".equals(p.getPayMethod())) {
			what = TossCodes.EASY_PAY_NAMES.getOrDefault(p.getEasyPayProvider(), "간편결제");
		} else {
			PaymentCard c = "CARD".equals(p.getPayMethod()) ? paymentMapper.findCard(p.getOrderNo(), p.getPaymentNo()) : null;
			if (c != null) {
				what = TossCodes.cardName(c.getCardCompanyCode()) + " "
						+ (c.getInstallmentMonths() == null || c.getInstallmentMonths() == 0 ? "일시불" : c.getInstallmentMonths() + "개월");
			} else {
				what = TossCodes.PAY_METHOD_NAMES.getOrDefault(p.getPayMethod(), p.getPayMethod())
						+ (p.getBankCode() == null ? "" : " " + TossCodes.bankName(p.getBankCode()));
			}
		}
		return ("CLAIM_FEE".equals(p.getPaymentType()) ? "반품·교환 배송비 결제" : "결제") + " (" + what + ")";
	}

	private String refundTo(Payment orig) {
		if (orig == null) {
			return "결제 취소";
		}
		return switch (orig.getPayMethod()) {
		case "CARD" -> "카드 승인 취소";
		case "EASY_PAY" -> TossCodes.EASY_PAY_NAMES.getOrDefault(orig.getEasyPayProvider(), "간편결제") + " 결제 취소";
		case "BANK_TRANSFER" -> "결제한 계좌로 환불";
		default -> "결제 취소";
		};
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

	// ---------------------------------------------------------------- 구매 확정

	/** 고객 구매 확정 → 적립한 포인트 */
	@Transactional
	public int confirm(String memberId, String orderNo, int itemNo) {
		Orders o = orderMapper.findOrder(orderNo);
		if (o == null || memberId == null || !memberId.equals(o.getMemberId())) {
			throw new OrderNotFoundException();
		}
		OrderItem i = myMapper.lockItem(orderNo, itemNo);
		if (i == null) {
			throw new OrderNotFoundException();
		}
		if ("CONFIRMED".equals(i.getStatus())) {
			throw new OrderException("이미 구매 확정한 상품입니다.");
		}
		if (!"DELIVERED".equals(i.getStatus())) {
			throw new OrderException("배송이 끝난 상품만 구매 확정할 수 있습니다.");
		}
		if (myMapper.countOpenClaims(orderNo, itemNo) > 0) {
			throw new OrderException("반품·교환이 진행 중인 상품은 구매 확정할 수 없습니다.");
		}
		return complete(i, memberId, "CUSTOMER", null, memberId);
	}

	/** 구매 확정 + 주문 상세 이력 + 구매 적립(회원만) */
	private int complete(OrderItem i, String memberId, String actorType, String reason, String actor) {
		LocalDateTime now = now();
		myMapper.markConfirmed(i.getOrderNo(), i.getItemNo(), now, actor);
		orderMapper.insertItemHistory(i.getOrderNo(), i.getItemNo(), "DELIVERED", "CONFIRMED", actorType, reason, actor);
		if (memberId == null || i.getEarnPoint() == null) {
			return 0;
		}
		pointService.earnOrder(memberId, i.getEarnPoint(), i.getOrderNo(), i.getItemNo(), actor, now);
		return i.getEarnPoint();
	}

	/** 자동 구매 확정 기준: 배송 완료가 이 시각보다 앞이면 대상 (고객 사유 반품·교환 신청 기한과 같은 7일) */
	private LocalDateTime autoConfirmBefore() {
		return now().minusDays(ClaimService.CUSTOMER_DAYS);
	}

	/** 자동 구매 확정할 주문 상세 (오래된 순, 한 번에 500줄까지) */
	@Transactional(readOnly = true)
	public List<OrderItem> findAutoConfirmable() {
		return myMapper.findAutoConfirmable(autoConfirmBefore(), 500);
	}

	/**
	 * 자동 구매 확정 (비회원 주문도). 그 사이 고객이 확정했거나 반품·교환을 신청했으면 그대로 둠.
	 * 주문 상세를 먼저 잠근 뒤 신청을 조회해야, 잠금을 기다리는 동안 저장된 신청이 보인다.
	 *
	 * @return 확정했으면 true
	 */
	@Transactional
	public boolean autoConfirm(String orderNo, int itemNo) {
		OrderItem i = myMapper.lockItem(orderNo, itemNo);
		if (i == null || !"DELIVERED".equals(i.getStatus()) || myMapper.countOpenClaims(orderNo, itemNo) > 0) {
			return false;
		}
		LocalDateTime deliveredAt = myMapper.lastDeliveredAt(orderNo, itemNo);
		if (deliveredAt == null || !deliveredAt.isBefore(autoConfirmBefore())) {
			return false;
		}
		complete(i, orderMapper.findOrder(orderNo).getMemberId(), "SYSTEM", "배송 완료 " + ClaimService.CUSTOMER_DAYS + "일 뒤 자동 구매 확정", "SYSTEM");
		return true;
	}
}
