package com.fashionmall.brand.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.brand.domain.BrandShippingPolicy;
import com.fashionmall.brand.dto.PartnerClaimView;
import com.fashionmall.brand.dto.PartnerView;
import com.fashionmall.brand.mapper.BrandMapper;
import com.fashionmall.brand.mapper.PartnerMapper;
import com.fashionmall.brand.web.PartnerUser;
import com.fashionmall.common.crypto.PersonalDataCrypto;
import com.fashionmall.delivery.domain.DeliveryClaim;
import com.fashionmall.delivery.domain.DeliveryClaimItem;
import com.fashionmall.delivery.dto.ClaimRows;
import com.fashionmall.delivery.mapper.ClaimMapper;
import com.fashionmall.delivery.service.ClaimService;
import com.fashionmall.delivery.service.ReturnRefundService;
import com.fashionmall.order.domain.OrderItem;
import com.fashionmall.order.domain.Orders;
import com.fashionmall.order.mapper.OrderMapper;
import com.fashionmall.order.service.OrderException;
import com.fashionmall.payment.mapper.PaymentMapper;
import com.fashionmall.payment.service.PaymentService;
import com.fashionmall.product.domain.ProductStockHistory;
import com.fashionmall.product.mapper.StockMapper;

/**
 * 브랜드 관리자 센터: 반품·교환 처리. 맡은 브랜드의 신청만(아니면 404, 운영자는 {@link OrderHandler}로 모든 브랜드), 처리마다 주문 → 신청 순서로 잠금.
 * <ol>
 * <li>신청 → 승인(회수중): 교환이면 교환 옵션 재고를 이때 차감(재배송할 상품 확보). 교환 배송비 결제 전이면 승인할 수 없음
 * <li>회수중 → 입고 확인(회수 완료): 회수 송장은 그 사이 입력
 * <li>회수 완료 → 검수: 승인 수량·재입고 수량·귀책. 반품은 환불하고 완료, 교환은 재배송 출고를 만들고 재배송중
 * <li>재배송중 → 완료: 재배송 출고가 배송 완료되면 자동 ({@link PartnerOrderService#demoDeliver})
 * </ol>
 * 거부는 신청·검수 단계에서(사유는 고객에게 보임). 신청 단계 거부는 받은 교환 배송비를 돌려주고, 검수 뒤 거부는 회수와 돌려보내는 데
 * 쓴 배송비라 돌려주지 않음. 교환 옵션이 품절이면 신청 단계에서 반품으로 전환할 수 있음.
 */
@Service
public class PartnerClaimService {

	public static final int PAGE_SIZE = 20;
	private static final Set<String> STATUSES = Set.of("TODO", "REQUESTED", "COLLECTING", "COLLECTED", "RESHIPPING", "CLOSED");
	private static final Pattern INVOICE = Pattern.compile("^[0-9]{8,20}$");

	private final ClaimMapper claimMapper;
	private final PartnerMapper partnerMapper;
	private final OrderMapper orderMapper;
	private final PaymentMapper paymentMapper;
	private final BrandMapper brandMapper;
	private final StockMapper stockMapper;
	private final PaymentService paymentService;
	private final ReturnRefundService refunds;
	private final PartnerLoginService loginService;
	private final PersonalDataCrypto crypto;
	private final Clock clock;

	public PartnerClaimService(ClaimMapper claimMapper, PartnerMapper partnerMapper, OrderMapper orderMapper, PaymentMapper paymentMapper,
			BrandMapper brandMapper, StockMapper stockMapper, PaymentService paymentService, ReturnRefundService refunds,
			PartnerLoginService loginService, PersonalDataCrypto crypto, Clock clock) {
		this.claimMapper = claimMapper;
		this.partnerMapper = partnerMapper;
		this.orderMapper = orderMapper;
		this.paymentMapper = paymentMapper;
		this.brandMapper = brandMapper;
		this.stockMapper = stockMapper;
		this.paymentService = paymentService;
		this.refunds = refunds;
		this.loginService = loginService;
		this.crypto = crypto;
		this.clock = clock;
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock).withNano(0);
	}

	// ---------------------------------------------------------------- 목록

	@Transactional(readOnly = true)
	public PartnerClaimView.Page claims(OrderHandler user, String brandId, String type, String status, int page) {
		return claims(user, brandId, null, type, status, page);
	}

	/** @param orderNo 한 주문의 신청만 (null이면 전체) */
	@Transactional(readOnly = true)
	public PartnerClaimView.Page claims(OrderHandler user, String brandId, String orderNo, String type, String status, int page) {
		Set<String> scope = user.scope(brandId);
		if (scope.isEmpty()) {
			return new PartnerClaimView.Page("ALL", "ALL", 1, 1, 0, List.of(), List.of());
		}
		String t = "RETURN".equals(type) || "EXCHANGE".equals(type) ? type : null;
		String st = status != null && STATUSES.contains(status) ? status : null;
		int total = claimMapper.countForPartner(scope, orderNo, t, st);
		int pages = Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
		int p = Math.min(Math.max(page, 1), pages);
		List<ClaimRows.PartnerRow> rows = claimMapper.findForPartner(scope, orderNo, t, st, (p - 1) * PAGE_SIZE, PAGE_SIZE);
		Map<String, String> carriers = new HashMap<>();
		List<PartnerView.Carrier> carrierList = partnerMapper.findCarriers();
		carrierList.forEach(c -> carriers.put(c.code(), c.name()));

		Map<String, List<PartnerClaimView.Line>> lines = new HashMap<>();
		Map<String, List<PartnerClaimView.Step>> steps = new HashMap<>();
		if (!rows.isEmpty()) {
			Collection<String> orderNos = rows.stream().map(ClaimRows.PartnerRow::getOrderNo).distinct().toList();
			for (ClaimRows.PartnerLineRow l : claimMapper.findPartnerLines(orderNos, scope)) {
				lines.computeIfAbsent(l.orderNo() + "-" + l.claimNo(), k -> new ArrayList<>())
						.add(new PartnerClaimView.Line(l.itemNo(), l.productCode(), l.productName(),
								PartnerOrderService.option(l.brandColorName(), l.sizeLabel()), l.quantity(), l.acceptedQuantity(), l.restockQty(),
								l.unitPrice(), l.exchangeColorName() == null ? null
										: PartnerOrderService.option(l.exchangeColorName(), l.exchangeSizeLabel()),
								l.exchangeStockQty(), "CONFIRMED".equals(l.itemStatus())));
			}
			for (ClaimRows.StepRow s : claimMapper.findPartnerSteps(orderNos, scope)) {
				steps.computeIfAbsent(s.orderNo() + "-" + s.claimNo(), k -> new ArrayList<>())
						.add(new PartnerClaimView.Step(s.createdAt(), ClaimService.STATUS.getOrDefault(s.status(), s.status()),
								ClaimService.ACTOR.getOrDefault(s.actorType(), s.actorType()), s.reason()));
			}
		}
		List<PartnerClaimView.Claim> out = rows.stream().map(c -> {
			String key = c.getOrderNo() + "-" + c.getClaimNo();
			return row(user, c, lines.getOrDefault(key, List.of()), steps.getOrDefault(key, List.of()), carriers);
		}).toList();
		return new PartnerClaimView.Page(t == null ? "ALL" : t, st == null ? "ALL" : st, p, pages, total, out, carrierList);
	}

	private PartnerClaimView.Claim row(OrderHandler user, ClaimRows.PartnerRow c, List<PartnerClaimView.Line> lines, List<PartnerClaimView.Step> steps,
			Map<String, String> carriers) {
		boolean requested = "REQUESTED".equals(c.getStatus());
		boolean feeWaiting = requested && "PAYMENT".equals(c.getFeePayMethod()) && c.getFeePaid() == 0;
		String feeText = switch (c.getFeePayMethod()) {
		case "REFUND_DEDUCT" -> String.format("%,d원 환불에서 차감", c.getClaimShippingFee());
		case "PAYMENT" -> String.format("%,d원 ", c.getClaimShippingFee())
				+ (c.getFeeRefunded() > 0 ? "결제 후 환불" : c.getFeePaid() > 0 ? "결제 완료" : "결제 전");
		default -> "배송비 없음";
		};
		return new PartnerClaimView.Claim(c.getOrderNo(), c.getClaimNo(), c.getBrandNameEn(), c.getClaimType(), typeName(c), c.getStatus(),
				feeWaiting ? "배송비 결제 대기" : ClaimService.STATUS.getOrDefault(c.getStatus(), c.getStatus()), c.getCreatedAt(), c.isMember(),
				ClaimService.REASONS.getOrDefault(c.getClaimReasonType(), c.getClaimReasonType()), c.getClaimReason(), c.getFaultType(), feeText,
				feeWaiting,
				requested && lines.stream().anyMatch(l -> l.exchangeOption() != null && (l.exchangeStock() == null || l.exchangeStock() < l.quantity())),
				c.getPickupMethod(), "SELF_SEND".equals(c.getPickupMethod()) ? "고객 직접 발송" : "택배 회수", user.showName(c.getPickupName()),
				PartnerOrderService.maskPhone(decryptOrNull(c.getPickupPhoneEnc())), c.getCarrierCode(),
				c.getCarrierCode() == null ? null : carriers.getOrDefault(c.getCarrierCode(), c.getCarrierCode()), c.getInvoiceNo(),
				c.getRejectReason(), c.getClosedAt(), c.getRefundAmount(), lines, steps,
				c.getReshipNo() == null ? null
						: new PartnerClaimView.Reship(c.getReshipNo(), c.getReshipStatus(),
								PartnerOrderService.SHIPMENT_STATUS.getOrDefault(c.getReshipStatus(), c.getReshipStatus()), c.getReshipCarrierCode(),
								c.getReshipCarrierCode() == null ? null : carriers.getOrDefault(c.getReshipCarrierCode(), c.getReshipCarrierCode()),
								c.getReshipInvoiceNo()));
	}

	/** 회수지 연락처·주소: 열 때마다 접속 기록 VIEW */
	@Transactional
	public PartnerClaimView.Pickup pickup(OrderHandler user, String orderNo, int claimNo, String ip, String userAgent) {
		ClaimRows.PickupRow r = claimMapper.findPickupContact(orderNo, claimNo);
		if (r == null || !user.brandIds().contains(r.brandId())) {
			throw new PartnerException.NotFound();
		}
		if (user instanceof PartnerUser p) { // 운영자는 AdminOrderService가 남김
			partnerMapper.lockLogin(p.brandUserId());
			loginService.log(p.brandUserId(), "VIEW", orderNo, "반품·교환 회수지 연락처·주소 조회", ip, userAgent);
		}
		return new PartnerClaimView.Pickup(r.pickupName(), PartnerOrderService.formatPhone(decryptOrNull(r.pickupPhoneEnc())), r.zipcode(),
				r.address1(), r.address2());
	}

	// ---------------------------------------------------------------- 신청 단계

	/** 승인: 신청 → 회수중. 교환이면 교환 옵션 재고 차감 */
	@Transactional
	public PartnerClaimView.Done approve(OrderHandler user, String orderNo, int claimNo) {
		Locked k = lock(user, orderNo, claimNo);
		require(k.claim, "REQUESTED", "이미 처리된 신청입니다.");
		log(user, k.claim, "승인");
		DeliveryClaim c = k.claim;
		String actor = user.actor();
		if (!isReturn(c)) {
			if ("PAYMENT".equals(c.getFeePayMethod()) && paymentMapper.findClaimFeePay(orderNo, claimNo) == null) {
				throw new PartnerException("고객이 교환 배송비를 아직 결제하지 않았습니다. 결제한 뒤 승인할 수 있습니다.");
			}
			for (DeliveryClaimItem i : byExchangeOption(k.items)) {
				if (stockMapper.deduct(i.getProductCode(), i.getExchangeOptionNo(), i.getQuantity(), actor) == 0) {
					throw new PartnerException("교환 옵션의 재고가 부족합니다. 반품으로 전환하거나 신청을 거부해 주십시오.");
				}
				stockHistory(c, i.getItemNo(), i.getProductCode(), i.getExchangeOptionNo(), "EXCHANGE", -i.getQuantity(), "교환 승인 재고 확보", user);
			}
		}
		move(c, "COLLECTING", null, typeName(c) + " 승인, " + (selfSend(orderNo, claimNo) ? "고객 발송 상품 입고 대기" : "회수 요청"), user);
		return new PartnerClaimView.Done(typeName(c) + " 신청을 승인했습니다." + (isReturn(c) ? "" : " 교환 옵션 재고를 확보했습니다."));
	}

	/** 교환 옵션 품절 → 반품으로 바꿈 (받은 교환 배송비는 돌려주고 고객 귀책이면 반품 배송비를 환불에서 차감). 승인은 따로 */
	@Transactional
	public PartnerClaimView.Done convertToReturn(OrderHandler user, String orderNo, int claimNo) {
		Locked k = lock(user, orderNo, claimNo);
		DeliveryClaim c = k.claim;
		require(c, "REQUESTED", "승인하기 전 신청만 반품으로 전환할 수 있습니다.");
		log(user, k.claim, "반품으로 전환");
		if (isReturn(c)) {
			throw new PartnerException("이미 반품 신청입니다.");
		}
		if (k.items.stream().allMatch(i -> stockMapper.findStock(i.getProductCode(), i.getExchangeOptionNo()) >= i.getQuantity())) {
			throw new PartnerException("교환 옵션의 재고가 있어 교환으로 처리할 수 있습니다.");
		}
		String actor = user.actor();
		paymentService.failClaimFeeWaiting(orderNo, claimNo, "교환 옵션 품절로 반품 전환", actor);
		long refunded = refundFee(c, "OUT_OF_STOCK", "교환 옵션 품절로 반품 전환", actor);
		long fee = "SELLER".equals(c.getFaultType()) ? 0 : returnFee(c.getBrandId());
		claimMapper.updateFault(orderNo, claimNo, "RETURN", c.getFaultType(), fee, fee == 0 ? "NONE" : "REFUND_DEDUCT", actor);
		claimMapper.clearExchangeOption(orderNo, claimNo, actor);
		claimMapper.insertHistory(orderNo, claimNo, "REQUESTED", "REQUESTED", user.actorType(), user.note("교환 옵션 품절로 반품 전환"), actor);
		return new PartnerClaimView.Done("반품 신청으로 전환했습니다." + (refunded > 0 ? String.format(" 고객이 결제한 교환 배송비 %,d원을 환불했습니다.", refunded) : "")
				+ " 이어서 승인해 주십시오.");
	}

	/** 거부 (신청·검수 단계): 사유는 고객에게 보임 */
	@Transactional
	public PartnerClaimView.Done reject(OrderHandler user, String orderNo, int claimNo, String reason) {
		String text = text(reason);
		if (text == null) {
			throw new PartnerException("거부 사유를 입력해 주십시오. 고객에게 공개됩니다.");
		}
		Locked k = lock(user, orderNo, claimNo);
		log(user, k.claim, "거부");
		DeliveryClaim c = k.claim;
		String actor = user.actor();
		long refunded = 0;
		if ("REQUESTED".equals(c.getStatus())) {
			paymentService.failClaimFeeWaiting(orderNo, claimNo, "교환 신청 거부", actor);
			refunded = refundFee(c, "ETC", "교환 신청 거부", actor);
		} else if ("COLLECTED".equals(c.getStatus())) {
			if (!isReturn(c)) {
				for (DeliveryClaimItem i : byExchangeOption(k.items)) {
					release(c, i, i.getQuantity(), "교환 거부, 확보한 재고 되돌림", user);
				}
			}
		} else {
			throw new PartnerException("신청 또는 검수 단계에서만 거부할 수 있습니다.");
		}
		move(c, "REJECTED", text, text, user);
		return new PartnerClaimView.Done(typeName(c) + " 신청을 거부했습니다."
				+ (refunded > 0 ? String.format(" 고객이 결제한 교환 배송비 %,d원을 환불했습니다.", refunded) : ""));
	}

	// ---------------------------------------------------------------- 회수

	/** 회수 송장 (회수중에만, 고객이 직접 보냈으면 고객이 넣은 송장을 고칠 때도) */
	@Transactional
	public PartnerClaimView.Done pickupInvoice(OrderHandler user, String orderNo, int claimNo, String carrierCode, String invoiceNo) {
		String no = invoiceNo == null ? "" : invoiceNo.replaceAll("[\\s-]", "");
		if (carrierCode == null || !partnerMapper.carrierActive(carrierCode)) {
			throw new PartnerException("택배사를 선택해 주십시오.");
		}
		if (!INVOICE.matcher(no).matches()) {
			throw new PartnerException("송장 번호는 숫자 8~20자리로 입력해 주십시오.");
		}
		Locked k = lock(user, orderNo, claimNo);
		require(k.claim, "COLLECTING", "회수 중인 신청만 회수 송장을 등록할 수 있습니다.");
		log(user, k.claim, "회수 송장 입력");
		claimMapper.updateInvoice(orderNo, claimNo, carrierCode, no, user.actor());
		return new PartnerClaimView.Done("회수 송장을 저장했습니다.");
	}

	/** 입고 확인: 회수중 → 회수 완료(검수) */
	@Transactional
	public PartnerClaimView.Done collected(OrderHandler user, String orderNo, int claimNo) {
		Locked k = lock(user, orderNo, claimNo);
		require(k.claim, "COLLECTING", "회수 중인 신청만 입고 확인할 수 있습니다.");
		log(user, k.claim, "입고 확인");
		move(k.claim, "COLLECTED", null, ("ADMIN".equals(user.actorType()) ? "운영자" : "브랜드") + " 입고 확인", user);
		return new PartnerClaimView.Done("입고를 확인했습니다. 상품을 검수해 주십시오.");
	}

	// ---------------------------------------------------------------- 검수

	/** 검수 입력을 신청과 맞춰 본 결과: 줄마다 승인·재입고 수량, 귀책 */
	private record Checked(Map<Integer, int[]> qty, String faultType, boolean faultChanged, boolean partial) {
		Map<Integer, Integer> accepted() {
			Map<Integer, Integer> m = new LinkedHashMap<>();
			qty.forEach((no, q) -> {
				if (q[0] > 0) {
					m.put(no, q[0]);
				}
			});
			return m;
		}
	}

	private Checked check(DeliveryClaim c, List<DeliveryClaimItem> items, PartnerClaimView.Inspect in) {
		if (in == null || in.lines() == null) {
			throw new PartnerException("승인 수량을 입력해 주십시오.");
		}
		Map<Integer, int[]> qty = new LinkedHashMap<>();
		boolean partial = false;
		int sum = 0;
		for (DeliveryClaimItem i : items) {
			PartnerClaimView.InspectLine l = in.lines().stream().filter(x -> x != null && i.getItemNo().equals(x.itemNo())).findFirst()
					.orElseThrow(() -> new PartnerException("승인 수량을 입력해 주십시오."));
			int a = l.acceptedQuantity() == null ? -1 : l.acceptedQuantity();
			int r = l.restockQty() == null ? -1 : l.restockQty();
			if (a < 0 || a > i.getQuantity()) {
				throw new PartnerException("승인 수량은 0~" + i.getQuantity() + "개입니다.");
			}
			if (r < 0 || r > a) {
				throw new PartnerException("재입고 수량은 승인 수량(" + a + "개)까지 입력할 수 있습니다.");
			}
			partial |= a < i.getQuantity();
			sum += a;
			qty.put(i.getItemNo(), new int[] { a, r });
		}
		if (sum == 0) {
			throw new PartnerException("승인 수량이 없으면 신청을 거부해 주십시오.");
		}
		String fault = in.faultType() == null ? c.getFaultType() : in.faultType();
		if (!"CUSTOMER".equals(fault) && !"SELLER".equals(fault)) {
			throw new PartnerException("귀책을 선택해 주십시오.");
		}
		boolean changed = !fault.equals(c.getFaultType());
		if (changed && !isReturn(c) && "CUSTOMER".equals(fault)) {
			throw new PartnerException("교환 신청은 고객 귀책으로 변경하여 배송비를 추가 청구할 수 없습니다. 교환할 수 없으면 거부해 주십시오.");
		}
		if (changed && "CUSTOMER".equals(fault) && confirmed(c, items)) {
			throw new PartnerException("구매 확정 상품은 판매자 귀책 사유로만 반품할 수 있어 고객 귀책으로 변경할 수 없습니다. 상품에 문제가 없으면 거부해 주십시오.");
		}
		return new Checked(qty, fault, changed, partial);
	}

	private boolean confirmed(DeliveryClaim c, List<DeliveryClaimItem> items) {
		return orderMapper.findItems(c.getOrderNo()).stream().anyMatch(
				o -> "CONFIRMED".equals(o.getStatus()) && items.stream().anyMatch(i -> i.getItemNo().equals(o.getItemNo())));
	}

	/** 귀책에 맞는 반품 배송비: 바꾸지 않았으면 신청 때 금액, 고객 귀책으로 바꾸면 지금 정책 */
	private long returnFeeFor(DeliveryClaim c, Checked k) {
		return "SELLER".equals(k.faultType) ? 0 : k.faultChanged ? returnFee(c.getBrandId()) : c.getClaimShippingFee();
	}

	/** 반품 환불 미리 계산 (저장하지 않음) */
	@Transactional(readOnly = true)
	public PartnerClaimView.Refund estimate(OrderHandler user, String orderNo, int claimNo, PartnerClaimView.Inspect in) {
		Orders o = orderMapper.findOrder(orderNo);
		DeliveryClaim c = o == null ? null : claimMapper.findClaim(orderNo, claimNo);
		if (c == null || !user.brandIds().contains(c.getBrandId())) {
			throw new PartnerException.NotFound();
		}
		if (!isReturn(c) || !"COLLECTED".equals(c.getStatus())) {
			throw new PartnerException("검수 중인 반품만 환불을 계산할 수 있습니다.");
		}
		Checked k = check(c, claimMapper.findClaimItems(orderNo, claimNo), in);
		return wrap(() -> {
			ReturnRefundService.Calc r = refunds.calc(o, c.getBrandId(), k.accepted(), "SELLER".equals(k.faultType), returnFeeFor(c, k));
			return new PartnerClaimView.Refund(r.productAmount(), r.discountAmount(), r.pointRefund(), r.returnFee(), r.shippingDeduct(),
					r.couponDeduct(), r.shippingRefund(), r.refund(), refunds.accountProblem(o, c, now()));
		});
	}

	/** 검수 완료: 재입고 → 반품이면 환불하고 완료, 교환이면 재배송 출고를 만들고 재배송중 */
	@Transactional
	public PartnerClaimView.Done inspect(OrderHandler user, String orderNo, int claimNo, PartnerClaimView.Inspect in) {
		Locked k = lock(user, orderNo, claimNo);
		DeliveryClaim c = k.claim;
		require(c, "COLLECTED", "입고를 확인한 신청만 검수할 수 있습니다.");
		log(user, k.claim, "검수");
		Checked ck = check(c, k.items, in);
		String reason = text(in.reason()) == null ? user.reason() : text(in.reason());
		if (reason == null && (ck.partial || ck.faultChanged)) {
			throw new PartnerException((ck.partial ? "일부만 승인하면" : "귀책을 바꾸면") + " 사유를 입력해 주십시오. 고객에게 공개됩니다.");
		}
		String actor = user.actor();
		LocalDateTime now = now();

		if (ck.faultChanged) {
			long fee = isReturn(c) ? returnFeeFor(c, ck) : 0;
			if (!isReturn(c)) {
				refundFee(c, "ETC", "판매자 귀책으로 변경", actor);
			}
			claimMapper.updateFault(orderNo, claimNo, c.getClaimType(), ck.faultType, fee, fee == 0 ? "NONE" : "REFUND_DEDUCT", actor);
			claimMapper.insertHistory(orderNo, claimNo, "COLLECTED", "COLLECTED", user.actorType(),
					cut(("SELLER".equals(ck.faultType) ? "귀책 변경(고객 → 판매자): " : "귀책 변경(판매자 → 고객): ") + reason), actor);
			c.setFaultType(ck.faultType);
			c.setClaimShippingFee(fee);
		}

		// 검수 수량 + 재입고 (원래 산 옵션으로)
		Map<Integer, OrderItem> orderItems = new HashMap<>();
		orderMapper.findItems(orderNo).forEach(i -> orderItems.put(i.getItemNo(), i));
		List<DeliveryClaimItem> byOption = new ArrayList<>(k.items);
		byOption.sort(Comparator.comparing((DeliveryClaimItem i) -> orderItems.get(i.getItemNo()).getProductCode())
				.thenComparing(i -> orderItems.get(i.getItemNo()).getOptionNo()));
		for (DeliveryClaimItem i : byOption) {
			int[] q = ck.qty.get(i.getItemNo());
			claimMapper.updateInspected(orderNo, claimNo, i.getItemNo(), q[0], q[1], actor);
			if (q[1] > 0) {
				OrderItem oi = orderItems.get(i.getItemNo());
				stockMapper.restore(oi.getProductCode(), oi.getOptionNo(), q[1], actor);
				stockHistory(c, i.getItemNo(), oi.getProductCode(), oi.getOptionNo(), "CLAIM_RESTOCK", q[1], typeName(c) + " 검수 후 재입고", user);
			}
		}
		String partial = ck.partial && !ck.faultChanged ? " · " + reason : "";

		if (isReturn(c)) {
			ReturnRefundService.Calc r = wrap(() -> {
				ReturnRefundService.Calc x = refunds.calc(k.order, c.getBrandId(), ck.accepted(), "SELLER".equals(ck.faultType),
						returnFeeFor(c, new Checked(ck.qty, ck.faultType, false, ck.partial)));
				refunds.refund(k.order, c, x, c.getClaimReason() != null ? c.getClaimReason() : ClaimService.REASONS.get(c.getClaimReasonType()),
						user, now);
				return x;
			});
			move(c, "COMPLETED", null, cut(String.format("검수 완료, %,d원 환불", r.refund()) + partial), user);
			return new PartnerClaimView.Done(String.format("검수를 마치고 %,d원을 환불했습니다.", r.refund())
					+ (r.pointRefund() > 0 ? String.format(" 포인트 %,dP도 복원했습니다.", r.pointRefund()) : ""));
		}

		int shipmentNo = partnerMapper.nextShipmentNo(orderNo);
		claimMapper.insertReshipment(orderNo, shipmentNo, c.getBrandId(), claimNo, actor);
		for (DeliveryClaimItem i : byExchangeOption(k.items)) {
			int accepted = ck.qty.get(i.getItemNo())[0];
			if (accepted > 0) {
				partnerMapper.insertShipmentItem(orderNo, shipmentNo, i.getItemNo(), c.getBrandId(), accepted, actor);
			}
			release(c, i, i.getQuantity() - accepted, "교환 일부 승인, 확보한 재고 되돌림", user);
		}
		move(c, "RESHIPPING", null, cut("검수 완료, 재배송 준비" + partial), user);
		return new PartnerClaimView.Done("검수를 완료하고 재배송 출고 건을 생성했습니다. 송장을 입력해 주십시오.");
	}

	// ----------------------------------------------------------------

	private record Locked(Orders order, DeliveryClaim claim, List<DeliveryClaimItem> items) {
	}

	private Locked lock(OrderHandler user, String orderNo, int claimNo) {
		Orders o = orderNo == null ? null : orderMapper.lockOrder(orderNo);
		DeliveryClaim c = o == null ? null : claimMapper.lockClaim(orderNo, claimNo);
		if (c == null || !user.brandIds().contains(c.getBrandId())) {
			throw new PartnerException.NotFound();
		}
		return new Locked(o, c, claimMapper.findClaimItems(orderNo, claimNo));
	}

	/** 접속 기록 UPDATE: 처리하지 못하면 함께 되돌려짐 */
	private void log(OrderHandler user, DeliveryClaim c, String what) {
		loginService.logUpdate(user, c.getOrderNo(), typeName(c) + " 신청 " + c.getClaimNo() + "번 " + what);
	}

	private static void require(DeliveryClaim c, String status, String message) {
		if (!status.equals(c.getStatus())) {
			throw new PartnerException("WITHDRAWN".equals(c.getStatus()) ? "고객이 철회한 신청입니다." : message);
		}
	}

	private void move(DeliveryClaim c, String to, String rejectReason, String reason, OrderHandler user) {
		if (claimMapper.updateStatus(c.getOrderNo(), c.getClaimNo(), c.getStatus(), to, rejectReason, now(), user.actor()) == 0) {
			throw new PartnerException("신청 상태가 변경되었습니다. 페이지를 새로고침해 주십시오.");
		}
		claimMapper.insertHistory(c.getOrderNo(), c.getClaimNo(), c.getStatus(), to, user.actorType(), user.note(reason), user.actor());
	}

	private long refundFee(DeliveryClaim c, String reasonType, String reason, String actor) {
		return wrap(() -> paymentService.refundClaimFee(c.getOrderNo(), c.getClaimNo(), reasonType, reason, actor));
	}

	/** 승인 때 확보한 교환 옵션 재고를 되돌림 */
	private void release(DeliveryClaim c, DeliveryClaimItem i, int qty, String reason, OrderHandler user) {
		if (qty > 0) {
			stockMapper.restore(i.getProductCode(), i.getExchangeOptionNo(), qty, user.actor());
			stockHistory(c, i.getItemNo(), i.getProductCode(), i.getExchangeOptionNo(), "EXCHANGE", qty, reason, user);
		}
	}

	/** 재고 행을 바꾼 뒤(잠근 상태) 이력 1행 */
	private void stockHistory(DeliveryClaim c, int itemNo, String productCode, int optionNo, String type, int qty, String reason,
			OrderHandler user) {
		ProductStockHistory h = new ProductStockHistory();
		h.setProductCode(productCode);
		h.setOptionNo(optionNo);
		h.setHistoryNo(stockMapper.nextHistoryNo(productCode, optionNo));
		h.setChangeType(type);
		h.setChangeQty(qty);
		h.setAfterStockQty(stockMapper.findStock(productCode, optionNo));
		h.setOrderNo(c.getOrderNo());
		h.setItemNo(itemNo);
		h.setClaimNo(c.getClaimNo());
		h.setActorType(user.actorType());
		h.setReason(reason);
		h.setCreatedBy(user.actor());
		h.setUpdatedBy(user.actor());
		stockMapper.insertHistory(h);
	}

	private static List<DeliveryClaimItem> byExchangeOption(List<DeliveryClaimItem> items) {
		return items.stream().sorted(Comparator.comparing(DeliveryClaimItem::getProductCode).thenComparing(DeliveryClaimItem::getExchangeOptionNo))
				.toList();
	}

	private boolean selfSend(String orderNo, int claimNo) {
		var pk = claimMapper.findPickup(orderNo, claimNo);
		return pk != null && "SELF_SEND".equals(pk.getPickupMethod());
	}

	private long returnFee(String brandId) {
		BrandShippingPolicy p = brandMapper.findShippingPolicy(brandId);
		return p == null ? 0 : p.getReturnShippingFee();
	}

	private static boolean isReturn(DeliveryClaim c) {
		return "RETURN".equals(c.getClaimType());
	}

	private static String typeName(DeliveryClaim c) {
		return isReturn(c) ? "반품" : "교환";
	}

	/** 공백이면 null, 처리 이력·거부 사유 길이(200자) 확인 */
	private static String text(String reason) {
		String t = reason == null || reason.isBlank() ? null : reason.strip();
		if (t != null && t.length() > 200) {
			throw new PartnerException("사유는 200자까지 입력할 수 있습니다.");
		}
		return t;
	}

	private static String cut(String s) {
		return s.length() > 200 ? s.substring(0, 200) : s;
	}

	/** 주문·결제 쪽 오류 문장을 이 화면의 오류로 (트랜잭션은 그대로 롤백) */
	private static <T> T wrap(java.util.function.Supplier<T> fn) {
		try {
			return fn.get();
		} catch (OrderException e) {
			throw new PartnerException(e.getMessage());
		}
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
