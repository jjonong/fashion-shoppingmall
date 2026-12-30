package com.fashionmall.delivery.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.brand.domain.BrandShippingPolicy;
import com.fashionmall.brand.mapper.BrandMapper;
import com.fashionmall.common.crypto.PersonalDataCrypto;
import com.fashionmall.common.photo.DemoPhotos;
import com.fashionmall.delivery.domain.DeliveryCarrier;
import com.fashionmall.delivery.domain.DeliveryClaim;
import com.fashionmall.delivery.domain.DeliveryClaimItem;
import com.fashionmall.delivery.domain.DeliveryClaimPickup;
import com.fashionmall.delivery.dto.ClaimRequest;
import com.fashionmall.delivery.dto.ClaimRows;
import com.fashionmall.delivery.dto.ClaimView;
import com.fashionmall.delivery.mapper.ClaimMapper;
import com.fashionmall.member.domain.MemberRefundAccount;
import com.fashionmall.member.service.RefundAccountService;
import com.fashionmall.order.domain.OrderDelivery;
import com.fashionmall.order.domain.OrderItem;
import com.fashionmall.order.domain.Orders;
import com.fashionmall.order.dto.MyItemRow;
import com.fashionmall.order.dto.OrderSheetView;
import com.fashionmall.order.dto.PayMethodPick;
import com.fashionmall.order.dto.PaymentStart;
import com.fashionmall.order.mapper.MyOrderMapper;
import com.fashionmall.order.mapper.OrderMapper;
import com.fashionmall.order.service.MyOrderService;
import com.fashionmall.order.service.OrderException;
import com.fashionmall.order.service.OrderOwner;
import com.fashionmall.order.service.OrderSheetService;
import com.fashionmall.payment.domain.Payment;
import com.fashionmall.payment.mapper.PaymentMapper;
import com.fashionmall.payment.pg.TossPaymentsClient;
import com.fashionmall.payment.service.PaymentIds;
import com.fashionmall.payment.service.PaymentService;
import com.fashionmall.payment.service.PaymentService.OrderNotFoundException;

/**
 * 반품·교환 신청 (고객 쪽). 승인·회수·검수·환불·재배송은 브랜드 관리자 기능에서.
 * <ul>
 * <li>배송 완료(구매 확정 전) 상품만, 주문 상세 1줄의 일부 수량도. 신청 1건 = 주문 상세 1줄(= 주문 브랜드 1개 안)
 * <li>기한: 고객 사유(단순 변심·사이즈·색상·기타)는 배송 완료 후 7일, 판매자 사유(불량·파손·오배송·지연)는 90일
 * (전자상거래법 17조: 표시·광고와 다르면 공급받은 날부터 3개월)
 * <li>귀책: 사유에서 기본값(브랜드가 검수 후 바꿀 수 있음). 고객 귀책이면 반품 배송비(편도)는 환불에서 차감, 교환 배송비(왕복)는
 * 신청할 때 결제(30분 안에 결제하지 않으면 자동 철회)
 * <li>교환: 같은 상품의 다른 판매 중 옵션, 추가 금액이 같고 재고가 있을 때만 (재고 차감은 브랜드 승인 때)
 * <li>계좌 환불이 필요한 결제(가상계좌, 지난달 휴대폰 결제)는 회원 환불 계좌가 있어야 반품 신청
 * <li>철회: 브랜드가 승인하기 전(신청 상태)만. 결제한 교환 배송비는 결제 취소로 돌려줌
 * </ul>
 */
@Service
public class ClaimService {

	public static final int CUSTOMER_DAYS = 7;
	public static final int SELLER_DAYS = 90;
	public static final int FEE_PAY_MINUTES = 30;

	public static final Map<String, String> REASONS = new LinkedHashMap<>();
	static {
		REASONS.put("CHANGE_MIND", "단순 변심");
		REASONS.put("SIZE", "사이즈 안 맞음");
		REASONS.put("COLOR", "색상 다름");
		REASONS.put("DEFECT", "상품 불량");
		REASONS.put("DAMAGED", "배송 중 파손");
		REASONS.put("WRONG_ITEM", "오배송");
		REASONS.put("DELAY", "배송 지연");
		REASONS.put("ETC", "기타");
	}
	static final Set<String> SELLER_REASONS = Set.of("DEFECT", "DAMAGED", "WRONG_ITEM", "DELAY");
	public static final Map<String, String> STATUS = Map.of("REQUESTED", "신청", "COLLECTING", "회수 중", "COLLECTED", "회수 완료(검수 중)",
			"RESHIPPING", "재배송 중", "COMPLETED", "완료", "REJECTED", "거부", "WITHDRAWN", "철회");
	public static final Map<String, String> ACTOR = Map.of("CUSTOMER", "고객", "BRAND", "브랜드", "ADMIN", "운영자", "SYSTEM", "자동");
	static final Map<String, String> CANCEL_STATUS = Map.of("REQUESTED", "취소 신청", "COMPLETED", "취소 완료", "REJECTED", "취소 거부",
			"WITHDRAWN", "취소 철회");
	static final Map<String, String> CANCEL_REASON = Map.of("CHANGE_MIND", "단순 변심", "OUT_OF_STOCK", "품절", "DELAY", "배송 지연",
			"ADMIN", "관리자 처리", "ETC", "기타");

	private final ClaimMapper claimMapper;
	private final MyOrderMapper myMapper;
	private final OrderMapper orderMapper;
	private final PaymentMapper paymentMapper;
	private final BrandMapper brandMapper;
	private final PaymentService paymentService;
	private final MyOrderService myOrderService;
	private final TossPaymentsClient toss;
	private final PaymentIds paymentIds;
	private final DemoPhotos photos;
	private final PersonalDataCrypto crypto;
	private final RefundAccountService accounts;
	private final ReturnRefundService refunds;
	private final Clock clock;

	public ClaimService(ClaimMapper claimMapper, MyOrderMapper myMapper, OrderMapper orderMapper, PaymentMapper paymentMapper,
			BrandMapper brandMapper, PaymentService paymentService, MyOrderService myOrderService, TossPaymentsClient toss,
			PaymentIds paymentIds, DemoPhotos photos, PersonalDataCrypto crypto, RefundAccountService accounts, ReturnRefundService refunds,
			Clock clock) {
		this.claimMapper = claimMapper;
		this.myMapper = myMapper;
		this.orderMapper = orderMapper;
		this.paymentMapper = paymentMapper;
		this.brandMapper = brandMapper;
		this.paymentService = paymentService;
		this.myOrderService = myOrderService;
		this.toss = toss;
		this.paymentIds = paymentIds;
		this.photos = photos;
		this.crypto = crypto;
		this.accounts = accounts;
		this.refunds = refunds;
		this.clock = clock;
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock).withNano(0);
	}

	// ---------------------------------------------------------------- 신청 화면

	@Transactional(readOnly = true)
	public ClaimView.Form form(String memberId, String orderNo, int itemNo) {
		Orders o = ownOrder(memberId, orderNo, false);
		MyItemRow r = myMapper.findItems(List.of(orderNo)).stream().filter(x -> x.getItemNo() == itemNo).findFirst()
				.orElseThrow(OrderNotFoundException::new);
		Target t = target(o, r);
		LocalDateTime now = now();
		BrandShippingPolicy policy = brandMapper.findShippingPolicy(r.getBrandId());

		List<ClaimView.ExchangeOption> options = claimMapper.findExchangeOptions(r.getProductCode(), r.getOptionNo(), r.getExtraPrice())
				.stream().map(x -> new ClaimView.ExchangeOption(x.optionNo(), x.brandColorName(), x.sizeLabel(), x.stockQty() <= 0)).toList();
		List<ClaimView.Estimate> estimates = new ArrayList<>();
		for (int q = 1; q <= t.claimable; q++) {
			estimates.add(estimate(o, r, q, policy));
		}

		OrderDelivery d = orderMapper.findDelivery(orderNo);
		ClaimView.Address pickup = d == null ? null
				: new ClaimView.Address(d.getRecipientName(), OrderSheetService.maskPhone(decryptOrNull(d.getRecipientPhoneEnc())),
						d.getZipcode(), d.getAddress1(), d.getAddress2());
		ClaimView.Address returnAddress = policy == null ? null
				: new ClaimView.Address(r.getBrandNameKo(), null, policy.getReturnZipcode(), policy.getReturnAddress1(),
						policy.getReturnAddress2());
		String accountReason = accountReason(orderNo, now);
		ClaimView.RefundAccount account = accounts.view(memberId);

		long unit = r.getSalePrice() + r.getExtraPrice();
		ClaimView.Item item = new ClaimView.Item(r.getItemNo(), r.getBrandId(), r.getBrandNameEn(), r.getProductCode(), r.getProductName(),
				r.getBrandColorName() + " / " + r.getSizeLabel(), r.getQuantity(), t.claimable, unit,
				(r.getListPrice() + r.getExtraPrice()) * r.getQuantity(), unit * r.getQuantity(),
				photos.product(r.getProductCode(), 0, 180, 240), "CONFIRMED".equals(r.getStatus()) ? "구매 확정" : "배송 완료");
		List<ClaimView.Code> reasons = REASONS.entrySet().stream().map(e -> new ClaimView.Code(e.getKey(), e.getValue())).toList();
		return new ClaimView.Form(myOrderService.summary(memberId), orderNo, o.getCreatedAt(), item, t.deliveredAt,
				t.deliveredAt.toLocalDate().plusDays(CUSTOMER_DAYS), t.deliveredAt.toLocalDate().plusDays(SELLER_DAYS),
				customerReasonOpen(r, t, now), "CONFIRMED".equals(r.getStatus()), reasons, List.copyOf(SELLER_REASONS),
				policy == null ? 0 : policy.getReturnShippingFee(), policy == null ? 0 : policy.getExchangeShippingFee(), returnAddress,
				options, estimates, pickup, accountReason != null, accountReason, account, RefundAccountService.banks(), carriers(),
				new OrderSheetView.Toss(toss.clientKey(), paymentIds.customerKey(memberId, o.getOrderSheetKey())));
	}

	/** 신청할 수 있는 상품인지 확인하고 배송 완료 시각·남은 수량 */
	private record Target(LocalDateTime deliveredAt, int claimable) {
	}

	private Target target(Orders o, OrderItem i) {
		if (!"PAID".equals(o.getStatus())) {
			throw new OrderException("결제가 끝난 주문만 반품·교환할 수 있습니다.");
		}
		switch (i.getStatus()) {
		case "DELIVERED", "CONFIRMED" -> {
			// 구매 확정한 상품은 판매자 사유만 (customerReasonOpen)
		}
		case "CANCELLED" -> throw new OrderException("취소한 상품입니다.");
		case "RETURNED" -> throw new OrderException("이미 반품한 상품입니다.");
		default -> throw new OrderException("배송이 끝난 뒤에 반품·교환을 신청할 수 있습니다.");
		}
		LocalDateTime deliveredAt = claimMapper.deliveredAt(o.getOrderNo(), i.getItemNo());
		if (deliveredAt == null) {
			throw new OrderException("배송이 끝난 뒤에 반품·교환을 신청할 수 있습니다.");
		}
		int claimable = i.getQuantity() - claimMapper.cancelledQty(o.getOrderNo(), i.getItemNo())
				- claimMapper.claimedQty(o.getOrderNo(), i.getItemNo());
		if (claimable <= 0) {
			throw new OrderException("이미 모든 수량을 반품·교환 신청했습니다.");
		}
		if (now().isAfter(deliveredAt.plusDays(SELLER_DAYS))) {
			throw new OrderException("반품·교환 신청 기한(배송 완료 후 " + SELLER_DAYS + "일)이 지났습니다.");
		}
		return new Target(deliveredAt, claimable);
	}

	/** 고객 사유(단순 변심·사이즈·색상·기타)로 신청할 수 있음: 배송 완료 후 7일 안이고 구매 확정 전 */
	private static boolean customerReasonOpen(OrderItem i, Target t, LocalDateTime now) {
		return !"CONFIRMED".equals(i.getStatus()) && !now.isAfter(t.deliveredAt.plusDays(CUSTOMER_DAYS));
	}

	/** 반품 q개의 예상 환불 (브랜드 검수 뒤 실제 환불과 같은 계산, 고객 사유·판매자 사유 둘 다) */
	private ClaimView.Estimate estimate(Orders o, OrderItem i, int q, BrandShippingPolicy policy) {
		Map<Integer, Integer> pick = Map.of(i.getItemNo(), q);
		ReturnRefundService.Calc c = refunds.calc(o, i.getBrandId(), pick, false, policy == null ? 0 : policy.getReturnShippingFee());
		ReturnRefundService.Calc s = refunds.calc(o, i.getBrandId(), pick, true, 0);
		return new ClaimView.Estimate(q, c.productAmount(), c.discountAmount(), c.pointRefund(), c.shippingDeduct(), c.couponDeduct(),
				s.shippingRefund(), c.refund(), s.refund(), "CONFIRMED".equals(i.getStatus()) ? s.earnCancel() : 0);
	}

	private String accountReason(String orderNo, LocalDateTime now) {
		return RefundAccountService.accountReason(paymentMapper.findCompletedPay(orderNo), now);
	}

	// ---------------------------------------------------------------- 신청

	@Transactional
	public ClaimView.Started request(String memberId, ClaimRequest req) {
		if (req == null || req.orderNo() == null || req.itemNo() == null) {
			throw new OrderException("반품·교환할 상품을 골라 주세요.");
		}
		Orders o = ownOrder(memberId, req.orderNo(), true);
		OrderItem i = myMapper.lockItem(req.orderNo(), req.itemNo());
		if (i == null) {
			throw new OrderNotFoundException();
		}
		Target t = target(o, i);
		LocalDateTime now = now();

		String type = req.claimType();
		if (!"RETURN".equals(type) && !"EXCHANGE".equals(type)) {
			throw new OrderException("반품인지 교환인지 골라 주세요.");
		}
		int qty = req.quantity() == null ? 0 : req.quantity();
		if (qty < 1 || qty > t.claimable) {
			throw new OrderException("신청 수량은 1~" + t.claimable + "개입니다.");
		}
		String reasonType = req.reasonType();
		if (reasonType == null || !REASONS.containsKey(reasonType)) {
			throw new OrderException("신청 사유를 골라 주세요.");
		}
		String reason = req.reason() == null || req.reason().isBlank() ? null : req.reason().strip();
		if ("ETC".equals(reasonType) && reason == null) {
			throw new OrderException("기타 사유를 적어 주세요.");
		}
		if (reason != null && reason.length() > 500) {
			throw new OrderException("신청 사유는 500자까지 쓸 수 있습니다.");
		}
		boolean seller = SELLER_REASONS.contains(reasonType);
		if (!seller && !customerReasonOpen(i, t, now)) {
			if ("CONFIRMED".equals(i.getStatus())) {
				throw new OrderException("구매 확정한 상품은 불량·파손·오배송·배송 지연으로만 신청할 수 있습니다.");
			}
			throw new OrderException("단순 변심·사이즈·색상 사유는 배송 완료 후 " + CUSTOMER_DAYS + "일 안에 신청할 수 있습니다. 상품에 문제가 있으면 불량·파손·오배송으로 신청해 주세요.");
		}

		// 교환 옵션
		Integer exchangeOptionNo = null;
		if ("EXCHANGE".equals(type)) {
			if (req.exchangeOptionNo() == null) {
				throw new OrderException("교환으로 받을 옵션을 골라 주세요.");
			}
			ClaimRows.OptionRow opt = claimMapper.findExchangeOptions(i.getProductCode(), i.getOptionNo(), i.getExtraPrice()).stream()
					.filter(x -> x.optionNo() == req.exchangeOptionNo()).findFirst()
					.orElseThrow(() -> new OrderException("교환할 수 없는 옵션입니다. 같은 상품의 가격이 같은 다른 옵션만 고를 수 있습니다."));
			if (opt.stockQty() < qty) {
				throw new OrderException("고른 옵션의 재고가 부족합니다. 다른 옵션을 고르거나 반품으로 신청해 주세요.");
			}
			exchangeOptionNo = opt.optionNo();
		}

		// 배송비
		BrandShippingPolicy policy = brandMapper.findShippingPolicy(i.getBrandId());
		long fee = seller || policy == null ? 0 : ("RETURN".equals(type) ? policy.getReturnShippingFee() : policy.getExchangeShippingFee());
		String feePayMethod = fee == 0 ? "NONE" : ("RETURN".equals(type) ? "REFUND_DEDUCT" : "PAYMENT");
		if ("PAYMENT".equals(feePayMethod)) {
			PaymentService.claimFeeMethod(req.payMethod());
		}

		// 환불 계좌 (비회원은 이 신청에 적어 두었다가 끝나면 비움)
		MemberRefundAccount guestAccount = null;
		if ("RETURN".equals(type) && accountReason(o.getOrderNo(), now) != null) {
			if (req.refundAccount() != null) {
				MemberRefundAccount a = accounts.save(memberId, req.refundAccount().bankCode(), req.refundAccount().accountNo(),
						req.refundAccount().holder(), now);
				guestAccount = OrderOwner.isGuest(memberId) ? a : null;
			} else if (accounts.find(memberId) == null) {
				throw new OrderException("계좌로 환불해야 하는 결제입니다. 환불 계좌를 입력해 주세요.");
			}
		}

		// 회수
		String method = req.pickupMethod() == null ? "PICKUP" : req.pickupMethod();
		if (!"PICKUP".equals(method) && !"SELF_SEND".equals(method)) {
			throw new OrderException("회수 방법을 골라 주세요.");
		}
		DeliveryClaimPickup pk = pickup(o.getOrderNo(), req.pickup(), method, memberId);
		if ("SELF_SEND".equals(method)) {
			String[] inv = invoice(req.carrierCode(), req.invoiceNo(), false);
			pk.setCarrierCode(inv[0]);
			pk.setInvoiceNo(inv[1]);
		}

		// 저장: 신청 → 회수 정보 → 상세 → 처리 이력
		int claimNo = claimMapper.nextClaimNo(o.getOrderNo());
		DeliveryClaim c = new DeliveryClaim();
		c.setOrderNo(o.getOrderNo());
		c.setClaimNo(claimNo);
		c.setBrandId(i.getBrandId());
		c.setClaimType(type);
		c.setClaimReasonType(reasonType);
		c.setClaimReason(reason);
		c.setFaultType(seller ? "SELLER" : "CUSTOMER");
		c.setClaimShippingFee(fee);
		c.setFeePayMethod(feePayMethod);
		c.setStatus("REQUESTED");
		if (guestAccount != null) {
			c.setBankCode(guestAccount.getBankCode());
			c.setAccountNoEnc(guestAccount.getAccountNoEnc());
			c.setAccountHolder(guestAccount.getAccountHolder());
			c.setHolderVerifiedAt(guestAccount.getHolderVerifiedAt());
		}
		c.setCreatedBy(memberId);
		c.setUpdatedBy(memberId);
		c.setCreatedAt(now);
		claimMapper.insertClaim(c);
		pk.setClaimNo(claimNo);
		claimMapper.insertPickup(pk);
		DeliveryClaimItem ci = new DeliveryClaimItem();
		ci.setOrderNo(o.getOrderNo());
		ci.setClaimNo(claimNo);
		ci.setItemNo(i.getItemNo());
		ci.setBrandId(i.getBrandId());
		ci.setProductCode(exchangeOptionNo == null ? null : i.getProductCode());
		ci.setExchangeOptionNo(exchangeOptionNo);
		ci.setQuantity(qty);
		ci.setCreatedBy(memberId);
		ci.setUpdatedBy(memberId);
		claimMapper.insertItem(ci);
		claimMapper.insertHistory(o.getOrderNo(), claimNo, null, "REQUESTED", "CUSTOMER", null, memberId);

		PaymentStart start = null;
		if ("PAYMENT".equals(feePayMethod)) {
			start = paymentService.startClaimFee(o, claimNo, fee, i.getProductName(), req.payMethod(), memberId);
		}
		return new ClaimView.Started(o.getOrderNo(), claimNo, start);
	}

	private DeliveryClaimPickup pickup(String orderNo, ClaimRequest.Pickup in, String method, String actor) {
		OrderDelivery d = orderMapper.findDelivery(orderNo);
		DeliveryClaimPickup pk = new DeliveryClaimPickup();
		pk.setOrderNo(orderNo);
		pk.setPickupMethod(method);
		pk.setCreatedBy(actor);
		pk.setUpdatedBy(actor);
		if (in == null) {
			if (d == null) {
				throw new OrderException("회수지를 입력해 주세요.");
			}
			pk.setPickupName(d.getRecipientName());
			pk.setPickupPhoneEnc(d.getRecipientPhoneEnc());
			pk.setPickupZipcode(d.getZipcode());
			pk.setPickupAddress1(d.getAddress1());
			pk.setPickupAddress2(d.getAddress2());
			return pk;
		}
		String name = in.name() == null ? "" : in.name().strip();
		if (name.isEmpty() || name.length() > 50) {
			throw new OrderException("보내는 분 이름을 50자 안으로 입력해 주세요.");
		}
		String phone = in.phone() == null ? "" : in.phone().replaceAll("\\D", "");
		if (phone.isEmpty()) {
			if (d == null) {
				throw new OrderException("보내는 분 연락처를 입력해 주세요.");
			}
			pk.setPickupPhoneEnc(d.getRecipientPhoneEnc());
		} else if (!phone.matches("01\\d{8,9}")) {
			throw new OrderException("보내는 분 휴대폰 번호를 확인해 주세요.");
		} else {
			pk.setPickupPhoneEnc(crypto.encrypt(phone));
		}
		if (in.zipcode() == null || !in.zipcode().matches("\\d{5}") || in.address1() == null || in.address1().isBlank()) {
			throw new OrderException("회수지 주소를 우편번호 찾기로 입력해 주세요.");
		}
		String a2 = in.address2() == null || in.address2().isBlank() ? null : in.address2().strip();
		if (in.address1().length() > 200 || (a2 != null && a2.length() > 200)) {
			throw new OrderException("주소가 너무 깁니다.");
		}
		pk.setPickupName(name);
		pk.setPickupZipcode(in.zipcode());
		pk.setPickupAddress1(in.address1().strip());
		pk.setPickupAddress2(a2);
		return pk;
	}

	/** 택배사 + 송장 번호 (숫자만). 둘 다 비었으면 required가 아닐 때 [null, null] */
	private String[] invoice(String carrierCode, String invoiceNo, boolean required) {
		String no = invoiceNo == null ? "" : invoiceNo.replaceAll("[\\s-]", "");
		boolean noCarrier = carrierCode == null || carrierCode.isBlank();
		if (noCarrier && no.isEmpty() && !required) {
			return new String[] { null, null };
		}
		if (noCarrier || claimMapper.findCarriers().stream().noneMatch(x -> x.getCarrierCode().equals(carrierCode))) {
			throw new OrderException("택배사를 골라 주세요.");
		}
		if (!no.matches("\\d{8,30}")) {
			throw new OrderException("송장 번호는 숫자 8~30자리입니다.");
		}
		return new String[] { carrierCode, no };
	}

	// ---------------------------------------------------------------- 배송비 다시 결제 · 철회 · 회수 송장

	/** 교환 배송비 다시 결제 (결제창 실패·닫음 뒤) */
	@Transactional
	public PaymentStart payFee(String memberId, String orderNo, int claimNo, PayMethodPick pick) {
		Orders o = ownOrder(memberId, orderNo, true);
		DeliveryClaim c = ownClaim(orderNo, claimNo);
		if (!"PAYMENT".equals(c.getFeePayMethod()) || paymentMapper.findClaimFeePay(orderNo, claimNo) != null) {
			throw new OrderException("결제할 배송비가 없습니다.");
		}
		if (!"REQUESTED".equals(c.getStatus())) {
			throw new OrderException("이미 끝난 신청입니다.");
		}
		String name = orderMapper.findItems(orderNo).stream()
				.filter(x -> claimMapper.findClaimItems(orderNo, claimNo).stream().anyMatch(ci -> ci.getItemNo().equals(x.getItemNo())))
				.map(OrderItem::getProductName).findFirst().orElse("상품");
		return paymentService.startClaimFee(o, claimNo, c.getClaimShippingFee(), name, pick, memberId);
	}

	/** 고객 철회 (브랜드 승인 전만) → 돌려준 배송비 */
	@Transactional
	public long withdraw(String memberId, String orderNo, int claimNo) {
		ownOrder(memberId, orderNo, true);
		DeliveryClaim c = ownClaim(orderNo, claimNo);
		if (!"REQUESTED".equals(c.getStatus())) {
			throw new OrderException(switch (c.getStatus()) {
			case "WITHDRAWN" -> "이미 철회한 신청입니다.";
			case "REJECTED", "COMPLETED" -> "이미 끝난 신청입니다.";
			default -> "브랜드가 승인해 회수가 시작된 신청은 철회할 수 없습니다. 고객센터로 문의해 주세요.";
			});
		}
		return close(c, "CUSTOMER", null, memberId);
	}

	private long close(DeliveryClaim c, String actorType, String reason, String actor) {
		paymentService.failClaimFeeWaiting(c.getOrderNo(), c.getClaimNo(), "반품·교환 신청 철회", actor);
		long refunded = paymentService.refundClaimFee(c.getOrderNo(), c.getClaimNo(), "CHANGE_MIND", "반품·교환 신청 철회", actor);
		if (claimMapper.close(c.getOrderNo(), c.getClaimNo(), "WITHDRAWN", now(), actor) == 0) {
			throw new OrderException("이미 처리된 신청입니다.");
		}
		claimMapper.insertHistory(c.getOrderNo(), c.getClaimNo(), "REQUESTED", "WITHDRAWN", actorType, reason, actor);
		return refunded;
	}

	/** 직접 보낸 회수 송장 입력 (승인 전·회수 중) */
	@Transactional
	public void enterInvoice(String memberId, String orderNo, int claimNo, String carrierCode, String invoiceNo) {
		ownOrder(memberId, orderNo, true);
		DeliveryClaim c = ownClaim(orderNo, claimNo);
		DeliveryClaimPickup pk = claimMapper.findPickup(orderNo, claimNo);
		if (pk == null || !"SELF_SEND".equals(pk.getPickupMethod())) {
			throw new OrderException("택배 회수 요청이라 송장을 넣지 않아도 됩니다.");
		}
		if (!"REQUESTED".equals(c.getStatus()) && !"COLLECTING".equals(c.getStatus())) {
			throw new OrderException("송장을 넣을 수 없는 상태입니다.");
		}
		String[] inv = invoice(carrierCode, invoiceNo, true);
		claimMapper.updateInvoice(orderNo, claimNo, inv[0], inv[1], memberId);
	}

	/** 비회원 반품 신청의 환불 계좌를 넣거나 바꿈 (끝나기 전까지. 교환이 반품으로 바뀌었거나, 달이 바뀌어 계좌 환불이 된 휴대폰 결제 포함) */
	@Transactional
	public void changeGuestAccount(String owner, String orderNo, int claimNo, ClaimRequest.Account in) {
		ownOrder(owner, orderNo, true);
		DeliveryClaim c = ownClaim(orderNo, claimNo);
		LocalDateTime now = now();
		if (!OrderOwner.isGuest(owner)) {
			throw new OrderException("회원 주문은 회원 정보에 등록한 환불 계좌로 환불합니다.");
		}
		if (!"RETURN".equals(c.getClaimType()) || c.getClosedAt() != null || accountReason(orderNo, now) == null) {
			throw new OrderException("환불 계좌가 필요한 신청이 아닙니다.");
		}
		if (in == null) {
			throw new OrderException("환불 계좌를 입력해 주세요.");
		}
		claimMapper.updateRefundAccount(orderNo, claimNo, accounts.save(owner, in.bankCode(), in.accountNo(), in.holder(), now), owner);
	}

	// ---------------------------------------------------------------- 자동 철회 (배치)

	/** 배송비 결제 없이 30분이 지난 교환 신청 */
	@Transactional(readOnly = true)
	public List<DeliveryClaim> findFeeExpired() {
		return claimMapper.findFeeUnpaidBefore(now().minusMinutes(FEE_PAY_MINUTES));
	}

	@Transactional
	public boolean withdrawFeeExpired(String orderNo, int claimNo) {
		DeliveryClaim c = claimMapper.lockClaim(orderNo, claimNo);
		if (c == null || !"REQUESTED".equals(c.getStatus()) || paymentMapper.findClaimFeePay(orderNo, claimNo) != null
				|| !c.getCreatedAt().isBefore(now().minusMinutes(FEE_PAY_MINUTES))) {
			return false;
		}
		close(c, "SYSTEM", "교환 배송비를 " + FEE_PAY_MINUTES + "분 안에 결제하지 않아 자동 철회", "SYSTEM");
		return true;
	}

	// ---------------------------------------------------------------- 신청 내역

	@Transactional(readOnly = true)
	public ClaimView.Page list(String memberId) {
		return list(memberId, null);
	}

	/** 비회원이면 그 주문 한 건의 신청만 */
	@Transactional(readOnly = true)
	public ClaimView.Page list(String owner, String guestOrderNo) {
		String memberId = OrderOwner.isGuest(owner) ? null : owner;
		String orderNo = memberId == null ? guestOrderNo : null;
		String guestAccountReason = orderNo == null ? null : accountReason(orderNo, now()); // 비회원은 신청에 계좌를 적어 둠
		Map<String, String> carrierNames = new HashMap<>();
		for (DeliveryCarrier dc : claimMapper.findCarriers()) {
			carrierNames.put(dc.getCarrierCode(), dc.getCarrierName());
		}
		Map<String, List<ClaimView.Line>> lines = new HashMap<>();
		for (ClaimRows.LineRow l : claimMapper.findLines(memberId, orderNo)) {
			lines.computeIfAbsent(l.orderNo() + "-" + l.claimNo(), k -> new ArrayList<>()).add(new ClaimView.Line(l.itemNo(),
					l.productCode(), l.productName(), l.brandColorName() + " / " + l.sizeLabel(), l.quantity(), l.acceptedQuantity(),
					l.exchangeColorName() == null ? null : l.exchangeColorName() + " / " + l.exchangeSizeLabel(),
					photos.product(l.productCode(), 0, 180, 240)));
		}
		Map<String, List<ClaimView.Step>> steps = new HashMap<>();
		for (ClaimRows.StepRow s : claimMapper.findSteps(memberId, orderNo)) {
			steps.computeIfAbsent(s.orderNo() + "-" + s.claimNo(), k -> new ArrayList<>()).add(new ClaimView.Step(s.createdAt(),
					STATUS.getOrDefault(s.status(), s.status()), ACTOR.getOrDefault(s.actorType(), s.actorType()), s.reason()));
		}
		steps.values().forEach(l -> l.sort(Comparator.comparing(ClaimView.Step::at).reversed()));

		List<ClaimView.Claim> claims = new ArrayList<>();
		for (ClaimRows.ClaimRow c : claimMapper.findClaims(memberId, orderNo)) {
			String key = c.getOrderNo() + "-" + c.getClaimNo();
			boolean ret = "RETURN".equals(c.getClaimType());
			boolean requested = "REQUESTED".equals(c.getStatus());
			boolean feeWaiting = requested && "PAYMENT".equals(c.getFeePayMethod()) && c.getFeePaid() == 0;
			String feeText = switch (c.getFeePayMethod()) {
			case "REFUND_DEDUCT" -> String.format("반품 배송비 %,d원 (환불에서 차감)", c.getClaimShippingFee());
			case "PAYMENT" -> String.format("교환 배송비 %,d원 ", c.getClaimShippingFee())
					+ (c.getFeeRefunded() > 0 ? "(결제 취소)" : c.getFeePaid() > 0 ? "(결제 완료)" : "(결제 전)");
			default -> "SELLER".equals(c.getFaultType()) ? "판매자 사유라 배송비 없음" : null;
			};
			String pickupText = "SELF_SEND".equals(c.getPickupMethod()) ? "직접 보내기" : "택배 회수 요청";
			claims.add(new ClaimView.Claim(c.getOrderNo(), c.getClaimNo(), c.getClaimType(), ret ? "반품" : "교환", c.getStatus(),
					feeWaiting ? "배송비 결제 대기" : STATUS.getOrDefault(c.getStatus(), c.getStatus()), c.getCreatedAt(), c.getBrandNameEn(),
					REASONS.getOrDefault(c.getClaimReasonType(), "") + (c.getClaimReason() == null ? "" : " · " + c.getClaimReason()),
					"SELLER".equals(c.getFaultType()) ? "판매자 사유" : "고객 사유", c.getClaimShippingFee(), feeText, feeWaiting, pickupText,
					c.getCarrierCode() == null ? null : carrierNames.getOrDefault(c.getCarrierCode(), c.getCarrierCode()), c.getInvoiceNo(),
					c.getRejectReason(), c.getRefundAmount(), lines.getOrDefault(key, List.of()), steps.getOrDefault(key, List.of()),
					requested, feeWaiting,
					"SELF_SEND".equals(c.getPickupMethod()) && (requested || "COLLECTING".equals(c.getStatus())),
					ret && c.getClosedAt() == null ? guestAccountReason : null,
					accounts.view(RefundAccountService.of(c.getBankCode(), c.getAccountNoEnc(), c.getAccountHolder(), c.getHolderVerifiedAt()))));
		}

		Map<String, List<ClaimView.Line>> cancelLines = new HashMap<>();
		for (ClaimRows.CancelLineRow l : claimMapper.findCancelLines(memberId, orderNo)) {
			cancelLines.computeIfAbsent(l.orderNo() + "-" + l.cancelRequestNo(), k -> new ArrayList<>()).add(new ClaimView.Line(
					l.itemNo(), l.productCode(), l.productName(), l.brandColorName() + " / " + l.sizeLabel(), l.quantity(), null, null,
					photos.product(l.productCode(), 0, 180, 240)));
		}
		List<ClaimView.CancelRequest> cancels = claimMapper.findCancelRequests(memberId, orderNo).stream()
				.map(r -> new ClaimView.CancelRequest(r.orderNo(), r.cancelRequestNo(), r.status(),
						"REQUESTED".equals(r.status()) ? "취소 신청(브랜드 확인 중)" : CANCEL_STATUS.getOrDefault(r.status(), r.status()),
						r.createdAt(), r.brandNameEn(),
						CANCEL_REASON.getOrDefault(r.cancelReasonType(), "") + (r.cancelReason() == null ? "" : " · " + r.cancelReason()),
						r.rejectReason(), r.refundAmount(), r.pointRefund(), "REQUESTED".equals(r.status()), cancelLines.getOrDefault(r.orderNo() + "-" + r.cancelRequestNo(), List.of()),
						"REQUESTED".equals(r.status()) ? guestAccountReason : null,
						accounts.view(RefundAccountService.of(r.bankCode(), r.accountNoEnc(), r.accountHolder(), r.holderVerifiedAt()))))
				.toList();
		return new ClaimView.Page(myOrderService.summary(owner), claims, cancels, carriers(),
				new OrderSheetView.Toss(toss.clientKey(), paymentIds.customerKey(owner, orderNo)), RefundAccountService.banks());
	}

	// ----------------------------------------------------------------

	private Orders ownOrder(String memberId, String orderNo, boolean lock) {
		Orders o = lock ? orderMapper.lockOrder(orderNo) : orderMapper.findOrder(orderNo);
		if (!OrderOwner.owns(memberId, o)) {
			throw new OrderNotFoundException();
		}
		return o;
	}

	private DeliveryClaim ownClaim(String orderNo, int claimNo) {
		DeliveryClaim c = claimMapper.lockClaim(orderNo, claimNo);
		if (c == null) {
			throw new OrderNotFoundException();
		}
		return c;
	}

	private List<ClaimView.Code> carriers() {
		return claimMapper.findCarriers().stream().map(c -> new ClaimView.Code(c.getCarrierCode(), c.getCarrierName())).toList();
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

}
