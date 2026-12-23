package com.fashionmall.order.service;

import java.util.Collection;
import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.common.crypto.PersonalDataCrypto;
import com.fashionmall.member.domain.MemberAddress;
import com.fashionmall.member.mapper.MemberAddressMapper;
import com.fashionmall.order.domain.OrderDelivery;
import com.fashionmall.order.domain.OrderItem;
import com.fashionmall.order.domain.Orders;
import com.fashionmall.order.dto.AddressChange;
import com.fashionmall.order.dto.ExtraArea;
import com.fashionmall.order.dto.OrderSheetView;
import com.fashionmall.order.mapper.MyOrderMapper;
import com.fashionmall.order.mapper.OrderMapper;
import com.fashionmall.payment.service.PaymentService;

/**
 * 주문 후 배송지 변경: 고객(회원·비회원)과 운영자.
 * <ul>
 * <li>송장이 입력된 출고가 하나도 없을 때만 (주문 배송지는 주문 전체에 하나라, 한 브랜드라도 보냈으면 막음). 송장 입력과 같은 주문 행을 잠가 서로 엇갈리지 않음</li>
 * <li>제주·도서산간 추가 배송비 지역이 달라지면 막음 (배송비는 주문할 때 정해짐)</li>
 * <li>바뀌기 전 값은 주문 배송지 변경 이력에</li>
 * </ul>
 */
@Service
public class OrderAddressService {

	static final int REQUEST_MAX = 100;

	private final OrderMapper orderMapper;
	private final MyOrderMapper myMapper;
	private final MemberAddressMapper addressMapper;
	private final OrderSheetService sheetService;
	private final PersonalDataCrypto crypto;

	public OrderAddressService(OrderMapper orderMapper, MyOrderMapper myMapper, MemberAddressMapper addressMapper,
			OrderSheetService sheetService, PersonalDataCrypto crypto) {
		this.orderMapper = orderMapper;
		this.myMapper = myMapper;
		this.addressMapper = addressMapper;
		this.sheetService = sheetService;
		this.crypto = crypto;
	}

	/** 지금 배송지를 바꿀 수 있는지: 취소되지 않은 주문, 보낼 상품이 남아 있고, 송장이 입력된 출고가 없음 */
	static boolean changeable(String orderStatus, Collection<String> itemStatuses, Collection<String> shipmentStatuses) {
		return !"CANCELLED".equals(orderStatus) && itemStatuses.stream().anyMatch(s -> "ORDERED".equals(s) || "PREPARING".equals(s))
				&& shipmentStatuses.stream().allMatch("READY"::equals);
	}

	/** 고를 수 있는 저장된 배송지 */
	@Transactional(readOnly = true)
	public List<OrderSheetView.Address> addresses(String memberId) {
		return sheetService.addresses(memberId);
	}

	/** @param owner 회원 아이디 또는 비회원({@link OrderOwner#GUEST}) */
	@Transactional
	public void change(String owner, String orderNo, AddressChange c) {
		Orders o = orderMapper.lockOrder(orderNo);
		if (!OrderOwner.owns(owner, o)) {
			throw new PaymentService.OrderNotFoundException();
		}
		if (trimToNull(c.recipientName()) == null && c.addressNo() == null) {
			throw new OrderException("받는 분 이름을 입력해 주세요.");
		}
		MemberAddress saved = null;
		if (c.addressNo() != null) {
			saved = OrderOwner.isGuest(owner) ? null : addressMapper.find(owner, c.addressNo());
			if (saved == null) {
				throw new OrderException("배송지를 다시 골라 주세요.");
			}
		}
		apply(o, c, saved, "CUSTOMER", null, owner);
	}

	/** 운영자: 고객 요청을 대신 처리 (사유는 이력에) */
	@Transactional
	public void changeByAdmin(String orderNo, AddressChange c, String reason, String actor) {
		Orders o = orderMapper.lockOrder(orderNo);
		if (o == null) {
			throw new PaymentService.OrderNotFoundException();
		}
		if (c.addressNo() != null) {
			throw new OrderException("배송지를 직접 입력해 주세요.");
		}
		apply(o, c, null, "ADMIN", reason, actor);
	}

	private void apply(Orders o, AddressChange c, MemberAddress saved, String actorType, String reason, String actor) {
		String orderNo = o.getOrderNo();
		if (!changeable(o.getStatus(), orderMapper.findItems(orderNo).stream().map(OrderItem::getStatus).toList(),
				myMapper.findShipments(orderNo).stream().map(s -> s.getStatus()).toList())) {
			throw new OrderException("취소했거나 송장이 입력된 상품이 있는 주문은 배송지를 바꿀 수 없습니다.");
		}
		OrderDelivery now = orderMapper.findDelivery(orderNo);
		OrderDelivery next = new OrderDelivery();
		next.setOrderNo(orderNo);
		next.setUpdatedBy(actor);
		next.setDeliveryRequest(request(c.deliveryRequest()));
		if (saved != null) {
			next.setRecipientName(saved.getRecipientName());
			next.setRecipientPhoneEnc(saved.getRecipientPhoneEnc());
			next.setZipcode(saved.getZipcode());
			next.setAddress1(saved.getAddress1());
			next.setAddress2(saved.getAddress2());
		} else {
			boolean keepPhone = trimToNull(c.phone()) == null;
			Checked v = check(trimToNull(c.recipientName()) == null ? now.getRecipientName() : c.recipientName(), c.phone(), keepPhone,
					c.zipcode(), c.address1(), c.address2());
			next.setRecipientName(v.recipientName());
			next.setRecipientPhoneEnc(keepPhone ? now.getRecipientPhoneEnc() : crypto.encrypt(v.phone()));
			next.setZipcode(v.zipcode());
			next.setAddress1(v.address1());
			next.setAddress2(v.address2());
		}
		if (same(now, next)) {
			throw new OrderException("바뀐 내용이 없습니다.");
		}
		if (!Objects.equals(area(now.getZipcode()), area(next.getZipcode()))) {
			throw new OrderException("제주·도서산간은 배송비가 달라서, 그 지역으로(또는 그 지역에서) 배송지를 바꿀 수 없습니다. 주문을 취소하고 다시 주문해 주세요.");
		}
		orderMapper.insertDeliveryHistory(orderNo, actorType, reason, actor);
		orderMapper.updateDelivery(next);
	}

	private String area(String zipcode) {
		ExtraArea a = sheetService.extraArea(zipcode);
		return a == null ? null : a.getAreaType();
	}

	/** 암호문은 같은 번호라도 매번 달라서 풀어서 비교 */
	private boolean same(OrderDelivery a, OrderDelivery b) {
		return Objects.equals(a.getRecipientName(), b.getRecipientName()) && Objects.equals(a.getZipcode(), b.getZipcode())
				&& Objects.equals(a.getAddress1(), b.getAddress1()) && Objects.equals(a.getAddress2(), b.getAddress2())
				&& Objects.equals(a.getDeliveryRequest(), b.getDeliveryRequest())
				&& (a.getRecipientPhoneEnc().equals(b.getRecipientPhoneEnc()) || samePhone(a, b));
	}

	private boolean samePhone(OrderDelivery a, OrderDelivery b) {
		String x = sheetService.decryptOrNull(a.getRecipientPhoneEnc());
		return x != null && x.equals(sheetService.decryptOrNull(b.getRecipientPhoneEnc()));
	}

	// ---------------------------------------------------------------- 입력 검사 (주문할 때와 같이 씀)

	record Checked(String recipientName, String phone, String zipcode, String address1, String address2) {
	}

	static Checked check(String recipientName, String phone, boolean phoneOptional, String zipcode, String address1, String address2) {
		String name = trimToNull(recipientName);
		String digits = phone == null ? "" : phone.replaceAll("\\D", "");
		String zip = trimToNull(zipcode);
		String a1 = trimToNull(address1);
		String a2 = trimToNull(address2);
		if (name == null || name.length() > 50) {
			throw new OrderException("받는 분 이름을 50자 안으로 입력해 주세요.");
		}
		if (!phoneOptional && !digits.matches("01\\d{8,9}")) {
			throw new OrderException("받는 분 휴대폰 번호를 확인해 주세요.");
		}
		if (zip == null || !zip.matches("\\d{5}") || a1 == null) {
			throw new OrderException("주소 찾기로 우편번호와 주소를 입력해 주세요.");
		}
		if (a1.length() > 200 || (a2 != null && a2.length() > 200)) {
			throw new OrderException("주소가 너무 깁니다.");
		}
		return new Checked(name, digits, zip, a1, a2);
	}

	static String request(String s) {
		String r = trimToNull(s);
		if (r != null && r.length() > REQUEST_MAX) {
			throw new OrderException("배송 요청사항은 " + REQUEST_MAX + "자까지 쓸 수 있습니다.");
		}
		return r;
	}

	private static String trimToNull(String s) {
		return s == null || s.isBlank() ? null : s.trim();
	}
}
