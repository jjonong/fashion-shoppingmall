package com.fashionmall.order.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.benefit.mapper.CouponMapper;
import com.fashionmall.benefit.service.PointService;
import com.fashionmall.brand.domain.BrandShippingPolicy;
import com.fashionmall.brand.mapper.BrandMapper;
import com.fashionmall.brand.service.OrderHandler;
import com.fashionmall.common.photo.DemoPhotos;
import com.fashionmall.delivery.dto.ClaimRequest;
import com.fashionmall.delivery.dto.ClaimView;
import com.fashionmall.member.domain.MemberRefundAccount;
import com.fashionmall.member.service.RefundAccountService;
import com.fashionmall.order.domain.OrderBrand;
import com.fashionmall.order.domain.OrderCancelRequest;
import com.fashionmall.order.domain.Orders;
import com.fashionmall.order.dto.CancelOrderRequest;
import com.fashionmall.order.dto.CancelRows;
import com.fashionmall.order.dto.CancelView;
import com.fashionmall.order.mapper.CancelMapper;
import com.fashionmall.order.mapper.OrderMapper;
import com.fashionmall.payment.domain.Payment;
import com.fashionmall.payment.mapper.PaymentMapper;
import com.fashionmall.payment.pg.TossCodes;
import com.fashionmall.payment.service.PaymentService;
import com.fashionmall.payment.service.PaymentService.OrderNotFoundException;
import com.fashionmall.product.domain.ProductStockHistory;
import com.fashionmall.product.mapper.StockMapper;

/**
 * 결제 후 주문 취소 (고객). 신청 1건 = 주문 브랜드 1개, 주문 상세 여러 줄·일부 수량. 여러 브랜드를 한 번에 고르면 브랜드마다 신청을 만들어
 * 브랜드마다 따로 커밋(토스 취소가 브랜드마다 한 번이라, 한 트랜잭션으로 묶으면 뒤 브랜드 실패 때 이미 환불한 돈을 DB만 되돌리게 됨).
 * 바로 취소할 브랜드를 먼저, 금액이 큰 브랜드부터 처리하고 예상 환불도 같은 순서로 앞 브랜드 결과를 반영해 계산하므로 실제 환불과 같음.
 * <ul>
 * <li>고른 상품이 모두 주문 접수면 바로 취소 완료: 같은 트랜잭션에서 결제 취소(토스 부분 취소 또는 계좌 환불) + 결제 취소 상세 +
 * 다 취소한 줄은 주문 상세 취소 완료 + 재고 복원 + 쿠폰 돌려주기 + 포인트 환원 + 처리 이력. 모든 상품이 취소되면 주문도 주문 취소
 * <li>상품 준비중이 섞이면 취소 신청(브랜드 승인 필요): 승인·거부는 브랜드 관리자 기능에서, 고객은 승인 전에 철회할 수 있음
 * <li>환불 = 줄마다 (판매가 + 추가 금액) × 수량 − 쿠폰 할인 몫 − 포인트 몫(포인트로 환원)
 * + 브랜드 상품을 모두 취소하면 그 브랜드 배송비 − 무료 배송이 깨지면 처음 배송비(고객 사유) − 최소 주문 금액이 깨진 쿠폰의 남은 할인
 * <li>할인·포인트 몫은 누적 수량으로 나눠(지금까지 취소한 몫을 뺀 값) 여러 번 나눠 취소해도 끝수가 어긋나지 않음
 * </ul>
 */
@Service
public class OrderCancelRequestService {

	static final Map<String, String> REASONS = new LinkedHashMap<>();
	static {
		REASONS.put("CHANGE_MIND", "단순 변심");
		REASONS.put("DELAY", "배송 지연");
		REASONS.put("ETC", "기타");
	}
	/** 운영자가 대신 취소할 때 고르는 사유 (품절·운영자 처리는 고객 탓이 아니라 처음 배송비·쿠폰 할인을 되돌려 받지 않음) */
	public static final Map<String, String> ADMIN_REASONS = new LinkedHashMap<>();
	static {
		ADMIN_REASONS.put("OUT_OF_STOCK", "품절");
		ADMIN_REASONS.put("DELAY", "배송 지연");
		ADMIN_REASONS.put("CHANGE_MIND", "단순 변심");
		ADMIN_REASONS.put("ADMIN", "관리자 처리");
		ADMIN_REASONS.put("ETC", "기타");
	}
	private static final Set<String> OUR_FAULT = Set.of("OUT_OF_STOCK", "ADMIN");
	private static final Set<String> NOT_CUSTOMER = Set.of("DELAY", "OUT_OF_STOCK", "ADMIN");

	private final CancelMapper cancelMapper;
	private final OrderMapper orderMapper;
	private final PaymentMapper paymentMapper;
	private final BrandMapper brandMapper;
	private final StockMapper stockMapper;
	private final CouponMapper couponMapper;
	private final PointService pointService;
	private final PaymentService paymentService;
	private final RefundAccountService accounts;
	private final MyOrderService myOrderService;
	private final DemoPhotos photos;
	private final Clock clock;
	private final OrderCancelRequestService self;

	public OrderCancelRequestService(CancelMapper cancelMapper, OrderMapper orderMapper, PaymentMapper paymentMapper, BrandMapper brandMapper,
			StockMapper stockMapper, CouponMapper couponMapper, PointService pointService, PaymentService paymentService,
			RefundAccountService accounts, MyOrderService myOrderService, DemoPhotos photos, Clock clock,
			@Lazy OrderCancelRequestService self) {
		this.cancelMapper = cancelMapper;
		this.orderMapper = orderMapper;
		this.paymentMapper = paymentMapper;
		this.brandMapper = brandMapper;
		this.stockMapper = stockMapper;
		this.couponMapper = couponMapper;
		this.pointService = pointService;
		this.paymentService = paymentService;
		this.accounts = accounts;
		this.myOrderService = myOrderService;
		this.photos = photos;
		this.clock = clock;
		this.self = self;
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock).withNano(0);
	}

	// ---------------------------------------------------------------- 화면

	/** 주문 상세 한 줄을 눌러 연 취소 화면 */
	@Transactional(readOnly = true)
	public CancelView.Form form(String memberId, String orderNo, int itemNo) {
		return form(memberId, orderNo, List.of(itemNo));
	}

	/** 취소 화면: 주문의 모든 상품. 고른 상품이 없으면 취소할 수 있는 상품 전체를 처음부터 고름 */
	@Transactional(readOnly = true)
	public CancelView.Form form(String memberId, String orderNo, List<Integer> itemNos) {
		Orders o = ownOrder(memberId, orderNo, false);
		requirePaid(o);
		List<CancelRows.ItemRow> items = cancelMapper.findItems(orderNo);
		List<Integer> picked;
		if (itemNos == null || itemNos.isEmpty()) {
			picked = items.stream().filter(i -> i.cancellable() > 0).map(CancelRows.ItemRow::getItemNo).toList();
			if (picked.isEmpty()) {
				throw new OrderException("취소할 수 있는 상품이 없습니다. 이미 출고된 상품은 배송 완료 후 반품으로 신청해 주세요.");
			}
		} else {
			List<CancelRows.ItemRow> asked = new ArrayList<>();
			for (Integer n : itemNos) {
				asked.add(items.stream().filter(i -> n != null && i.getItemNo() == n).findFirst().orElseThrow(OrderNotFoundException::new));
			}
			picked = asked.stream().filter(i -> i.cancellable() > 0).map(CancelRows.ItemRow::getItemNo).distinct().toList();
			if (picked.isEmpty()) {
				throw new OrderException(blocked(asked.get(0)));
			}
		}
		List<OrderBrand> brands = orderMapper.findBrands(orderNo);
		List<CancelView.Line> lines = new ArrayList<>();
		for (OrderBrand b : brands) {
			items.stream().filter(i -> i.getBrandId().equals(b.getBrandId()))
					.map(i -> new CancelView.Line(i.getItemNo(), i.getBrandId(), i.getProductCode(), i.getProductName(),
							i.getBrandColorName() + " / " + i.getSizeLabel(), photos.product(i.getProductCode(), 0, 180, 240), i.getQuantity(),
							i.cancellable(), i.getSalePrice() + i.getExtraPrice(), MyOrderService.ITEM_STATUS.getOrDefault(i.getStatus(), i.getStatus()),
							"PREPARING".equals(i.getStatus()), i.cancellable() > 0 ? null : blocked(i)))
					.forEach(lines::add);
		}
		Payment pay = paymentMapper.findCompletedPay(orderNo);
		String accountReason = RefundAccountService.accountReason(pay, now());
		return new CancelView.Form(myOrderService.summary(memberId), orderNo, o.getCreatedAt(),
				brands.stream().map(b -> new CancelView.Brand(b.getBrandId(), b.getBrandNameEn())).toList(), lines, picked,
				REASONS.entrySet().stream().map(e -> new ClaimView.Code(e.getKey(), e.getValue())).toList(), accountReason != null,
				accountReason, accounts.view(memberId), RefundAccountService.banks(), refundTo(pay, accountReason != null));
	}

	/** 고른 줄·사유의 예상 환불 (브랜드를 처리하는 순서대로 앞 브랜드 결과를 반영) */
	@Transactional(readOnly = true)
	public CancelView.Estimate estimate(String memberId, CancelOrderRequest req) {
		Orders o = ownOrder(memberId, req == null ? null : req.orderNo(), false);
		requirePaid(o);
		State st = new State(o);
		List<Step> steps = plan(st, picks(req), reasonType(req, false));
		List<Calc> calcs = steps.stream().map(Step::calc).toList();
		long amount = 0, discount = 0, ship = 0, deduct = 0, coupon = 0, refund = 0, point = 0;
		Set<String> notes = new java.util.LinkedHashSet<>();
		calcs.stream().filter(Calc::needsApproval).forEach(c -> notes.add(c.notes().get(0)));
		List<CancelView.BrandEstimate> parts = new ArrayList<>();
		for (Calc c : calcs) {
			CancelView.Estimate v = c.view();
			amount += v.productAmount();
			discount += v.discountAmount();
			ship += v.shippingRefund();
			deduct += v.shippingDeduct();
			coupon += v.couponDeduct();
			refund += v.refundAmount();
			point += v.pointRefund();
			List<String> ns = new ArrayList<>(c.notes());
			// 앞 브랜드에서 최소 주문 금액이 깨져 회수한 쿠폰도 이번에 적용 상품을 모두 취소하면 화면에는 그냥 쿠폰 할인으로 (금액은 같음)
			for (CouponHit h : c.coupons()) {
				if (h.deduct() > 0 && st.allocs.stream().filter(a -> a.useNo() == h.coupon().useNo())
						.allMatch(a -> st.byNo.get(a.itemNo()).getCancelledQty() >= st.byNo.get(a.itemNo()).getQuantity())) {
					coupon -= h.deduct();
					discount += h.deduct();
					ns.removeIf(n -> n.startsWith("남은 상품 금액이 " + h.coupon().couponName()));
					ns.add(h.coupon().couponName() + "은(는) 적용 상품을 모두 취소해 돌려드립니다(사용 기한이 남았을 때).");
				}
			}
			notes.addAll(ns);
			parts.add(new CancelView.BrandEstimate(c.brandId(), c.brandNameEn(), v.productAmount(), v.refundAmount(), v.pointRefund(),
					c.needsApproval()));
		}
		return new CancelView.Estimate(amount, discount, point, ship, deduct, coupon, refund, point,
				calcs.stream().anyMatch(Calc::needsApproval), calcs.stream().anyMatch(c -> !c.needsApproval()), parts, List.copyOf(notes));
	}

	// ---------------------------------------------------------------- 신청

	/**
	 * 고른 상품 취소: 먼저 모든 브랜드를 계산해 막히는 것이 없는지 확인한 뒤 브랜드마다 따로 커밋.
	 * 첫 브랜드가 실패하면 예외(아무것도 처리하지 않음), 뒤 브랜드가 실패하면 앞 브랜드는 그대로 두고 결과의 failed에 문장
	 */
	public CancelView.Done request(String memberId, CancelOrderRequest req) {
		Orders o = ownOrder(memberId, req == null ? null : req.orderNo(), false);
		requirePaid(o);
		String reasonType = reasonType(req, true);
		String reason = reason(req, reasonType);
		List<Step> steps = plan(new State(o), picks(req), reasonType);

		// 계좌 환불이면 환불 계좌가 있어야 시작 (회원이 입력한 계좌는 첫 바로 취소 브랜드에서 저장, 비회원은 브랜드 확인을 기다리는 신청에도 필요)
		boolean guest = OrderOwner.isGuest(memberId);
		boolean needNow = guest || steps.stream().anyMatch(st -> !st.calc().needsApproval());
		if (needNow && RefundAccountService.accountReason(paymentMapper.findCompletedPay(o.getOrderNo()), now()) != null
				&& req.refundAccount() == null && accounts.find(memberId) == null) {
			throw new OrderException("계좌로 환불해야 하는 결제입니다. 환불 계좌를 입력해 주세요.");
		}

		List<CancelView.Part> parts = new ArrayList<>();
		String failed = null;
		ClaimRequest.Account account = req.refundAccount();
		for (Step st : steps) {
			try {
				parts.add(self.requestBrand(memberId, o.getOrderNo(), st.brandId(), st.picks(), reasonType, reason,
						st.calc().needsApproval() && !guest ? null : account));
				if (!st.calc().needsApproval() && !guest) { // 비회원 계좌는 신청·취소마다 따로 적으므로 브랜드마다 넘김
					account = null;
				}
			} catch (OrderException e) {
				if (parts.isEmpty()) {
					throw e;
				}
				failed = st.calc().brandNameEn() + " 상품은 취소하지 못했습니다: " + e.getMessage();
				break;
			}
		}
		CancelView.Part first = parts.get(0);
		return new CancelView.Done(o.getOrderNo(), first.cancelRequestNo(), failed == null && parts.stream().allMatch(CancelView.Part::completed),
				parts.stream().mapToLong(CancelView.Part::refundAmount).sum(), parts.stream().mapToLong(CancelView.Part::pointRefund).sum(),
				parts, failed);
	}

	/** 브랜드 하나 취소 (한 트랜잭션): 신청 + 신청 상세 + 이력, 주문 접수 상품만이면 바로 취소 완료까지 */
	@Transactional
	public CancelView.Part requestBrand(String memberId, String orderNo, String brandId, Map<Integer, Integer> picks, String reasonType,
			String reason, ClaimRequest.Account accountInput) {
		Orders o = ownOrder(memberId, orderNo, true);
		requirePaid(o);
		Calc c = calc(new State(o), brandId, picks, reasonType);
		LocalDateTime now = now();

		// 계좌 환불이면 환불 계좌 (입력하면 저장, 비회원은 브랜드 확인을 기다리는 동안 신청에 적어 둠)
		boolean guest = OrderOwner.isGuest(memberId);
		MemberRefundAccount account = null;
		if ((guest || !c.needsApproval) && RefundAccountService.accountReason(paymentMapper.findCompletedPay(orderNo), now) != null) {
			account = accountInput != null ? accounts.save(memberId, accountInput.bankCode(), accountInput.accountNo(), accountInput.holder(), now)
					: accounts.find(memberId);
			if (account == null) {
				throw new OrderException("계좌로 환불해야 하는 결제입니다. 환불 계좌를 입력해 주세요.");
			}
		}

		// 신청 + 신청 상세 + 신청 이력
		int no = cancelMapper.nextRequestNo(orderNo);
		OrderCancelRequest r = new OrderCancelRequest();
		r.setOrderNo(orderNo);
		r.setCancelRequestNo(no);
		r.setBrandId(brandId);
		r.setRequesterType("CUSTOMER");
		r.setCancelReasonType(reasonType);
		r.setCancelReason(reason);
		r.setIsApprovalRequired(c.needsApproval ? "Y" : "N");
		r.setStatus(c.needsApproval ? "REQUESTED" : "COMPLETED");
		r.setClosedAt(c.needsApproval ? null : now);
		if (c.needsApproval && account != null) { // 비회원만
			r.setBankCode(account.getBankCode());
			r.setAccountNoEnc(account.getAccountNoEnc());
			r.setAccountHolder(account.getAccountHolder());
			r.setHolderVerifiedAt(account.getHolderVerifiedAt());
		}
		r.setCreatedAt(now);
		r.setCreatedBy(memberId);
		r.setUpdatedBy(memberId);
		cancelMapper.insertRequest(r);
		for (LineCalc l : c.lines) {
			cancelMapper.insertRequestItem(orderNo, no, l.item.getItemNo(), l.item.getBrandId(), l.qty, memberId);
		}
		cancelMapper.insertHistory(orderNo, no, "REQUEST", null, "REQUESTED", "CUSTOMER", null, null, memberId);
		if (!c.needsApproval) {
			cancelMapper.insertHistory(orderNo, no, "COMPLETE", "REQUESTED", "COMPLETED", "SYSTEM", "주문 접수 상품만이라 바로 취소 완료", null, "SYSTEM");
			complete(o, no, c, reasonType, reason, account, now, memberId, "CUSTOMER", "고객 주문 취소");
		}
		return new CancelView.Part(brandId, c.brandNameEn, no, !c.needsApproval, c.refund, c.pointRefund);
	}

	/** 브랜드 확인을 기다리는 비회원 취소 신청의 환불 계좌를 넣거나 바꿈 (신청한 뒤 달이 바뀌어 계좌 환불이 된 휴대폰 결제 포함) */
	@Transactional
	public void changeGuestAccount(String owner, String orderNo, int requestNo, ClaimRequest.Account in) {
		ownOrder(owner, orderNo, true);
		OrderCancelRequest r = cancelMapper.lockRequest(orderNo, requestNo);
		if (r == null) {
			throw new OrderNotFoundException();
		}
		LocalDateTime now = now();
		if (!OrderOwner.isGuest(owner)) {
			throw new OrderException("회원 주문은 회원 정보에 등록한 환불 계좌로 환불합니다.");
		}
		if (!"REQUESTED".equals(r.getStatus()) || RefundAccountService.accountReason(paymentMapper.findCompletedPay(orderNo), now) == null) {
			throw new OrderException("환불 계좌가 필요한 신청이 아닙니다.");
		}
		if (in == null) {
			throw new OrderException("환불 계좌를 입력해 주세요.");
		}
		cancelMapper.updateRefundAccount(orderNo, requestNo, accounts.save(owner, in.bankCode(), in.accountNo(), in.holder(), now), owner);
	}

	private static String reason(CancelOrderRequest req, String reasonType) {
		String reason = req.reason() == null || req.reason().isBlank() ? null : req.reason().strip();
		if ("ETC".equals(reasonType) && reason == null) {
			throw new OrderException("기타 사유를 적어 주세요.");
		}
		if (reason != null && reason.length() > 200) {
			throw new OrderException("취소 사유는 200자까지 쓸 수 있습니다.");
		}
		return reason;
	}

	/** 취소 완료 처리: 환불 → 결제 취소 상세 → 주문 상세 → 재고 → 쿠폰 → 포인트 → 이력 → 주문 (브랜드 승인 때도 같은 순서) */
	private void complete(Orders o, int requestNo, Calc c, String reasonType, String reason, MemberRefundAccount account, LocalDateTime now,
			String actor, String actorType, String itemReason) {
		String orderNo = o.getOrderNo();
		String member = o.getMemberId();
		int cancelNo = paymentService.refundOrder(o, requestNo, c.refund, reasonType, reason, account, actor);

		for (LineCalc l : c.lines) {
			cancelMapper.insertCancelItem(orderNo, cancelNo, l.item.getItemNo(), l.qty, l.cancelAmount(), l.point, l.shipRefund, l.shipDeduct,
					l.couponDeduct, actor);
			int before = l.item.getQuantity() - l.item.getCancelledQty();
			if (l.remainAfter == 0) {
				cancelMapper.markItemCancelled(orderNo, l.item.getItemNo(), actor);
				orderMapper.insertItemHistory(orderNo, l.item.getItemNo(), l.item.getStatus(), "CANCELLED", actorType, itemReason, actor);
			}
			cancelMapper.shrinkReadyShipment(orderNo, l.item.getItemNo(), l.remainAfter);
			int earn = l.item.getEarnPoint() == null ? 0 : l.item.getEarnPoint();
			if (earn > 0) {
				cancelMapper.updateEarnPoint(orderNo, l.item.getItemNo(), (int) ((long) earn * l.remainAfter / before), actor);
			}
		}

		cancelMapper.deleteEmptyReadyShipments(orderNo);

		// 재고 복원 (차감과 같은 순서: 상품·옵션)
		List<LineCalc> byOption = new ArrayList<>(c.lines);
		byOption.sort(Comparator.comparing((LineCalc l) -> l.item.getProductCode()).thenComparing(l -> l.item.getOptionNo()));
		for (LineCalc l : byOption) {
			stockMapper.restore(l.item.getProductCode(), l.item.getOptionNo(), l.qty, actor);
			ProductStockHistory h = new ProductStockHistory();
			h.setProductCode(l.item.getProductCode());
			h.setOptionNo(l.item.getOptionNo());
			h.setHistoryNo(stockMapper.nextHistoryNo(l.item.getProductCode(), l.item.getOptionNo()));
			h.setChangeType("ORDER_RESTORE");
			h.setChangeQty(l.qty);
			h.setAfterStockQty(stockMapper.findStock(l.item.getProductCode(), l.item.getOptionNo()));
			h.setOrderNo(orderNo);
			h.setItemNo(l.item.getItemNo());
			h.setCancelPaymentNo(cancelNo);
			h.setActorType(actorType);
			h.setReason("주문 취소");
			h.setCreatedBy(actor);
			h.setUpdatedBy(actor);
			stockMapper.insertHistory(h);
		}

		// 쿠폰: 적용 상품을 모두 취소했거나 최소 주문 금액이 깨지면 회원 쿠폰을 돌려줌(기한이 남았을 때)
		for (CouponHit h : c.coupons) {
			boolean restored = couponMapper.restore(h.coupon.memberId(), h.coupon.memberCouponNo(), now, actor) > 0;
			if (restored || h.deduct > 0) {
				cancelMapper.markCouponRecovered(orderNo, h.coupon.useNo(), h.deduct > 0 ? cancelNo : null, restored ? now : null, actor);
			}
		}

		if (member != null && c.pointRefund > 0) {
			pointService.restore(member, (int) c.pointRefund, orderNo, "주문 취소 포인트 환원", actor, now);
		}
		cancelMapper.insertHistory(orderNo, requestNo, "REFUND_COMPLETE", "COMPLETED", "COMPLETED", "SYSTEM", null, cancelNo, "SYSTEM");
		cancelMapper.insertHistory(orderNo, requestNo, "STOCK_RESTORE", "COMPLETED", "COMPLETED", "SYSTEM", null, cancelNo, "SYSTEM");
		if (c.orderAllCancelled) {
			cancelMapper.markOrderCancelled(orderNo, now, actor);
		}
	}

	/** 브랜드 승인 전 취소 신청 철회 */
	@Transactional
	public void withdraw(String memberId, String orderNo, int requestNo) {
		ownOrder(memberId, orderNo, true);
		OrderCancelRequest r = cancelMapper.lockRequest(orderNo, requestNo);
		if (r == null) {
			throw new OrderNotFoundException();
		}
		if (!"REQUESTED".equals(r.getStatus())) {
			throw new OrderException("WITHDRAWN".equals(r.getStatus()) ? "이미 철회한 신청입니다." : "이미 처리된 신청입니다.");
		}
		cancelMapper.closeRequest(orderNo, requestNo, "WITHDRAWN", now(), memberId);
		cancelMapper.insertHistory(orderNo, requestNo, "WITHDRAW", "REQUESTED", "WITHDRAWN", "CUSTOMER", null, null, memberId);
	}

	// ---------------------------------------------------------------- 승인·거부 (브랜드 관리자, 운영자)

	/**
	 * 브랜드 승인: 신청 상태이고 신청한 상품에 송장이 붙지 않았으면 신청한 줄을 그대로 취소 완료(고객 바로 취소와 같은 순서로 환불·재고·쿠폰·포인트,
	 * 처리 주체 BRAND). 계좌 환불 결제인데 고객 환불 계좌가 없으면 승인할 수 없음
	 *
	 * @param handler 브랜드 관리자 또는 운영자 (처리할 수 없는 브랜드 신청이면 없는 신청)
	 */
	@Transactional
	public CancelView.Part approve(String orderNo, int requestNo, OrderHandler handler) {
		String actor = handler.actor();
		Orders o = orderNo == null ? null : orderMapper.lockOrder(orderNo);
		OrderCancelRequest r = o == null ? null : cancelMapper.lockRequest(orderNo, requestNo);
		if (r == null || !handler.brandIds().contains(r.getBrandId())) {
			throw new OrderNotFoundException();
		}
		requireOpen(r);
		if (!"PAID".equals(o.getStatus())) {
			throw new OrderException("결제 완료 상태가 아닌 주문입니다.");
		}
		Map<Integer, Integer> picks = new LinkedHashMap<>();
		cancelMapper.findRequestItems(orderNo, requestNo).forEach(p -> picks.put(p.itemNo(), p.quantity()));
		State st = new State(o);
		for (var e : picks.entrySet()) { // 이 신청 수량은 진행 중 신청 수량에서 빼고 계산
			CancelRows.ItemRow i = st.byNo.get(e.getKey());
			i.setRequestedQty(i.getRequestedQty() - e.getValue());
			if (i.isShippedOut()) {
				throw new OrderException("송장을 입력한 상품이 있어 승인할 수 없습니다. 거부하고 배송 완료 후 반품을 안내해 주세요.");
			}
		}
		Calc c = calc(st, r.getBrandId(), picks, r.getCancelReasonType());
		LocalDateTime now = now();
		MemberRefundAccount account = null;
		if (RefundAccountService.accountReason(paymentMapper.findCompletedPay(orderNo), now) != null) {
			account = o.getMemberId() != null ? accounts.find(o.getMemberId())
					: RefundAccountService.of(r.getBankCode(), r.getAccountNoEnc(), r.getAccountHolder(), r.getHolderVerifiedAt());
			if (account == null) {
				throw new OrderException("계좌로 환불해야 하는 결제인데 고객의 환불 계좌가 없어 승인할 수 없습니다."
						+ (o.getMemberId() == null ? " 고객이 비회원 주문의 취소·반품·교환 내역에서 계좌를 입력한 뒤 처리해 주세요." : ""));
			}
		}
		cancelMapper.closeRequest(orderNo, requestNo, "COMPLETED", now, actor);
		cancelMapper.insertHistory(orderNo, requestNo, "COMPLETE", "REQUESTED", "COMPLETED", handler.actorType(), handler.reason(), null, actor);
		complete(o, requestNo, c, r.getCancelReasonType(), r.getCancelReason(), account, now, actor, handler.actorType(),
				handler.note(("ADMIN".equals(handler.actorType()) ? "운영자" : "브랜드") + " 취소 승인"));
		return new CancelView.Part(r.getBrandId(), c.brandNameEn, requestNo, true, c.refund, c.pointRefund);
	}

	/** 브랜드 거부 (이미 출고했거나 출고 직전): 거부 사유는 고객에게 보이는 문장 */
	@Transactional
	public void reject(String orderNo, int requestNo, String reason, OrderHandler handler) {
		String actor = handler.actor();
		String text = reason == null ? "" : reason.strip();
		if (text.isEmpty()) {
			throw new OrderException("거부 사유를 적어 주세요. 고객에게 그대로 보입니다.");
		}
		if (text.length() > 200) {
			throw new OrderException("거부 사유는 200자까지 쓸 수 있습니다.");
		}
		OrderCancelRequest r = orderNo == null ? null : cancelMapper.lockRequest(orderNo, requestNo);
		if (r == null || !handler.brandIds().contains(r.getBrandId())) {
			throw new OrderNotFoundException();
		}
		requireOpen(r);
		cancelMapper.rejectRequest(orderNo, requestNo, text, now(), actor);
		cancelMapper.insertHistory(orderNo, requestNo, "REJECT", "REQUESTED", "REJECTED", handler.actorType(), text, null, actor);
	}

	// ---------------------------------------------------------------- 운영자가 대신 취소

	/** 운영자 취소의 예상 환불 (저장하지 않음) */
	@Transactional(readOnly = true)
	public CancelView.Estimate estimateByAdmin(String orderNo, String brandId, Map<Integer, Integer> picks, String reasonType) {
		Orders o = orderMapper.findOrder(orderNo);
		if (o == null) {
			throw new OrderNotFoundException();
		}
		requirePaid(o);
		return calc(new State(o, true), brandId, picks, adminReason(reasonType)).view();
	}

	/**
	 * 운영자 취소: 송장을 넣기 전 상품을 브랜드 승인 없이 바로 취소 완료 (신청 주체 ADMIN). 한 번에 브랜드 하나.
	 *
	 * @param accountInput 계좌 환불인데 등록된 계좌가 없을 때 고객에게 확인해 적은 계좌 (결제 취소 행에만 남고 회원 환불 계좌로 저장하지 않음)
	 */
	@Transactional
	public CancelView.Part cancelByAdmin(String orderNo, String brandId, Map<Integer, Integer> picks, String reasonType,
			ClaimRequest.Account accountInput, OrderHandler handler) {
		Orders o = orderNo == null ? null : orderMapper.lockOrder(orderNo);
		if (o == null) {
			throw new OrderNotFoundException();
		}
		requirePaid(o);
		String type = adminReason(reasonType);
		Calc c = calc(new State(o, true), brandId, picks, type);
		LocalDateTime now = now();
		String actor = handler.actor();
		MemberRefundAccount account = null;
		if (RefundAccountService.accountReason(paymentMapper.findCompletedPay(orderNo), now) != null) {
			account = accountInput != null ? accounts.save(OrderOwner.GUEST, accountInput.bankCode(), accountInput.accountNo(), accountInput.holder(), now)
					: o.getMemberId() == null ? null : accounts.find(o.getMemberId());
			if (account == null) {
				throw new OrderException("계좌로 환불해야 하는 결제입니다. 고객에게 확인한 환불 계좌를 입력해 주세요.");
			}
		}
		int no = cancelMapper.nextRequestNo(orderNo);
		OrderCancelRequest r = new OrderCancelRequest();
		r.setOrderNo(orderNo);
		r.setCancelRequestNo(no);
		r.setBrandId(brandId);
		r.setRequesterType("ADMIN");
		r.setCancelReasonType(type);
		r.setCancelReason(handler.reason());
		r.setIsApprovalRequired("N");
		r.setStatus("COMPLETED");
		r.setClosedAt(now);
		r.setCreatedAt(now);
		r.setCreatedBy(actor);
		r.setUpdatedBy(actor);
		cancelMapper.insertRequest(r);
		for (LineCalc l : c.lines) {
			cancelMapper.insertRequestItem(orderNo, no, l.item.getItemNo(), brandId, l.qty, actor);
		}
		cancelMapper.insertHistory(orderNo, no, "REQUEST", null, "REQUESTED", "ADMIN", handler.reason(), null, actor);
		cancelMapper.insertHistory(orderNo, no, "COMPLETE", "REQUESTED", "COMPLETED", "ADMIN", handler.reason(), null, actor);
		complete(o, no, c, type, handler.reason(), account, now, actor, "ADMIN", handler.note("운영자 주문 취소"));
		return new CancelView.Part(brandId, c.brandNameEn, no, true, c.refund, c.pointRefund);
	}

	private static String adminReason(String type) {
		if (type == null || !ADMIN_REASONS.containsKey(type)) {
			throw new OrderException("취소 사유를 골라 주세요.");
		}
		return type;
	}

	private static void requireOpen(OrderCancelRequest r) {
		if (!"REQUESTED".equals(r.getStatus())) {
			throw new OrderException("WITHDRAWN".equals(r.getStatus()) ? "고객이 철회한 신청입니다." : "이미 처리된 신청입니다.");
		}
	}

	// ---------------------------------------------------------------- 환불 계산

	private record LineCalc(CancelRows.ItemRow item, int qty, long amount, long discount, long point, long shipRefund, long shipDeduct,
			long couponDeduct, int remainAfter) {
		long base() {
			return amount - discount - point;
		}

		long cancelAmount() {
			return base() + shipRefund - shipDeduct - couponDeduct;
		}

		LineCalc with(long shipRefund, long shipDeduct, long couponDeduct) {
			return new LineCalc(item, qty, amount, discount, point, shipRefund, shipDeduct, couponDeduct, remainAfter);
		}
	}

	private record CouponHit(CancelRows.CouponRow coupon, long deduct) {
	}

	private record Calc(String brandId, String brandNameEn, List<LineCalc> lines, List<CouponHit> coupons, long refund, long pointRefund,
			boolean needsApproval, boolean orderAllCancelled, List<String> notes) {
		CancelView.Estimate view() {
			long amount = lines.stream().mapToLong(LineCalc::amount).sum();
			long discount = lines.stream().mapToLong(LineCalc::discount).sum();
			long ship = lines.stream().mapToLong(LineCalc::shipRefund).sum();
			long deduct = lines.stream().mapToLong(LineCalc::shipDeduct).sum();
			long coupon = lines.stream().mapToLong(LineCalc::couponDeduct).sum();
			return new CancelView.Estimate(amount, discount, pointRefund, ship, deduct, coupon, refund, pointRefund, needsApproval, !needsApproval, List.of(), notes);
		}
	}

	/** 한 번에 처리할 브랜드 하나 (고른 줄과 계산) */
	private record Step(String brandId, Map<Integer, Integer> picks, Calc calc) {
	}

	/**
	 * 고른 줄을 브랜드로 나눠 처리 순서대로 계산: 바로 취소할 브랜드(고른 상품이 모두 주문 접수)를 먼저, 금액이 큰 브랜드부터
	 * (여러 브랜드에 걸친 장바구니 쿠폰의 최소 주문 금액이 깨지면 남은 할인을 앞 브랜드 환불에서 빼므로 큰 브랜드가 먼저).
	 * 앞 브랜드 결과를 상태에 반영해 다음 브랜드를 계산하므로 브랜드마다 따로 처리한 실제 환불과 같음
	 */
	private List<Step> plan(State st, Map<Integer, Integer> picks, String reasonType) {
		if (picks.isEmpty()) {
			throw new OrderException("취소할 상품을 골라 주세요.");
		}
		Map<String, Map<Integer, Integer>> byBrand = new LinkedHashMap<>();
		for (var e : picks.entrySet()) {
			CancelRows.ItemRow i = st.byNo.get(e.getKey());
			if (i == null) {
				throw new OrderException("주문에 없는 상품입니다.");
			}
			byBrand.computeIfAbsent(i.getBrandId(), k -> new LinkedHashMap<>()).put(e.getKey(), e.getValue());
		}
		List<String> brands = new ArrayList<>(byBrand.keySet());
		brands.sort(Comparator.comparing((String b) -> byBrand.get(b).keySet().stream().anyMatch(n -> "PREPARING".equals(st.byNo.get(n).getStatus())))
				.thenComparing(b -> -byBrand.get(b).entrySet().stream()
						.mapToLong(e -> (st.byNo.get(e.getKey()).getSalePrice() + st.byNo.get(e.getKey()).getExtraPrice()) * e.getValue()).sum()));
		List<Step> steps = new ArrayList<>();
		for (String b : brands) {
			Calc c = calc(st, b, byBrand.get(b), reasonType);
			st.apply(c);
			steps.add(new Step(b, byBrand.get(b), c));
		}
		return steps;
	}

	/** 취소 계산에 쓰는 주문의 지금 상태 (여러 브랜드를 차례로 계산할 때 앞 브랜드 결과를 반영) */
	private final class State {
		final String orderNo;
		final boolean byAdmin; // 운영자 취소: 상품 준비중이어도 브랜드 확인 없이
		final List<CancelRows.ItemRow> items;
		final Map<Integer, CancelRows.ItemRow> byNo = new HashMap<>();
		final List<CancelRows.CouponRow> openCoupons;
		final List<CancelRows.AllocRow> allocs;
		final List<OrderBrand> brands;
		final Map<String, CancelRows.ShippingDone> shipDone = new HashMap<>();

		State(Orders o) {
			this(o, false);
		}

		State(Orders o, boolean byAdmin) {
			this.byAdmin = byAdmin;
			orderNo = o.getOrderNo();
			items = cancelMapper.findItems(orderNo);
			items.forEach(i -> byNo.put(i.getItemNo(), i));
			openCoupons = new ArrayList<>(cancelMapper.findOpenCoupons(orderNo));
			allocs = cancelMapper.findAllocs(orderNo);
			brands = orderMapper.findBrands(orderNo);
		}

		CancelRows.ShippingDone shipDone(String brandId) {
			return shipDone.computeIfAbsent(brandId, b -> cancelMapper.findShippingDone(orderNo, b));
		}

		OrderBrand brand(String brandId) {
			return brands.stream().filter(x -> x.getBrandId().equals(brandId)).findFirst().orElseThrow(OrderNotFoundException::new);
		}

		/** 바로 취소면 취소 수량·상태·쿠폰·배송비를, 취소 신청이면 신청 중 수량을 반영 */
		void apply(Calc c) {
			for (LineCalc l : c.lines) {
				CancelRows.ItemRow i = byNo.get(l.item.getItemNo());
				if (c.needsApproval) {
					i.setRequestedQty(i.getRequestedQty() + l.qty);
					continue;
				}
				i.setCancelledQty(i.getCancelledQty() + l.qty);
				if (l.remainAfter == 0) {
					i.setStatus("CANCELLED");
				}
			}
			if (c.needsApproval) {
				return;
			}
			Set<Integer> hit = new HashSet<>();
			c.coupons.forEach(h -> hit.add(h.coupon.useNo()));
			openCoupons.removeIf(cp -> hit.contains(cp.useNo()));
			CancelRows.ShippingDone d = shipDone(c.brandId);
			shipDone.put(c.brandId, new CancelRows.ShippingDone(d.refunded() + c.lines.stream().mapToLong(LineCalc::shipRefund).sum(),
					d.deducted() + c.lines.stream().mapToLong(LineCalc::shipDeduct).sum()));
		}
	}

	private Calc calc(State st, String brandId, Map<Integer, Integer> picks, String reasonType) {
		String orderNo = st.orderNo;
		List<CancelRows.ItemRow> items = st.items;
		Map<Integer, CancelRows.ItemRow> byNo = st.byNo;
		if (brandId == null || items.stream().noneMatch(i -> brandId.equals(i.getBrandId()))) {
			throw new OrderException("취소할 브랜드 상품을 골라 주세요.");
		}
		if (picks.isEmpty()) {
			throw new OrderException("취소할 상품을 골라 주세요.");
		}

		// 쿠폰 배분: 아직 회수하지 않은 쿠폰만 줄의 할인 몫이 됨(회수한 쿠폰의 남은 할인은 그 회차에 이미 뺌)
		List<CancelRows.CouponRow> openCoupons = st.openCoupons;
		Set<Integer> openUse = new HashSet<>();
		openCoupons.forEach(cp -> openUse.add(cp.useNo()));
		Map<Integer, List<CancelRows.AllocRow>> allocs = new HashMap<>();
		Map<Integer, List<CancelRows.AllocRow>> itemAllocs = new HashMap<>();
		for (CancelRows.AllocRow a : st.allocs) {
			allocs.computeIfAbsent(a.useNo(), k -> new ArrayList<>()).add(a);
			if (openUse.contains(a.useNo())) {
				itemAllocs.computeIfAbsent(a.itemNo(), k -> new ArrayList<>()).add(a);
			}
		}

		// 1. 줄마다 상품 몫 (할인은 쿠폰 배분마다, 포인트는 줄마다 누적 수량 비율의 차이)
		List<LineCalc> lines = new ArrayList<>();
		Map<Integer, Integer> remain = new HashMap<>();
		items.forEach(i -> remain.put(i.getItemNo(), i.getQuantity() - i.getCancelledQty()));
		boolean needsApproval = false;
		for (var e : picks.entrySet()) {
			CancelRows.ItemRow i = byNo.get(e.getKey());
			if (i == null || !brandId.equals(i.getBrandId())) {
				throw new OrderException("주문에 없는 상품입니다.");
			}
			int q = e.getValue();
			if (i.cancellable() <= 0) {
				throw new OrderException(i.getProductName() + ": " + blocked(i));
			}
			if (q < 1 || q > i.cancellable()) {
				throw new OrderException(i.getProductName() + "은(는) 1~" + i.cancellable() + "개 취소할 수 있습니다.");
			}
			needsApproval |= !st.byAdmin && "PREPARING".equals(i.getStatus());
			int prev = i.getCancelledQty();
			long discount = itemAllocs.getOrDefault(i.getItemNo(), List.of()).stream()
					.mapToLong(a -> share(a.discountAmount(), prev + q, i.getQuantity()) - share(a.discountAmount(), prev, i.getQuantity())).sum();
			long point = share(i.getPointAmount(), prev + q, i.getQuantity()) - share(i.getPointAmount(), prev, i.getQuantity());
			remain.put(i.getItemNo(), remain.get(i.getItemNo()) - q);
			lines.add(new LineCalc(i, q, (i.getSalePrice() + i.getExtraPrice()) * q, discount, point, 0, 0, 0, remain.get(i.getItemNo())));
		}
		lines.sort(Comparator.comparing(l -> l.item.getItemNo()));
		List<String> notes = new ArrayList<>();

		// 2. 배송비: 브랜드 상품을 모두 취소하면 돌려줌, 무료 배송 기준 아래로 떨어지면 처음 배송비를 뺌(고객 사유)
		OrderBrand b = st.brand(brandId);
		CancelRows.ShippingDone done = st.shipDone(brandId);
		// 배송된 뒤 반품한 상품이 있으면 그 배송비는 이미 쓴 것이라 나머지를 다 취소해도 돌려주지 않음
		boolean brandReturned = items.stream().anyMatch(i -> brandId.equals(i.getBrandId()) && "RETURNED".equals(i.getStatus()));
		boolean brandGone = items.stream().filter(i -> brandId.equals(i.getBrandId())).allMatch(i -> remain.get(i.getItemNo()) == 0);
		long shipRefund = 0;
		long shipDeduct = 0;
		if (brandGone) {
			shipRefund = brandReturned ? 0 : Math.max(0, b.getShippingFee() + done.deducted() - done.refunded());
			if (shipRefund > 0) {
				notes.add(String.format("%s 상품을 모두 취소해 배송비 %,d원을 돌려드립니다.", b.getBrandNameEn(), shipRefund));
			}
		} else if (!NOT_CUSTOMER.contains(reasonType) && done.deducted() == 0 && b.getShippingFee() - b.getExtraShippingFee() == 0) {
			BrandShippingPolicy p = brandMapper.findShippingPolicy(brandId);
			if (p != null && p.getFreeShippingMinAmount() != null && p.getBaseShippingFee() > 0) {
				long left = items.stream().filter(i -> brandId.equals(i.getBrandId()))
						.mapToLong(i -> (i.getSalePrice() + i.getExtraPrice()) * remain.get(i.getItemNo())).sum();
				if (left < p.getFreeShippingMinAmount()) {
					shipDeduct = p.getBaseShippingFee();
					notes.add(String.format("남은 상품 금액이 무료 배송 기준(%,d원) 아래라 처음 배송비 %,d원을 뺍니다.", p.getFreeShippingMinAmount(), shipDeduct));
				}
			}
		}

		// 3. 쿠폰: 적용 상품을 다 취소하면 돌려주고, 최소 주문 금액이 깨지면 남은 상품의 할인을 회수하고 돌려줌
		List<CouponHit> coupons = new ArrayList<>();
		long couponDeduct = 0;
		for (CancelRows.CouponRow cp : openCoupons) {
			List<CancelRows.AllocRow> rows = allocs.getOrDefault(cp.useNo(), List.of());
			boolean touched = rows.stream().anyMatch(a -> picks.containsKey(a.itemNo()));
			if (!touched) {
				continue;
			}
			if (rows.stream().allMatch(a -> remain.get(a.itemNo()) == 0)) {
				coupons.add(new CouponHit(cp, 0));
				notes.add(cp.couponName() + "은(는) 적용 상품을 모두 취소해 돌려드립니다(사용 기한이 남았을 때).");
				continue;
			}
			long left = rows.stream().mapToLong(a -> {
				CancelRows.ItemRow i = byNo.get(a.itemNo());
				return (i.getSalePrice() + i.getExtraPrice()) * remain.get(a.itemNo());
			}).sum();
			if (!OUR_FAULT.contains(reasonType) && cp.minOrderAmount() > 0 && left < cp.minOrderAmount()) {
				long d = rows.stream().mapToLong(a -> {
					CancelRows.ItemRow i = byNo.get(a.itemNo());
					int r = remain.get(a.itemNo());
					return r == 0 ? 0 : a.discountAmount() - share(a.discountAmount(), i.getQuantity() - r, i.getQuantity());
				}).sum();
				couponDeduct += d;
				coupons.add(new CouponHit(cp, d));
				notes.add(String.format("남은 상품 금액이 %s 최소 주문 금액(%,d원) 아래라 남은 상품의 할인 %,d원을 빼고 쿠폰은 돌려드립니다.", cp.couponName(),
						cp.minOrderAmount(), d));
			}
		}

		// 4. 배송비·쿠폰 회수를 고른 줄에 나눔 (상품 몫 비율, 끝수는 큰 줄)
		Map<Integer, Long> weights = new LinkedHashMap<>();
		lines.forEach(l -> weights.put(l.item.getItemNo(), Math.max(l.base(), 0) == 0 ? 1 : l.base()));
		Map<Integer, Long> sr = allocate(shipRefund, weights);
		Map<Integer, Long> sd = allocate(shipDeduct, weights);
		Map<Integer, Long> cd = allocate(couponDeduct, weights);
		List<LineCalc> fin = lines.stream()
				.map(l -> l.with(sr.get(l.item.getItemNo()), sd.get(l.item.getItemNo()), cd.get(l.item.getItemNo()))).toList();
		long refund = fin.stream().mapToLong(LineCalc::cancelAmount).sum();
		long pointRefund = fin.stream().mapToLong(LineCalc::point).sum();
		if (refund < 0) {
			throw new OrderException("이 상품만 취소하면 돌려받을 쿠폰 할인이 환불액보다 많습니다. 함께 산 상품을 모두 취소하거나 고객센터로 문의해 주세요.");
		}
		if (needsApproval) {
			notes.add(0, b.getBrandNameEn() + "에 상품 준비중인 상품이 있어 브랜드가 확인한 뒤 취소됩니다. 이미 출고했으면 취소가 거부될 수 있습니다.");
		}
		boolean allCancelled = items.stream().allMatch(i -> remain.get(i.getItemNo()) == 0 && !"RETURNED".equals(i.getStatus()));
		return new Calc(brandId, b.getBrandNameEn(), fin, coupons, refund, pointRefund, needsApproval, allCancelled, notes);
	}

	/** 금액 total의 qty분 중 n분 몫 (원 미만 버림, 누적으로 쓰면 마지막에 남은 끝수까지 정확히) */
	public static long share(Long total, int n, int qty) {
		return total == null || qty == 0 ? 0 : total * n / qty;
	}

	/** 금액을 무게 비율로 나눔 (끝수는 무게가 가장 큰 줄) */
	public static Map<Integer, Long> allocate(long amount, Map<Integer, Long> weights) {
		Map<Integer, Long> out = new LinkedHashMap<>();
		long sum = weights.values().stream().mapToLong(Long::longValue).sum();
		Integer biggest = null;
		long given = 0;
		for (var e : weights.entrySet()) {
			long v = sum == 0 ? 0 : amount * e.getValue() / sum;
			out.put(e.getKey(), v);
			given += v;
			if (biggest == null || e.getValue() > weights.get(biggest)) {
				biggest = e.getKey();
			}
		}
		if (biggest != null) {
			out.put(biggest, out.get(biggest) + amount - given);
		}
		return out;
	}

	// ----------------------------------------------------------------

	private static Map<Integer, Integer> picks(CancelOrderRequest req) {
		Map<Integer, Integer> m = new LinkedHashMap<>();
		if (req.lines() != null) {
			for (CancelOrderRequest.Pick p : req.lines()) {
				if (p != null && p.itemNo() != null && p.quantity() != null && p.quantity() > 0) {
					if (m.put(p.itemNo(), p.quantity()) != null) {
						throw new OrderException("같은 상품을 두 번 고를 수 없습니다.");
					}
				}
			}
		}
		return m;
	}

	private static String reasonType(CancelOrderRequest req, boolean required) {
		String t = req.reasonType();
		if (t == null || !REASONS.containsKey(t)) {
			if (required) {
				throw new OrderException("취소 사유를 골라 주세요.");
			}
			return "CHANGE_MIND";
		}
		return t;
	}

	private static String blocked(CancelRows.ItemRow i) {
		return switch (i.getStatus()) {
		case "CANCELLED" -> "이미 취소한 상품입니다.";
		case "SHIPPING", "DELIVERED" -> "이미 출고된 상품은 배송 완료 후 반품으로 신청해 주세요.";
		case "CONFIRMED" -> "구매 확정한 상품입니다.";
		case "RETURNED" -> "반품한 상품입니다.";
		default -> i.isShippedOut() ? "송장이 입력되어 취소할 수 없습니다. 배송 완료 후 반품으로 신청해 주세요."
				: i.getRequestedQty() > 0 ? "취소 신청이 진행 중입니다." : "이미 모두 취소한 상품입니다.";
		};
	}

	private String refundTo(Payment pay, boolean byAccount) {
		if (pay == null) {
			return null;
		}
		if (byAccount) {
			return "환불 계좌로 입금";
		}
		return switch (pay.getPayMethod()) {
		case "CARD" -> "카드 승인 취소";
		case "EASY_PAY" -> TossCodes.EASY_PAY_NAMES.getOrDefault(pay.getEasyPayProvider(), "간편결제") + " 결제 취소";
		case "BANK_TRANSFER" -> "결제한 계좌로 환불";
		case "MOBILE" -> "휴대폰 결제 취소";
		default -> "결제 취소";
		};
	}

	private Orders ownOrder(String memberId, String orderNo, boolean lock) {
		Orders o = orderNo == null ? null : lock ? orderMapper.lockOrder(orderNo) : orderMapper.findOrder(orderNo);
		if (!OrderOwner.owns(memberId, o)) {
			throw new OrderNotFoundException();
		}
		return o;
	}

	private static void requirePaid(Orders o) {
		if ("PAYMENT_WAITING".equals(o.getStatus())) {
			throw new OrderException("결제 전 주문은 주문 결과 화면에서 바로 취소할 수 있습니다.");
		}
		if (!"PAID".equals(o.getStatus())) {
			throw new OrderException("이미 취소된 주문입니다.");
		}
	}
}
