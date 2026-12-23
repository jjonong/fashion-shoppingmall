package com.fashionmall.order.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.benefit.domain.OrderCoupon;
import com.fashionmall.benefit.mapper.CouponMapper;
import com.fashionmall.benefit.service.PointService;
import com.fashionmall.order.domain.OrderItem;
import com.fashionmall.order.domain.Orders;
import com.fashionmall.order.mapper.OrderMapper;
import com.fashionmall.payment.mapper.PaymentMapper;
import com.fashionmall.payment.service.PaymentService.OrderNotFoundException;
import com.fashionmall.product.domain.ProductStockHistory;
import com.fashionmall.product.mapper.StockMapper;

/**
 * 결제 전 주문 취소 (결제창 이탈·결제 실패 뒤 고객 취소, 결제 시간 초과·가상계좌 입금 기한 초과 배치).
 * 취소 신청 없이 주문 상태만 취소로 바꾸고(설계: 결제 전 취소는 신청 없이), 같은 트랜잭션에서 되돌린다:
 * 결제 대기 시도 → 실패, 재고 복원(상품 재고 이력 주문 복원), 쿠폰 돌려주기(기한이 남았을 때, 주문 쿠폰 사용 복원일시), 포인트 환원(사용 취소).
 */
@Service
public class OrderCancelService {

	/** 결제창을 열고 이 시간 안에 결제하지 않으면 배치가 취소 (토스 결제창도 30분이 지나면 만료) */
	public static final int UNPAID_MINUTES = 30;

	private final OrderMapper orderMapper;
	private final PaymentMapper paymentMapper;
	private final StockMapper stockMapper;
	private final CouponMapper couponMapper;
	private final PointService pointService;
	private final Clock clock;

	public OrderCancelService(OrderMapper orderMapper, PaymentMapper paymentMapper, StockMapper stockMapper, CouponMapper couponMapper,
			PointService pointService, Clock clock) {
		this.orderMapper = orderMapper;
		this.paymentMapper = paymentMapper;
		this.stockMapper = stockMapper;
		this.couponMapper = couponMapper;
		this.pointService = pointService;
		this.clock = clock;
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock).withNano(0);
	}

	/** 고객이 결제 전 주문을 취소 (본인 주문, 결제 대기일 때만) */
	@Transactional
	public void cancelByCustomer(String memberId, String orderNo) {
		Orders o = orderMapper.lockOrder(orderNo);
		if (!OrderOwner.owns(memberId, o)) {
			throw new OrderNotFoundException();
		}
		if (!"PAYMENT_WAITING".equals(o.getStatus())) {
			throw new OrderException("PAID".equals(o.getStatus()) ? "결제를 마친 주문은 주문 상세에서 취소 신청해 주세요." : "이미 취소된 주문입니다.");
		}
		cancel(o, "CUSTOMER", memberId, "고객이 결제 전에 주문 취소");
	}

	/** 운영자가 결제 전 주문을 취소 (고객 요청 등) */
	@Transactional
	public void cancelByAdmin(String orderNo, String actor, String reason) {
		Orders o = orderMapper.lockOrder(orderNo);
		if (o == null) {
			throw new OrderNotFoundException();
		}
		if (!"PAYMENT_WAITING".equals(o.getStatus())) {
			throw new OrderException("PAID".equals(o.getStatus()) ? "그 사이 결제한 주문입니다. 상품을 골라 취소해 주세요." : "이미 취소된 주문입니다.");
		}
		cancel(o, "ADMIN", actor, reason);
	}

	/** 배치: 시간이 지난 결제 대기 주문 취소 (주문마다 따로 트랜잭션: OrderExpiryJob이 부름) */
	@Transactional
	public boolean cancelExpired(String orderNo) {
		Orders o = orderMapper.lockOrder(orderNo);
		if (o == null || !"PAYMENT_WAITING".equals(o.getStatus())) {
			return false; // 그 사이 결제됨
		}
		boolean vaccount = paymentMapper.findByOrder(orderNo).stream()
				.anyMatch(p -> "WAITING".equals(p.getStatus()) && paymentMapper.findVaccount(orderNo, p.getPaymentNo()) != null);
		cancel(o, "SYSTEM", "SYSTEM", vaccount ? "가상계좌 입금 기한 초과" : "결제 시간 초과(" + UNPAID_MINUTES + "분)");
		return true;
	}

	/** 자동 취소할 주문 번호 */
	@Transactional(readOnly = true)
	public List<String> findExpired() {
		LocalDateTime now = now();
		return orderMapper.findExpiredUnpaid(now.minusMinutes(UNPAID_MINUTES), now);
	}

	private void cancel(Orders o, String actorType, String actor, String reason) {
		LocalDateTime now = now();
		String orderNo = o.getOrderNo();
		orderMapper.markCancelled(orderNo, now, actor);
		paymentMapper.failWaiting(orderNo, reason, now, actor);

		// 재고 복원 (차감과 같은 순서)
		List<OrderItem> items = orderMapper.findItems(orderNo);
		items.sort(Comparator.comparing(OrderItem::getProductCode).thenComparing(OrderItem::getOptionNo));
		for (OrderItem i : items) {
			stockMapper.restore(i.getProductCode(), i.getOptionNo(), i.getQuantity(), actor);
			ProductStockHistory h = new ProductStockHistory();
			h.setProductCode(i.getProductCode());
			h.setOptionNo(i.getOptionNo());
			h.setHistoryNo(stockMapper.nextHistoryNo(i.getProductCode(), i.getOptionNo()));
			h.setChangeType("ORDER_RESTORE");
			h.setChangeQty(i.getQuantity());
			h.setAfterStockQty(stockMapper.findStock(i.getProductCode(), i.getOptionNo()));
			h.setOrderNo(orderNo);
			h.setItemNo(i.getItemNo());
			h.setActorType(actorType);
			h.setReason(reason);
			h.setCreatedBy(actor);
			h.setUpdatedBy(actor);
			stockMapper.insertHistory(h);
		}

		// 쿠폰 돌려주기 (기한이 지난 쿠폰은 사용 그대로, 복원일시도 비움)
		for (OrderCoupon c : couponMapper.findOrderCoupons(orderNo)) {
			if (c.getRestoredAt() == null && couponMapper.restore(c.getMemberId(), c.getMemberCouponNo(), now, actor) > 0) {
				couponMapper.markOrderCouponRestored(orderNo, c.getUseNo(), now, actor);
			}
		}

		// 포인트 환원
		if (o.getMemberId() != null && o.getPointAmount() > 0) {
			pointService.restore(o.getMemberId(), o.getPointAmount().intValue(), orderNo, "결제 전 주문 취소 포인트 환원", actor, now);
		}
	}
}
