package com.fashionmall.admin.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.admin.dto.AdminOrderView;
import com.fashionmall.admin.mapper.AdminOrderMapper;
import com.fashionmall.admin.web.AdminPrincipal;
import com.fashionmall.brand.dto.PartnerClaimView;
import com.fashionmall.brand.dto.PartnerView;
import com.fashionmall.brand.service.OrderHandler;
import com.fashionmall.brand.service.PartnerClaimService;
import com.fashionmall.brand.service.PartnerOrderService;
import com.fashionmall.common.crypto.PersonalDataCrypto;
import com.fashionmall.delivery.dto.ClaimView;
import com.fashionmall.member.service.RefundAccountService;
import com.fashionmall.order.domain.OrderDelivery;
import com.fashionmall.order.domain.Orders;
import com.fashionmall.order.dto.AddressChange;
import com.fashionmall.order.dto.CancelOrderRequest;
import com.fashionmall.order.dto.CancelView;
import com.fashionmall.order.dto.MyOrderView;
import com.fashionmall.order.mapper.CancelMapper;
import com.fashionmall.order.mapper.OrderMapper;
import com.fashionmall.order.service.MyOrderService;
import com.fashionmall.order.service.OrderAddressService;
import com.fashionmall.order.service.OrderCancelRequestService;
import com.fashionmall.order.service.OrderCancelService;
import com.fashionmall.order.service.OrderSheetService;
import com.fashionmall.payment.mapper.PaymentMapper;

/**
 * 운영자 주문 처리: 주문 찾기·상세, 결제 전 취소, 상품 취소, 취소 신청 승인·거부, 반품·교환 처리.
 * 환불·재고·쿠폰 계산은 고객·브랜드 관리자와 같은 서비스가 하고, 여기서는 모든 브랜드를 처리할 수 있는 {@link OrderHandler}를 넘긴다.
 * 처리마다 사유가 필요하고(고객 화면에도 보임), 같은 트랜잭션에서 운영자 접속 기록을 남긴다.
 */
@Service
public class AdminOrderService {

	private static final int PAGE_SIZE = 20;
	private static final Set<String> STATUSES = Set.of("PAYMENT_WAITING", "PAID", "CANCELLED");
	private static final int REASON_MAX = 150; // 이력의 변경 사유(200자)에 처리 내용과 함께 적힘

	private final AdminOrderMapper mapper;
	private final AdminLoginService loginService;
	private final MyOrderService myOrderService;
	private final PartnerOrderService partnerOrders;
	private final PartnerClaimService claimService;
	private final OrderCancelRequestService cancelService;
	private final OrderCancelService unpaidCancelService;
	private final RefundAccountService accounts;
	private final OrderMapper orderMapper;
	private final CancelMapper cancelMapper;
	private final PaymentMapper paymentMapper;
	private final PersonalDataCrypto crypto;
	private final OrderAddressService addressService;
	private final Clock clock;

	public AdminOrderService(AdminOrderMapper mapper, AdminLoginService loginService, MyOrderService myOrderService,
			PartnerOrderService partnerOrders, PartnerClaimService claimService, OrderCancelRequestService cancelService,
			OrderCancelService unpaidCancelService, RefundAccountService accounts, OrderMapper orderMapper, CancelMapper cancelMapper,
			PaymentMapper paymentMapper, PersonalDataCrypto crypto, OrderAddressService addressService, Clock clock) {
		this.addressService = addressService;
		this.mapper = mapper;
		this.loginService = loginService;
		this.myOrderService = myOrderService;
		this.partnerOrders = partnerOrders;
		this.claimService = claimService;
		this.cancelService = cancelService;
		this.unpaidCancelService = unpaidCancelService;
		this.accounts = accounts;
		this.orderMapper = orderMapper;
		this.cancelMapper = cancelMapper;
		this.paymentMapper = paymentMapper;
		this.crypto = crypto;
		this.clock = clock;
	}

	private record Handler(String actor, Set<String> brandIds, String reason) implements OrderHandler {
		@Override
		public String actorType() {
			return "ADMIN";
		}

		@Override
		public String showName(String name) {
			return name == null ? null : AdminMemberService.maskName(name);
		}
	}

	private Handler handler(AdminPrincipal me, boolean closed, String reason) {
		return new Handler(me.actor(), mapper.brandIds(closed), reason);
	}

	// ---------------------------------------------------------------- 찾기 · 상세

	/** @param q 주문 번호(앞자리)·회원 아이디·주문자 휴대폰 번호·카드 승인번호·송장 번호 (주문 번호 말고는 전체가 맞아야) */
	@Transactional(readOnly = true)
	public AdminOrderView.Page search(AdminPrincipal me, String q, String status, int page) {
		String query = q == null || q.isBlank() ? null : q.strip();
		if (query != null && query.matches("\\d{14}-\\d{1,4}")) { // 신청 번호(주문 번호-번호)를 붙여 넣었을 때
			query = query.substring(0, 14);
		}
		String digits = query == null ? null : query.replaceAll("[\\s-]", "");
		if (digits != null && !digits.matches("\\d{4,20}")) {
			digits = null;
		}
		String phoneHash = digits != null && digits.matches("01\\d{8,9}") ? crypto.hmac(digits) : null;
		String st = status != null && STATUSES.contains(status) ? status : null;
		int total = mapper.count(query, digits, phoneHash, st);
		int pages = Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
		int p = Math.min(Math.max(page, 1), pages);
		Map<String, Integer> counts = AdminCatalogService.counts(mapper.countByStatus(query, digits, phoneHash), "PAYMENT_WAITING", "PAID", "CANCELLED");
		return new AdminOrderView.Page(mapper.find(query, digits, phoneHash, st, PAGE_SIZE, (p - 1) * PAGE_SIZE).stream()
				.map(r -> new AdminOrderView.Row(r.orderNo(), r.orderedAt(), showId(me, r.memberId()), AdminMemberService.maskName(r.ordererName()),
						r.productName(), r.itemCount(), r.payAmount(), r.status(), r.openWork()))
				.toList(), counts, total, p, pages);
	}

	private static final List<String> SHIP_STATUSES = List.of("ORDERED", "PREPARING", "SHIPPING", "DELIVERED", "CONFIRMED");

	/** 배송 관리 (조회만: 상품 준비중 처리와 송장 입력은 브랜드가 함). @param q 주문 번호 앞부분·송장 번호 전체·브랜드 이름 */
	@Transactional(readOnly = true)
	public AdminOrderView.ShippingPage shippings(AdminPrincipal me, String status, String q, int page) {
		String query = q == null || q.isBlank() ? null : q.strip();
		String st = status != null && SHIP_STATUSES.contains(status) ? status : "ORDERED";
		Map<String, Integer> counts = AdminCatalogService.counts(mapper.countShippings(query), SHIP_STATUSES.toArray(String[]::new));
		int total = counts.get(st);
		int pages = Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
		int p = Math.min(Math.max(page, 1), pages);
		return new AdminOrderView.ShippingPage(mapper.findShippings(query, st, LocalDateTime.now(clock), PAGE_SIZE, (p - 1) * PAGE_SIZE).stream()
				.map(r -> new AdminOrderView.Shipping(r.orderNo(), r.brandId(), r.brandNameEn(), r.paidAt(), showId(me, r.memberId()),
						AdminMemberService.maskName(r.ordererName()), r.productName(), r.itemCount(), r.shipStatus(), r.carrierName(), r.invoiceNo(),
						r.shippedAt(), r.deliveredAt(), r.waitDays()))
				.toList(), counts, st, total, p, pages);
	}

	/** 주문 상세 (여는 것이 접속 기록에 남음) */
	@Transactional
	public AdminOrderView.Detail view(AdminPrincipal me, String orderNo) {
		Orders o = order(orderNo);
		loginService.logAccess(me, "VIEW", o.getMemberId(), orderNo, "주문 상세 조회");
		MyOrderView.Detail d = myOrderService.anyDetail(orderNo);
		MyOrderView.Delivery to = d.delivery();
		MyOrderView.Detail masked = new MyOrderView.Detail(null, d.orderNo(), d.orderedAt(), d.status(), d.statusText(), d.groups(),
				d.productAmount(), d.discountAmount(), d.pointAmount(), d.shippingFee(), d.payAmount(), d.earnPoint(), d.ledger(),
				d.remainAmount(), d.cancels(), to == null ? null
						: new MyOrderView.Delivery(AdminMemberService.maskName(to.recipientName()), to.phone(), to.zipcode(), maskAddress(to.address1()),
								null, null, to.changeable(), to.changedAt()),
				d.vaccount());
		boolean paid = "PAID".equals(o.getStatus());
		Handler all = handler(me, false, null);
		return new AdminOrderView.Detail(masked, o.getMemberId() == null, showId(me, o.getMemberId()), AdminMemberService.maskName(o.getOrdererName()),
				OrderSheetService.maskPhone(decrypt(o.getOrdererPhoneEnc())),
				o.getOrdererEmail() == null ? null : AdminMemberService.maskEmail(o.getOrdererEmail()), o.getOrderChannel(),
				!paid ? List.of() : cancelMapper.findItems(orderNo).stream().filter(i -> i.cancellable() > 0)
						.map(i -> new AdminOrderView.Cancellable(i.getItemNo(), i.getBrandId(), i.cancellable())).toList(),
				RefundAccountService.accountReason(paymentMapper.findCompletedPay(orderNo), LocalDateTime.now(clock)),
				o.getMemberId() == null ? null : accounts.view(o.getMemberId()),
				OrderCancelRequestService.ADMIN_REASONS.entrySet().stream().map(e -> new ClaimView.Code(e.getKey(), e.getValue())).toList(),
				RefundAccountService.banks(), partnerOrders.cancels(all, null, orderNo, "ALL").requests(),
				claimService.claims(all, null, orderNo, null, "ALL", 1), mapper.histories(orderNo));
	}

	@Transactional
	public AdminOrderView.Unmasked unmask(AdminPrincipal me, String orderNo, String reason) {
		needOrderManage(me);
		String why = why(reason);
		Orders o = order(orderNo);
		loginService.logAccess(me, "UNMASK", o.getMemberId(), orderNo, "주문자·받는 분 가림 해제. 사유: " + why);
		OrderDelivery d = orderMapper.findDelivery(orderNo);
		return new AdminOrderView.Unmasked(o.getOrdererName(), decrypt(o.getOrdererPhoneEnc()), o.getOrdererEmail(),
				d == null ? null : d.getRecipientName(), d == null ? null : decrypt(d.getRecipientPhoneEnc()), d == null ? null : d.getZipcode(),
				d == null ? null : d.getAddress1(), d == null ? null : d.getAddress2(), d == null ? null : d.getDeliveryRequest(),
				orderMapper.findDeliveryHistories(orderNo).stream().map(h -> new AdminOrderView.PrevAddress(h.getCreatedAt(), h.getRecipientName(),
						decrypt(h.getRecipientPhoneEnc()), h.getZipcode(), h.getAddress1(), h.getAddress2(), h.getDeliveryRequest())).toList());
	}

	/** 고객 요청으로 배송지 변경 (송장 입력 전까지) */
	@Transactional
	public AdminOrderView.Done changeAddress(AdminPrincipal me, String orderNo, AdminOrderView.AddressBody b) {
		String why = why(b.reason());
		Orders o = order(orderNo);
		addressService.changeByAdmin(orderNo, new AddressChange(null, b.recipientName(), b.phone(), b.zipcode(), b.address1(), b.address2(),
				b.deliveryRequest()), why, me.actor());
		log(me, o, "배송지 변경", why);
		return new AdminOrderView.Done("배송지를 변경했습니다.");
	}

	// ---------------------------------------------------------------- 취소

	/** 결제 전 주문 취소 */
	@Transactional
	public AdminOrderView.Done cancelUnpaid(AdminPrincipal me, String orderNo, String reason) {
		String why = why(reason);
		Orders o = order(orderNo);
		unpaidCancelService.cancelByAdmin(orderNo, me.actor(), "운영자 취소 · " + why);
		log(me, o, "결제 전 주문 취소", why);
		return new AdminOrderView.Done("주문을 취소하고 재고 · 쿠폰 · 포인트를 되돌렸습니다.");
	}

	@Transactional(readOnly = true)
	public CancelView.Estimate estimate(String orderNo, AdminOrderView.CancelBody b) {
		return cancelService.estimateByAdmin(orderNo, b.brandId(), picks(b), b.reasonType());
	}

	/** 상품 취소 (브랜드 하나): 브랜드 승인 없이 바로 환불까지 */
	@Transactional
	public AdminOrderView.Done cancel(AdminPrincipal me, String orderNo, AdminOrderView.CancelBody b) {
		String why = why(b.reason());
		Orders o = order(orderNo);
		CancelView.Part done = cancelService.cancelByAdmin(orderNo, b.brandId(), picks(b), b.reasonType(), b.account(), handler(me, false, why));
		log(me, o, "상품 취소 (취소 신청 " + done.cancelRequestNo() + "번)", why);
		return new AdminOrderView.Done(done.brandNameEn() + " 상품을 취소했습니다. " + refunded(done));
	}

	@Transactional(readOnly = true)
	public PartnerView.CancelPage cancels(AdminPrincipal me, String status) {
		return partnerOrders.cancels(handler(me, false, null), null, status);
	}

	@Transactional
	public AdminOrderView.Done approveCancel(AdminPrincipal me, String orderNo, int requestNo, String reason) {
		String why = why(reason);
		Orders o = order(orderNo);
		CancelView.Part done = partnerOrders.approveCancel(handler(me, false, why), orderNo, requestNo);
		log(me, o, "취소 신청 " + requestNo + "번 승인·환불", why);
		return new AdminOrderView.Done("취소 신청을 승인했습니다. " + refunded(done));
	}

	@Transactional
	public AdminOrderView.Done rejectCancel(AdminPrincipal me, String orderNo, int requestNo, String reason) {
		String why = why(reason);
		Orders o = order(orderNo);
		partnerOrders.rejectCancel(handler(me, false, why), orderNo, requestNo, why);
		log(me, o, "취소 신청 " + requestNo + "번 거부", why);
		return new AdminOrderView.Done("취소 신청을 거부했습니다.");
	}

	// ---------------------------------------------------------------- 반품 · 교환

	/** @param closed 퇴점한 브랜드의 신청만 (브랜드 관리자가 없어 운영자가 처리해야 함) */
	@Transactional(readOnly = true)
	public PartnerClaimView.Page claims(AdminPrincipal me, String type, String status, boolean closed, int page) {
		return claimService.claims(handler(me, closed, null), null, type, status, page);
	}

	/** 퇴점한 브랜드의 처리할 반품·교환 수 (대시보드) */
	@Transactional(readOnly = true)
	public int closedBrandClaims(AdminPrincipal me) {
		return claimService.claims(handler(me, true, null), null, null, "TODO", 1).total();
	}

	@Transactional(readOnly = true)
	public PartnerClaimView.Refund claimEstimate(AdminPrincipal me, String orderNo, int claimNo, AdminOrderView.ClaimBody b) {
		return claimService.estimate(handler(me, false, null), orderNo, claimNo, new PartnerClaimView.Inspect(b.lines(), b.faultType(), null));
	}

	/** 회수지 연락처·주소 원래 값 */
	@Transactional
	public PartnerClaimView.Pickup pickup(AdminPrincipal me, String orderNo, int claimNo, String reason) {
		needOrderManage(me);
		String why = why(reason);
		Orders o = order(orderNo);
		loginService.logAccess(me, "UNMASK", o.getMemberId(), orderNo, "반품·교환 회수지 연락처·주소 가림 해제. 사유: " + why);
		return claimService.pickup(handler(me, false, null), orderNo, claimNo, null, null);
	}

	/** 반품·교환 단계 처리. 거부는 거부 사유가 곧 처리 사유, 연습용 배송 진행은 자동 처리라 사유 없음 */
	@Transactional
	public AdminOrderView.Done claim(AdminPrincipal me, String orderNo, int claimNo, String action, AdminOrderView.ClaimBody b) {
		Orders o = order(orderNo);
		if (action.startsWith("demo-")) {
			Handler h = handler(me, false, null);
			switch (action) {
			case "demo-pickup" -> partnerOrders.demoPickup(h, orderNo, reship(orderNo, claimNo));
			case "demo-deliver" -> partnerOrders.demoDeliver(h, orderNo, reship(orderNo, claimNo));
			default -> throw new AdminException.NotFound();
			}
			return new AdminOrderView.Done("demo-pickup".equals(action) ? "집하 처리했습니다(연습용)." : "배송 완료 처리했습니다(연습용).");
		}
		String why = why("reject".equals(action) ? b.reason() : b.why());
		Handler h = handler(me, false, why);
		String[] done = switch (action) { // { 화면 문장, 접속 기록 }
		case "approve" -> new String[] { claimService.approve(h, orderNo, claimNo).message(), "승인" };
		case "convert" -> new String[] { claimService.convertToReturn(h, orderNo, claimNo).message(), "반품으로 전환" };
		case "reject" -> new String[] { claimService.reject(h, orderNo, claimNo, why).message(), "거부" };
		case "pickup-invoice" -> new String[] { claimService.pickupInvoice(h, orderNo, claimNo, b.carrierCode(), b.invoiceNo()).message(), "회수 송장 입력" };
		case "collected" -> new String[] { claimService.collected(h, orderNo, claimNo).message(), "입고 확인" };
		case "inspect" -> new String[] {
				claimService.inspect(h, orderNo, claimNo, new PartnerClaimView.Inspect(b.lines(), b.faultType(), b.reason())).message(), "검수" };
		case "invoice" -> {
			partnerOrders.invoice(h, orderNo, reship(orderNo, claimNo), b.carrierCode(), b.invoiceNo());
			yield new String[] { "재배송 송장을 입력했습니다.", "재배송 송장 입력" };
		}
		default -> throw new AdminException.NotFound();
		};
		log(me, o, "반품·교환 신청 " + claimNo + "번 " + done[1], why);
		return new AdminOrderView.Done(done[0]);
	}

	// ----------------------------------------------------------------

	private int reship(String orderNo, int claimNo) {
		Integer no = mapper.reshipNo(orderNo, claimNo);
		if (no == null) {
			throw new AdminException.NotFound();
		}
		return no;
	}

	private Orders order(String orderNo) {
		Orders o = orderMapper.findOrder(orderNo);
		if (o == null) {
			throw new AdminException.NotFound();
		}
		return o;
	}

	private void log(AdminPrincipal me, Orders o, String what, String why) {
		loginService.logAccess(me, "UPDATE", o.getMemberId(), o.getOrderNo(), what + ". 사유: " + why);
	}

	private static String why(String reason) {
		return AdminAccountService.text(reason, REASON_MAX, "사유");
	}

	private static void needOrderManage(AdminPrincipal me) {
		if (!me.can("ORDER_MANAGE")) {
			throw new AdminException("주문·취소·반품 처리 권한이 필요합니다.");
		}
	}

	private static Map<Integer, Integer> picks(AdminOrderView.CancelBody b) {
		Map<Integer, Integer> m = new LinkedHashMap<>();
		for (CancelOrderRequest.Pick p : b.lines() == null ? List.<CancelOrderRequest.Pick>of() : b.lines()) {
			if (p == null || p.itemNo() == null || p.quantity() == null || m.put(p.itemNo(), p.quantity()) != null) {
				throw new AdminException("취소할 상품과 수량을 다시 선택해 주십시오.");
			}
		}
		return m;
	}

	private static String refunded(CancelView.Part p) {
		return String.format("%,d원을 환불", p.refundAmount()) + (p.pointRefund() > 0 ? String.format("하고 포인트 %,dP를 돌려줬", p.pointRefund()) : "했")
				+ "습니다.";
	}

	static String showId(AdminPrincipal me, String memberId) {
		return memberId == null || me.can("MEMBER_VIEW") ? memberId : memberId.substring(0, 2) + "***";
	}

	/** 서울 성동구 왕십리로 1 → 서울 성동구 *** */
	private static String maskAddress(String s) {
		String[] w = s == null ? new String[0] : s.split(" ");
		return w.length < 3 ? "***" : w[0] + " " + w[1] + " ***";
	}

	/** 예시 데이터의 가짜 암호문처럼 풀 수 없으면 빈 값 */
	private String decrypt(String enc) {
		try {
			return enc == null ? null : crypto.decrypt(enc);
		} catch (RuntimeException e) {
			return null;
		}
	}
}
