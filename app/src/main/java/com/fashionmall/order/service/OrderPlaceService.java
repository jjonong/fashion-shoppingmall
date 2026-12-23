package com.fashionmall.order.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.benefit.domain.OrderCoupon;
import com.fashionmall.benefit.domain.OrderItemCoupon;
import com.fashionmall.benefit.dto.UsableCoupon;
import com.fashionmall.benefit.mapper.CouponMapper;
import com.fashionmall.benefit.service.PointException;
import com.fashionmall.benefit.service.PointService;
import com.fashionmall.common.crypto.PersonalDataCrypto;
import com.fashionmall.member.domain.MemberAccount;
import com.fashionmall.member.domain.MemberAddress;
import com.fashionmall.member.domain.Terms;
import com.fashionmall.member.mapper.MemberAddressMapper;
import com.fashionmall.member.mapper.MemberInfoMapper;
import com.fashionmall.member.mapper.MemberMapper;
import com.fashionmall.member.service.MemberRules;
import com.fashionmall.order.domain.OrderBrand;
import com.fashionmall.order.domain.OrderDelivery;
import com.fashionmall.order.domain.OrderItem;
import com.fashionmall.order.domain.OrderTermsAgreement;
import com.fashionmall.order.domain.Orders;
import com.fashionmall.order.dto.ExtraArea;
import com.fashionmall.order.dto.GuestOrderer;
import com.fashionmall.order.dto.OrderSheet;
import com.fashionmall.order.dto.PaymentStart;
import com.fashionmall.order.dto.PlaceOrderRequest;
import com.fashionmall.order.dto.PlaceOrderRequest.NewAddress;
import com.fashionmall.order.dto.SheetLine;
import com.fashionmall.order.mapper.OrderMapper;
import com.fashionmall.payment.service.PaymentService;
import com.fashionmall.product.domain.ProductStockHistory;
import com.fashionmall.product.mapper.StockMapper;

/**
 * 결제하기 = 주문 생성 (한 트랜잭션): 주문 번호 발급(따로 커밋) → 주문 · 주문 브랜드 · 주문 상세(스냅샷) · 주문 배송지 · 주문 약관 동의 →
 * 쿠폰 사용(회원 쿠폰 사용 처리 + 주문 쿠폰 사용 + 주문 상세 쿠폰 배분) → 포인트 사용 → 재고 차감(옵션 순서대로, 모자라면 전체 취소) →
 * 결제 대기 행. 금액은 화면 값이 아니라 주문서 계산을 다시 해서 정한다.
 * <p>
 * 같은 주문서 키로 다시 들어오면(더블클릭·새로 고침) 새 주문을 만들지 않고 그 주문의 결제창을 다시 연다.
 */
@Service
public class OrderPlaceService {

	private final OrderSheetService sheetService;
	private final OrderNoService orderNoService;
	private final OrderMapper orderMapper;
	private final CouponMapper couponMapper;
	private final PointService pointService;
	private final StockMapper stockMapper;
	private final MemberMapper memberMapper;
	private final MemberAddressMapper addressMapper;
	private final PaymentService paymentService;
	private final PersonalDataCrypto crypto;
	private final MemberInfoMapper memberInfoMapper;
	private final PasswordEncoder passwordEncoder;
	private final int maxWaiting;

	public OrderPlaceService(OrderSheetService sheetService, OrderNoService orderNoService, OrderMapper orderMapper,
			CouponMapper couponMapper, PointService pointService, StockMapper stockMapper, MemberMapper memberMapper,
			MemberAddressMapper addressMapper, PaymentService paymentService, PersonalDataCrypto crypto,
			MemberInfoMapper memberInfoMapper, PasswordEncoder passwordEncoder, @Value("${fashionmall.order.max-waiting:3}") int maxWaiting) {
		this.memberInfoMapper = memberInfoMapper;
		this.passwordEncoder = passwordEncoder;
		this.maxWaiting = maxWaiting;
		this.sheetService = sheetService;
		this.orderNoService = orderNoService;
		this.orderMapper = orderMapper;
		this.couponMapper = couponMapper;
		this.pointService = pointService;
		this.stockMapper = stockMapper;
		this.memberMapper = memberMapper;
		this.addressMapper = addressMapper;
		this.paymentService = paymentService;
		this.crypto = crypto;
	}

	/** 주소·받는 분 (저장된 배송지 또는 새로 입력) */
	private record Destination(String recipientName, String phoneEnc, String zipcode, String address1, String address2) {
	}

	/**
	 * @param channel 주문 경로 (PC_WEB/MOBILE_WEB)
	 * @param ip      접속 IP (주문 약관 동의 기록)
	 */
	@Transactional
	public PaymentStart place(OrderSheet sheet, PlaceOrderRequest req, String channel, String ip) {
		return place(sheet, req, channel, ip, null);
	}

	/** @param orderer 비회원 주문이면 휴대폰 인증을 마친 주문자 (세션 값), 회원이면 null */
	@Transactional
	public PaymentStart place(OrderSheet sheet, PlaceOrderRequest req, String channel, String ip, GuestOrderer orderer) {
		String memberId = sheet.memberId(); // 비회원이면 GUEST (등록자로 남고, 회원 표는 이 값으로 조회하지 않음)
		boolean guest = OrderOwner.isGuest(memberId);
		LocalDateTime now = sheetService.now();
		if (!guest) {
			memberInfoMapper.lockAccount(memberId); // 한 회원의 주문은 차례로: 동시에 보내도 결제 대기 주문 수를 넘지 못하게
		}

		// 0. 같은 주문서로 이미 만든 주문: 결제 대기면 결제창만 다시
		Orders existing = orderMapper.findBySheetKey(sheet.key());
		if (existing != null) {
			Orders locked = orderMapper.lockOrder(existing.getOrderNo());
			if (!OrderOwner.owns(memberId, locked)) { // 비회원으로 주문한 뒤 로그인한 경우 등
				throw new OrderException("이미 주문한 주문서입니다. 상품을 다시 골라 주문해 주세요.");
			}
			if (!"PAYMENT_WAITING".equals(locked.getStatus())) {
				throw new OrderException("이미 주문을 마친 주문서입니다. 주문 내역을 확인해 주세요.");
			}
			return paymentService.startAttempt(locked, req.payMethod(), memberId);
		}
		String ordererPhoneHash = null;
		if (guest) {
			checkGuest(req.guest(), orderer);
			ordererPhoneHash = crypto.hmac(orderer.phone());
		}
		if ((guest ? orderMapper.countGuestWaiting(ordererPhoneHash) : orderMapper.countWaiting(memberId)) >= maxWaiting) {
			throw new OrderException("결제하지 않은 주문이 " + maxWaiting + "건 있습니다. " + (guest ? "비회원 주문 조회" : "주문 내역") + "에서 결제하거나 취소한 뒤 다시 주문해 주세요.");
		}
		if (req.payMethod() == null || req.payMethod().method() == null) {
			throw new OrderException("결제 수단을 골라 주세요.");
		}

		// 1. 주문 약관: 지금 시행 중인 필수 약관 모두 동의
		List<Terms> terms = sheetService.terms(memberId, now);
		Set<String> agreed = req.agreedTerms() == null ? Set.of() : Set.copyOf(req.agreedTerms());
		for (Terms t : terms) {
			if ("Y".equals(t.getIsRequired()) && !agreed.contains(t.getTermsType())) {
				throw new OrderException("[필수] " + t.getTermsName() + "에 동의해 주세요.");
			}
		}

		// 2. 배송지
		Destination dest = destination(memberId, req);
		String request = trimToNull(req.deliveryRequest());
		if (request != null && request.length() > 100) {
			throw new OrderException("배송 요청사항은 100자까지 쓸 수 있습니다.");
		}

		// 3. 지금 값 + 쿠폰 잠금 + 금액 다시 계산 (포인트 한도를 넘으면 예외)
		OrderSheetService.Loaded loaded = sheetService.load(sheet, now);
		OrderPricing.Choice choice = req.coupons() == null ? OrderPricing.Choice.none() : req.coupons();
		Set<Integer> nos = new HashSet<>();
		if (choice.product() != null) {
			choice.product().values().stream().filter(v -> v != null).forEach(nos::add);
		}
		if (choice.cart() != null) {
			nos.add(choice.cart());
		}
		if (choice.shipping() != null) {
			nos.add(choice.shipping());
		}
		if (guest && (!nos.isEmpty() || (req.point() != null && req.point() != 0))) {
			throw new OrderException("쿠폰과 포인트는 로그인한 회원만 쓸 수 있습니다.");
		}
		Map<Integer, UsableCoupon> coupons = nos.isEmpty() ? Map.of()
				: OrderSheetService.byNo(couponMapper.lockUsable(memberId, nos, now));
		ExtraArea area = sheetService.extraArea(dest.zipcode());
		int point = req.point() == null ? 0 : req.point();
		OrderPricing.Result r = OrderPricing.calc(
				sheetService.input(loaded, coupons, area, choice, point, sheetService.pointBalance(memberId)), true);

		// 4. 주문 번호 (따로 커밋) + 주문
		String orderNo = orderNoService.next(now.toLocalDate());
		Orders o = new Orders();
		o.setOrderNo(orderNo);
		o.setOrderSheetKey(sheet.key());
		o.setOrderChannel(channel);
		if (guest) {
			o.setGuestPasswordHash(passwordEncoder.encode(req.guest().password()));
			o.setOrdererName(orderer.name());
			o.setOrdererPhoneEnc(crypto.encrypt(orderer.phone()));
			o.setOrdererPhoneHash(ordererPhoneHash);
			o.setOrdererEmail(req.guest().email().trim());
			o.setOrdererVerifiedAt(orderer.verifiedAt());
		} else {
			MemberAccount m = memberMapper.findById(memberId);
			o.setMemberId(memberId);
			o.setOrdererName(m.getMemberName());
			o.setOrdererPhoneEnc(m.getPhoneEnc());
			o.setOrdererPhoneHash(m.getPhoneHash());
			o.setOrdererEmail(m.getEmail());
		}
		o.setProductAmount(r.productAmount());
		o.setDiscountAmount(r.couponDiscount());
		o.setPointAmount(r.pointAmount());
		o.setShippingFee(r.shippingFee());
		o.setPayAmount(r.payAmount());
		o.setCreatedBy(memberId);
		o.setUpdatedBy(memberId);
		o.setCreatedAt(now);
		try {
			orderMapper.insertOrder(o);
		} catch (DuplicateKeyException e) {
			throw new OrderException("이미 주문한 주문서입니다. 주문 내역을 확인해 주세요.");
		}

		// 주문 브랜드
		List<OrderBrand> brands = new ArrayList<>();
		Map<String, String> brandNames = new HashMap<>();
		loaded.lines().forEach(l -> brandNames.putIfAbsent(l.getBrandId(), l.getBrandNameEn()));
		for (OrderPricing.PricedBrand b : r.brands()) {
			OrderBrand ob = new OrderBrand();
			ob.setOrderNo(orderNo);
			ob.setBrandId(b.brandId());
			ob.setBrandNameEn(brandNames.get(b.brandId()));
			ob.setProductAmount(b.productAmount());
			ob.setShippingFee(b.shippingFee());
			ob.setExtraShippingFee(b.extraShippingFee());
			ob.setCreatedBy(memberId);
			ob.setUpdatedBy(memberId);
			brands.add(ob);
		}
		orderMapper.insertBrands(brands);

		// 주문 상세 (스냅샷 + 할인·포인트·적립 예정·수수료율)
		Map<String, OrderPricing.PricedLine> priced = new HashMap<>();
		r.lines().forEach(pl -> priced.put(pl.key(), pl));
		Map<String, Integer> itemNoOf = new HashMap<>();
		Map<String, BigDecimal> rates = new HashMap<>();
		List<OrderItem> items = new ArrayList<>();
		int itemNo = 0;
		for (SheetLine l : loaded.lines()) {
			OrderPricing.PricedLine pl = priced.get(l.getKey());
			OrderItem i = new OrderItem();
			i.setOrderNo(orderNo);
			i.setItemNo(++itemNo);
			i.setBrandId(l.getBrandId());
			i.setProductCode(l.getProductCode());
			i.setOptionNo(l.getOptionNo());
			i.setProductName(l.getProductName());
			i.setBrandColorName(l.getBrandColorName());
			i.setSizeLabel(l.getSizeLabel());
			i.setListPrice(l.getListPrice());
			i.setSalePrice(l.getSalePrice());
			i.setExtraPrice(l.getExtraPrice());
			i.setQuantity(l.getQuantity());
			i.setDiscountAmount(pl.discount());
			i.setPointAmount(pl.point());
			i.setEarnPoint(pl.earnPoint());
			i.setCommissionRate(rates.computeIfAbsent(l.getSellerId(), s -> {
				BigDecimal rate = orderMapper.findCommissionRate(s, now.toLocalDate());
				return rate == null ? BigDecimal.ZERO : rate;
			}));
			i.setCreatedBy(memberId);
			i.setUpdatedBy(memberId);
			items.add(i);
			itemNoOf.put(l.getKey(), i.getItemNo());
		}
		orderMapper.insertItems(items);

		// 주문 배송지
		OrderDelivery d = new OrderDelivery();
		d.setOrderNo(orderNo);
		d.setRecipientName(dest.recipientName());
		d.setRecipientPhoneEnc(dest.phoneEnc());
		d.setZipcode(dest.zipcode());
		d.setAddress1(dest.address1());
		d.setAddress2(dest.address2());
		d.setDeliveryRequest(request);
		d.setCreatedBy(memberId);
		d.setUpdatedBy(memberId);
		orderMapper.insertDelivery(d);

		// 주문 약관 동의 (동의한 지금 시행 약관)
		List<OrderTermsAgreement> agreements = new ArrayList<>();
		for (Terms t : terms) {
			if (agreed.contains(t.getTermsType())) {
				OrderTermsAgreement a = new OrderTermsAgreement();
				a.setOrderNo(orderNo);
				a.setTermsType(t.getTermsType());
				a.setVersion(t.getVersion());
				a.setIpAddress(ip == null ? "0.0.0.0" : (ip.length() > 45 ? ip.substring(0, 45) : ip));
				a.setCreatedBy(memberId);
				a.setUpdatedBy(memberId);
				agreements.add(a);
			}
		}
		if (!agreements.isEmpty()) {
			orderMapper.insertTermsAgreements(agreements);
		}

		// 5. 쿠폰 사용
		int useNo = 0;
		for (OrderPricing.PricedCoupon c : r.coupons()) {
			if (couponMapper.markUsed(memberId, c.memberCouponNo(), now) == 0) {
				throw new OrderException(c.couponName() + "을(를) 쓸 수 없습니다. 쿠폰을 다시 골라 주세요.");
			}
			OrderCoupon oc = new OrderCoupon();
			oc.setOrderNo(orderNo);
			oc.setUseNo(++useNo);
			oc.setMemberId(memberId);
			oc.setMemberCouponNo(c.memberCouponNo());
			oc.setDiscountAmount(c.discount());
			oc.setBrandBurdenAmount(c.brandBurden());
			oc.setCreatedBy(memberId);
			oc.setUpdatedBy(memberId);
			couponMapper.insertOrderCoupon(oc);
			List<OrderItemCoupon> rows = new ArrayList<>();
			for (var e : c.allocation().entrySet()) {
				OrderItemCoupon ic = new OrderItemCoupon();
				ic.setOrderNo(orderNo);
				ic.setItemNo(itemNoOf.get(e.getKey()));
				ic.setUseNo(useNo);
				ic.setDiscountAmount(e.getValue());
				ic.setBrandBurdenAmount(c.burdenAllocation().getOrDefault(e.getKey(), 0L));
				ic.setCreatedBy(memberId);
				ic.setUpdatedBy(memberId);
				rows.add(ic);
			}
			couponMapper.insertOrderItemCoupons(rows);
		}

		// 6. 포인트 사용
		if (!guest) {
			try {
				pointService.use(memberId, (int) r.pointAmount(), orderNo, now);
			} catch (PointException e) {
				throw new OrderException(e.getMessage());
			}
		}

		// 7. 재고 차감: 상품 코드·옵션 번호 순서로(동시 주문끼리 교착 방지)
		List<OrderItem> byOption = new ArrayList<>(items);
		byOption.sort(Comparator.comparing(OrderItem::getProductCode).thenComparing(OrderItem::getOptionNo));
		for (OrderItem i : byOption) {
			if (stockMapper.deduct(i.getProductCode(), i.getOptionNo(), i.getQuantity(), memberId) == 0) {
				throw new OrderException(i.getProductName() + " (" + i.getBrandColorName() + " / " + i.getSizeLabel()
						+ ")의 재고가 모자랍니다. 수량을 줄이거나 다른 옵션을 골라 주세요.");
			}
			ProductStockHistory h = new ProductStockHistory();
			h.setProductCode(i.getProductCode());
			h.setOptionNo(i.getOptionNo());
			h.setHistoryNo(stockMapper.nextHistoryNo(i.getProductCode(), i.getOptionNo()));
			h.setChangeType("ORDER");
			h.setChangeQty(-i.getQuantity());
			h.setAfterStockQty(stockMapper.findStock(i.getProductCode(), i.getOptionNo()));
			h.setOrderNo(orderNo);
			h.setItemNo(i.getItemNo());
			h.setActorType("CUSTOMER");
			h.setCreatedBy(memberId);
			h.setUpdatedBy(memberId);
			stockMapper.insertHistory(h);
		}

		// 8. 결제 대기 → 결제창
		return paymentService.startAttempt(o, req.payMethod(), memberId);
	}

	/** 비회원 주문자: 휴대폰 인증 + 이메일 + 주문 비밀번호(가입 비밀번호와 같은 규칙) */
	private static void checkGuest(PlaceOrderRequest.Guest g, GuestOrderer orderer) {
		if (orderer == null) {
			throw new OrderException("주문자 휴대폰 인증을 해 주세요.");
		}
		String email = g == null ? null : trimToNull(g.email());
		if (email == null || email.length() > MemberRules.EMAIL_MAX || !MemberRules.EMAIL.matcher(email).matches()) {
			throw new OrderException("주문자 이메일을 확인해 주세요.");
		}
		String problem = MemberRules.passwordProblem(g.password(), null);
		if (problem != null) {
			throw new OrderException("주문 " + problem);
		}
		if (!g.password().equals(g.passwordConfirm())) {
			throw new OrderException("주문 비밀번호 확인이 다릅니다.");
		}
	}

	// ---------------------------------------------------------------- 배송지

	private Destination destination(String memberId, PlaceOrderRequest req) {
		boolean guest = OrderOwner.isGuest(memberId);
		if (req.addressNo() != null && !guest) {
			MemberAddress a = addressMapper.find(memberId, req.addressNo());
			if (a == null) {
				throw new OrderException("배송지를 다시 골라 주세요.");
			}
			return new Destination(a.getRecipientName(), a.getRecipientPhoneEnc(), a.getZipcode(), a.getAddress1(), a.getAddress2());
		}
		NewAddress n = req.newAddress();
		if (n == null) {
			throw new OrderException("배송지를 입력해 주세요.");
		}
		String name = trimToNull(n.recipientName());
		String phone = n.phone() == null ? "" : n.phone().replaceAll("\\D", "");
		String zipcode = trimToNull(n.zipcode());
		String address1 = trimToNull(n.address1());
		String address2 = trimToNull(n.address2());
		String addressName = trimToNull(n.addressName());
		if (name == null || name.length() > 50) {
			throw new OrderException("받는 분 이름을 50자 안으로 입력해 주세요.");
		}
		if (!phone.matches("01\\d{8,9}")) {
			throw new OrderException("받는 분 휴대폰 번호를 확인해 주세요.");
		}
		if (zipcode == null || !zipcode.matches("\\d{5}") || address1 == null) {
			throw new OrderException("주소 찾기로 우편번호와 주소를 입력해 주세요.");
		}
		if (address1.length() > 200 || (address2 != null && address2.length() > 200)) {
			throw new OrderException("주소가 너무 깁니다.");
		}
		if (addressName != null && addressName.length() > 20) {
			throw new OrderException("배송지 이름은 20자까지 쓸 수 있습니다.");
		}
		String phoneEnc = crypto.encrypt(phone);
		if (Boolean.TRUE.equals(n.save()) && !guest) {
			int count = addressMapper.count(memberId);
			if (count >= OrderSheetService.MAX_ADDRESSES) {
				throw new OrderException("배송지는 " + OrderSheetService.MAX_ADDRESSES + "개까지 저장할 수 있습니다. 저장하지 않고 주문하거나 배송지를 정리해 주세요.");
			}
			boolean makeDefault = Boolean.TRUE.equals(n.makeDefault()) || count == 0;
			if (makeDefault) {
				addressMapper.clearDefault(memberId, memberId);
			}
			MemberAddress a = new MemberAddress();
			a.setMemberId(memberId);
			a.setAddressNo(addressMapper.nextNo(memberId));
			a.setAddressName(addressName);
			a.setRecipientName(name);
			a.setRecipientPhoneEnc(phoneEnc);
			a.setZipcode(zipcode);
			a.setAddress1(address1);
			a.setAddress2(address2);
			a.setIsDefault(makeDefault ? "Y" : "N");
			a.setDeliveryRequest(trimToNull(req.deliveryRequest()));
			a.setCreatedBy(memberId);
			a.setUpdatedBy(memberId);
			addressMapper.insert(a);
		}
		return new Destination(name, phoneEnc, zipcode, address1, address2);
	}

	private static String trimToNull(String s) {
		if (s == null) {
			return null;
		}
		String t = s.trim();
		return t.isEmpty() ? null : t;
	}
}
