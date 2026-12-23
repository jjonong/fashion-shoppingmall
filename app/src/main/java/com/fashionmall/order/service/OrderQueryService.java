package com.fashionmall.order.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.common.photo.DemoPhotos;
import com.fashionmall.order.domain.OrderBrand;
import com.fashionmall.order.domain.OrderDelivery;
import com.fashionmall.order.domain.OrderItem;
import com.fashionmall.order.domain.Orders;
import com.fashionmall.order.dto.OrderResultView;
import com.fashionmall.order.dto.OrderSheetView;
import com.fashionmall.order.mapper.OrderMapper;
import com.fashionmall.payment.domain.Payment;
import com.fashionmall.payment.domain.PaymentCard;
import com.fashionmall.payment.domain.PaymentVaccount;
import com.fashionmall.payment.mapper.PaymentMapper;
import com.fashionmall.payment.pg.TossCodes;
import com.fashionmall.payment.pg.TossPaymentsClient;
import com.fashionmall.payment.service.PaymentIds;
import com.fashionmall.payment.service.PaymentService.OrderNotFoundException;

/** 주문 결과 조회 (주문 완료 화면, 결제 실패 뒤 다시 결제 화면). 회원 본인 주문만 */
@Service
public class OrderQueryService {

	private final OrderMapper orderMapper;
	private final PaymentMapper paymentMapper;
	private final DemoPhotos photos;
	private final TossPaymentsClient toss;
	private final PaymentIds paymentIds;

	public OrderQueryService(OrderMapper orderMapper, PaymentMapper paymentMapper, DemoPhotos photos, TossPaymentsClient toss,
			PaymentIds paymentIds) {
		this.orderMapper = orderMapper;
		this.paymentMapper = paymentMapper;
		this.photos = photos;
		this.toss = toss;
		this.paymentIds = paymentIds;
	}

	@Transactional(readOnly = true)
	public OrderResultView result(String memberId, String orderNo) {
		Orders o = orderMapper.findOrder(orderNo);
		if (!OrderOwner.owns(memberId, o)) {
			throw new OrderNotFoundException();
		}
		Map<String, String> brandNames = new HashMap<>();
		for (OrderBrand b : orderMapper.findBrands(orderNo)) {
			brandNames.put(b.getBrandId(), b.getBrandNameEn());
		}
		List<OrderResultView.Item> items = new ArrayList<>();
		long earn = 0;
		for (OrderItem i : orderMapper.findItems(orderNo)) {
			items.add(new OrderResultView.Item(i.getProductCode(), i.getProductName(), brandNames.get(i.getBrandId()),
					i.getBrandColorName() + " / " + i.getSizeLabel(), i.getQuantity(), photos.product(i.getProductCode(), 0, 240, 320)));
			earn += i.getEarnPoint();
		}
		OrderDelivery d = orderMapper.findDelivery(orderNo);
		OrderResultView.Delivery delivery = d == null ? null
				: new OrderResultView.Delivery(d.getRecipientName(), d.getZipcode(), d.getAddress1(), d.getAddress2(), d.getDeliveryRequest());

		List<Payment> pays = paymentMapper.findByOrder(orderNo).stream().filter(p -> "PAY".equals(p.getTxType())).toList();
		OrderResultView.Payment payment = pays.isEmpty() ? null : payment(pays.get(pays.size() - 1));
		boolean waiting = "PAYMENT_WAITING".equals(o.getStatus());
		return new OrderResultView(orderNo, o.getStatus(), o.getCreatedAt(), o.getPaidAt(), items, o.getProductAmount(),
				o.getDiscountAmount(), o.getPointAmount(), o.getShippingFee(), o.getPayAmount(), earn, delivery, payment,
				waiting ? new OrderSheetView.Toss(toss.clientKey(), paymentIds.customerKey(memberId, o.getOrderSheetKey())) : null,
				o.getMemberId() == null);
	}

	private OrderResultView.Payment payment(Payment p) {
		String method = "EASY_PAY".equals(p.getPayMethod())
				? TossCodes.EASY_PAY_NAMES.getOrDefault(p.getEasyPayProvider(), "간편결제")
				: TossCodes.PAY_METHOD_NAMES.getOrDefault(p.getPayMethod(), p.getPayMethod());
		List<String> detail = new ArrayList<>();
		PaymentCard c = paymentMapper.findCard(p.getOrderNo(), p.getPaymentNo());
		if (c != null) {
			detail.add(TossCodes.cardName(c.getCardCompanyCode()) + (c.getCardNoMasked() == null ? "" : " " + c.getCardNoMasked()));
			detail.add(c.getInstallmentMonths() == 0 ? "일시불" : c.getInstallmentMonths() + "개월 할부");
			detail.add("승인번호 " + c.getApprovalNo());
		}
		if (p.getBankCode() != null) {
			detail.add(TossCodes.bankName(p.getBankCode()));
		}
		PaymentVaccount v = paymentMapper.findVaccount(p.getOrderNo(), p.getPaymentNo());
		OrderResultView.Vaccount vaccount = v == null ? null
				: new OrderResultView.Vaccount(TossCodes.bankName(v.getBankCode()), v.getVaccountNo(), v.getDepositDueAt());
		return new OrderResultView.Payment(method, String.join(" · ", detail), p.getStatus(), p.getFailReason(), vaccount);
	}
}
