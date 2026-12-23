package com.fashionmall.delivery.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.benefit.mapper.CouponMapper;
import com.fashionmall.benefit.service.PointService;
import com.fashionmall.brand.domain.BrandShippingPolicy;
import com.fashionmall.brand.mapper.BrandMapper;
import com.fashionmall.brand.service.OrderHandler;
import com.fashionmall.delivery.domain.DeliveryClaim;
import com.fashionmall.member.domain.MemberRefundAccount;
import com.fashionmall.member.service.RefundAccountService;
import com.fashionmall.order.domain.OrderBrand;
import com.fashionmall.order.domain.Orders;
import com.fashionmall.order.dto.CancelRows;
import com.fashionmall.order.mapper.CancelMapper;
import com.fashionmall.order.mapper.OrderMapper;
import com.fashionmall.order.service.OrderCancelRequestService;
import com.fashionmall.order.service.OrderException;
import com.fashionmall.payment.mapper.PaymentMapper;
import com.fashionmall.payment.service.PaymentService;

/**
 * 반품 환불: 고객 신청 화면의 예상 환불과 브랜드 검수 뒤 실제 환불이 같은 계산을 쓴다.
 * <ul>
 * <li>상품 몫 = (판매가 + 추가 금액) × 수량 − 쿠폰 할인 몫 − 포인트 몫(포인트로 환원). 몫은 주문 취소와 같이 누적 수량 비율의 차이
 * <li>고객 귀책: − 반품 배송비 − 무료 배송이 깨지면 처음 배송비 − 쿠폰 최소 주문 금액이 깨지면 남은 할인(쿠폰은 돌려줌)
 * <li>판매자 귀책: 빼는 금액 없음, 브랜드 상품을 모두 반품하면 처음 낸 배송비도 돌려줌
 * <li>구매 확정한 상품(판매자 사유만 신청 가능): 확정 때 적립한 포인트를 반품 수량만큼 회수
 * <li>빼는 금액이 상품 몫보다 크면 0원까지만 (고객에게 더 청구하지 않음)
 * </ul>
 */
@Service
public class ReturnRefundService {

	private final CancelMapper cancelMapper;
	private final OrderMapper orderMapper;
	private final PaymentMapper paymentMapper;
	private final BrandMapper brandMapper;
	private final CouponMapper couponMapper;
	private final PointService pointService;
	private final PaymentService paymentService;
	private final RefundAccountService accounts;

	public ReturnRefundService(CancelMapper cancelMapper, OrderMapper orderMapper, PaymentMapper paymentMapper, BrandMapper brandMapper,
			CouponMapper couponMapper, PointService pointService, PaymentService paymentService, RefundAccountService accounts) {
		this.cancelMapper = cancelMapper;
		this.orderMapper = orderMapper;
		this.paymentMapper = paymentMapper;
		this.brandMapper = brandMapper;
		this.couponMapper = couponMapper;
		this.pointService = pointService;
		this.paymentService = paymentService;
		this.accounts = accounts;
	}

	/** 상품 한 줄의 몫 (remainAfter = 취소·반품하고 남는 수량) */
	record Line(CancelRows.ItemRow item, int qty, long amount, long discount, long point, int remainAfter) {
		long base() {
			return amount - discount - point;
		}

		/** 반품하고 남는 수량의 적립 포인트 */
		int earnAfter() {
			return (int) ((long) earn() * remainAfter / (remainAfter + qty));
		}

		int earn() {
			return item.getEarnPoint() == null ? 0 : item.getEarnPoint();
		}
	}

	/** 적용 상품을 모두 돌려보냈거나(deduct 0) 최소 주문 금액이 깨져 할인을 회수한 쿠폰 */
	record CouponHit(CancelRows.CouponRow coupon, long deduct) {
	}

	/**
	 * @param returnFee      환불에서 빼는 반품 배송비
	 * @param shippingDeduct 무료 배송이 깨져 빼는 처음 배송비 (반품 배송비와 따로)
	 */
	public record Calc(List<Line> lines, List<CouponHit> coupons, long returnFee, long shippingDeduct, long couponDeduct,
			long shippingRefund) {

		public long productAmount() {
			return lines.stream().mapToLong(Line::amount).sum();
		}

		public long discountAmount() {
			return lines.stream().mapToLong(Line::discount).sum();
		}

		public long pointRefund() {
			return lines.stream().mapToLong(Line::point).sum();
		}

		/** 반품 수량만큼의 적립 포인트 (구매 확정 전이면 적립 예정, 확정했으면 회수할 포인트) */
		public int earnCancel() {
			return lines.stream().mapToInt(l -> l.earn() - l.earnAfter()).sum();
		}

		public long refund() {
			return lines.stream().mapToLong(Line::base).sum() + shippingRefund - returnFee - shippingDeduct - couponDeduct;
		}
	}

	/**
	 * @param picks       주문 상세 번호 → 반품을 받아들일 수량 (1 이상)
	 * @param sellerFault 판매자 귀책
	 * @param returnFee   환불에서 뺄 반품 배송비 (판매자 귀책이면 0)
	 */
	@Transactional(propagation = Propagation.SUPPORTS)
	public Calc calc(Orders o, String brandId, Map<Integer, Integer> picks, boolean sellerFault, long returnFee) {
		String orderNo = o.getOrderNo();
		Map<Integer, CancelRows.ItemRow> byNo = new LinkedHashMap<>();
		Map<Integer, Integer> remain = new HashMap<>();
		for (CancelRows.ItemRow i : cancelMapper.findItems(orderNo)) {
			byNo.put(i.getItemNo(), i);
			remain.put(i.getItemNo(), i.getQuantity() - i.getCancelledQty() - picks.getOrDefault(i.getItemNo(), 0));
		}

		// 쿠폰 배분: 아직 회수하지 않은 쿠폰만 줄의 할인 몫이 됨 (주문 취소와 같음)
		List<CancelRows.CouponRow> openCoupons = cancelMapper.findOpenCoupons(orderNo);
		Set<Integer> openUse = new HashSet<>();
		openCoupons.forEach(c -> openUse.add(c.useNo()));
		List<CancelRows.AllocRow> allocs = cancelMapper.findAllocs(orderNo).stream().filter(a -> openUse.contains(a.useNo())).toList();

		List<Line> lines = new ArrayList<>();
		for (var e : new java.util.TreeMap<>(picks).entrySet()) {
			CancelRows.ItemRow i = byNo.get(e.getKey());
			int q = e.getValue();
			if (i == null || !brandId.equals(i.getBrandId()) || q < 1 || remain.get(e.getKey()) < 0) {
				throw new OrderException("반품할 수 있는 수량을 넘었습니다.");
			}
			int prev = i.getCancelledQty();
			long discount = allocs.stream().filter(a -> a.itemNo() == e.getKey())
					.mapToLong(a -> portion(a.discountAmount(), prev, q, i.getQuantity())).sum();
			lines.add(new Line(i, q, unit(i) * q, discount, portion(i.getPointAmount(), prev, q, i.getQuantity()), remain.get(e.getKey())));
		}

		// 배송비
		OrderBrand b = orderMapper.findBrands(orderNo).stream().filter(x -> x.getBrandId().equals(brandId)).findFirst()
				.orElseThrow(PaymentService.OrderNotFoundException::new);
		List<CancelRows.ItemRow> brandItems = byNo.values().stream().filter(i -> brandId.equals(i.getBrandId())).toList();
		CancelRows.ShippingDone done = cancelMapper.findShippingDone(orderNo, brandId);
		long shippingRefund = 0;
		long shippingDeduct = 0;
		if (sellerFault) {
			if (brandItems.stream().allMatch(i -> remain.get(i.getItemNo()) == 0)
					&& brandItems.stream().noneMatch(i -> "RETURNED".equals(i.getStatus()))) {
				shippingRefund = Math.max(0, b.getShippingFee() + done.deducted() - done.refunded());
			}
		} else if (done.deducted() == 0 && b.getShippingFee() - b.getExtraShippingFee() == 0) {
			BrandShippingPolicy p = brandMapper.findShippingPolicy(brandId);
			if (p != null && p.getFreeShippingMinAmount() != null && p.getBaseShippingFee() > 0
					&& brandItems.stream().mapToLong(i -> unit(i) * remain.get(i.getItemNo())).sum() < p.getFreeShippingMinAmount()) {
				shippingDeduct = p.getBaseShippingFee();
			}
		}

		// 빼는 금액은 상품 몫까지만: 반품 배송비 → 처음 배송비 → 쿠폰 회수 순서
		long left = lines.stream().mapToLong(Line::base).sum() + shippingRefund;
		long fee = Math.min(sellerFault ? 0 : returnFee, left);
		left -= fee;
		shippingDeduct = Math.min(shippingDeduct, left);
		left -= shippingDeduct;

		// 쿠폰: 적용 상품을 다 돌려보내면 돌려주고, 최소 주문 금액이 깨지면(고객 귀책) 남은 상품의 할인을 회수하고 돌려줌
		List<CouponHit> coupons = new ArrayList<>();
		long couponDeduct = 0;
		for (CancelRows.CouponRow cp : openCoupons) {
			List<CancelRows.AllocRow> rows = allocs.stream().filter(a -> a.useNo() == cp.useNo()).toList();
			if (rows.stream().noneMatch(a -> picks.containsKey(a.itemNo()))) {
				continue;
			}
			if (rows.stream().allMatch(a -> remain.get(a.itemNo()) == 0)) {
				coupons.add(new CouponHit(cp, 0));
				continue;
			}
			long kept = rows.stream().mapToLong(a -> unit(byNo.get(a.itemNo())) * remain.get(a.itemNo())).sum();
			if (!sellerFault && cp.minOrderAmount() > 0 && kept < cp.minOrderAmount()) {
				long d = rows.stream().mapToLong(a -> {
					int qty = byNo.get(a.itemNo()).getQuantity();
					int r = remain.get(a.itemNo());
					return portion(a.discountAmount(), qty - r, r, qty);
				}).sum();
				d = Math.min(d, left);
				left -= d;
				couponDeduct += d;
				coupons.add(new CouponHit(cp, d));
			}
		}
		return new Calc(lines, coupons, fee, shippingDeduct, couponDeduct, shippingRefund);
	}

	/** 환불해야 하는데 계좌가 필요하고 없으면 그 문장 (아니면 null) */
	public String accountProblem(Orders o, DeliveryClaim claim, LocalDateTime now) {
		if (RefundAccountService.accountReason(paymentMapper.findCompletedPay(o.getOrderNo()), now) == null) {
			return null;
		}
		if (account(o, claim) != null) {
			return null;
		}
		return o.getMemberId() == null ? "계좌로 환불해야 하는 결제인데 고객의 환불 계좌가 없습니다. 고객이 비회원 주문의 취소·반품·교환 내역에서 계좌를 입력한 뒤 처리해 주세요."
				: "계좌로 환불해야 하는 결제인데 고객의 환불 계좌가 없습니다. 고객이 회원 정보에서 환불 계좌를 등록한 뒤 처리해 주세요.";
	}

	/** 환불 받을 계좌: 회원은 회원 환불 계좌, 비회원은 이 신청에 적어 둔 계좌 (없으면 null) */
	private MemberRefundAccount account(Orders o, DeliveryClaim c) {
		return o.getMemberId() != null ? accounts.find(o.getMemberId())
				: RefundAccountService.of(c.getBankCode(), c.getAccountNoEnc(), c.getAccountHolder(), c.getHolderVerifiedAt());
	}

	/**
	 * 환불 실행 (검수 완료 트랜잭션 안에서): 결제 취소 → 결제 취소 상세 → 주문 상세(모두 돌려보낸 줄은 반품 완료)·적립 예정 포인트 → 쿠폰 → 포인트.
	 * 재고는 검수 결과(재입고 수량)를 아는 쪽에서.
	 *
	 * @return 취소 행의 결제 번호
	 */
	@Transactional(propagation = Propagation.MANDATORY)
	public int refund(Orders o, DeliveryClaim claim, Calc c, String reason, OrderHandler handler, LocalDateTime now) {
		String actor = handler.actor();
		String orderNo = o.getOrderNo();
		String problem = accountProblem(o, claim, now);
		if (problem != null) {
			throw new OrderException(problem);
		}
		int cancelNo = paymentService.refundReturn(o, claim.getClaimNo(), c.refund(), reason, account(o, claim), actor);

		Map<Integer, Long> weights = new LinkedHashMap<>();
		c.lines.forEach(l -> weights.put(l.item.getItemNo(), Math.max(l.base(), 1)));
		Map<Integer, Long> shipRefund = OrderCancelRequestService.allocate(c.shippingRefund, weights);
		Map<Integer, Long> shipDeduct = OrderCancelRequestService.allocate(c.returnFee + c.shippingDeduct, weights);
		Map<Integer, Long> couponDeduct = OrderCancelRequestService.allocate(c.couponDeduct, weights);
		for (Line l : c.lines) {
			int no = l.item.getItemNo();
			long sr = shipRefund.get(no);
			long sd = shipDeduct.get(no);
			long cd = couponDeduct.get(no);
			cancelMapper.insertCancelItem(orderNo, cancelNo, no, l.qty, l.base() + sr - sd - cd, l.point, sr, sd, cd, actor);
			if (l.remainAfter == 0) {
				if (orderMapper.markItemReturned(orderNo, no, actor) == 0) {
					throw new OrderException("주문 상세 상태가 바뀌어 반품할 수 없습니다. 새로 고침해 주세요.");
				}
				orderMapper.insertItemHistory(orderNo, no, l.item.getStatus(), "RETURNED", handler.actorType(), handler.note("반품 검수 완료"), actor);
			}
			if (l.earn() > 0) {
				cancelMapper.updateEarnPoint(orderNo, no, l.earnAfter(), actor);
			}
		}
		for (CouponHit h : c.coupons) {
			boolean restored = couponMapper.restore(h.coupon.memberId(), h.coupon.memberCouponNo(), now, actor) > 0;
			if (restored || h.deduct > 0) {
				cancelMapper.markCouponRecovered(orderNo, h.coupon.useNo(), h.deduct > 0 ? cancelNo : null, restored ? now : null, actor);
			}
		}
		if (o.getMemberId() != null && c.pointRefund() > 0) {
			pointService.restore(o.getMemberId(), (int) c.pointRefund(), orderNo, "반품 포인트 환원", actor, now);
		}
		if (o.getMemberId() != null) {
			for (Line l : c.lines) {
				if ("CONFIRMED".equals(l.item.getStatus())) {
					pointService.cancelEarn(o.getMemberId(), l.earn() - l.earnAfter(), orderNo, l.item.getItemNo(), actor, now);
				}
			}
		}
		return cancelNo;
	}

	private static long unit(CancelRows.ItemRow i) {
		return i.getSalePrice() + i.getExtraPrice();
	}

	/** 이미 prev개를 돌려준 뒤 q개의 몫 (누적 비율의 차이라 나눠 반품해도 끝수가 맞음) */
	private static long portion(Long total, int prev, int q, int quantity) {
		return OrderCancelRequestService.share(total, prev + q, quantity) - OrderCancelRequestService.share(total, prev, quantity);
	}
}
