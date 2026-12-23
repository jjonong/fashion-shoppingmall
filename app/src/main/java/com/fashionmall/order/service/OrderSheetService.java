package com.fashionmall.order.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.benefit.dto.UsableCoupon;
import com.fashionmall.benefit.mapper.CouponMapper;
import com.fashionmall.benefit.service.PointService;
import com.fashionmall.brand.domain.BrandShippingPolicy;
import com.fashionmall.brand.mapper.BrandMapper;
import com.fashionmall.common.crypto.PersonalDataCrypto;
import com.fashionmall.common.photo.DemoPhotos;
import com.fashionmall.member.domain.MemberAccount;
import com.fashionmall.member.domain.MemberAddress;
import com.fashionmall.member.domain.MemberGrade;
import com.fashionmall.member.domain.Terms;
import com.fashionmall.member.mapper.MemberAddressMapper;
import com.fashionmall.member.mapper.MemberMapper;
import com.fashionmall.member.mapper.TermsMapper;
import com.fashionmall.order.dto.CartAddLine;
import com.fashionmall.order.dto.CartLine;
import com.fashionmall.order.dto.ExtraArea;
import com.fashionmall.order.dto.OrderCalcRequest;
import com.fashionmall.order.dto.OrderCalcView;
import com.fashionmall.order.dto.OrderSheet;
import com.fashionmall.order.dto.OrderSheetView;
import com.fashionmall.order.dto.OrderSheetView.CouponOption;
import com.fashionmall.order.dto.SheetLine;
import com.fashionmall.order.mapper.CartMapper;
import com.fashionmall.order.mapper.OrderMapper;
import com.fashionmall.payment.pg.TossPaymentsClient;
import com.fashionmall.payment.service.PaymentIds;
import com.fashionmall.product.domain.ProductCategory;
import com.fashionmall.product.mapper.ProductMapper;
import com.fashionmall.product.service.CategoryTree;

/**
 * 주문서: 장바구니에서 고른 줄 또는 상품 상세의 바로 구매로 연다.
 * <ul>
 * <li>열 때 주문서 키(UUID)를 발급하고 살 옵션·수량을 세션에 둔다. 가격·재고는 늘 지금 값으로 다시 읽음
 * <li>비회원(주인 {@link OrderOwner#GUEST})은 쿠폰·포인트·저장된 배송지·등급이 없고 약관에 비회원 개인정보 수집 동의가 더해짐
 * <li>금액(쿠폰 배분·포인트·배송비·적립 예정)은 {@link OrderPricing}: 화면이 배송지·쿠폰·포인트를 바꿀 때마다 다시 계산하고, 주문 때도 같은 계산을 다시 함
 * </ul>
 */
@Service
public class OrderSheetService {

	/** 회원이 저장할 수 있는 배송지 수 (설계: 최대 20개, 앱 검증) */
	public static final int MAX_ADDRESSES = 20;
	static final String AGREE_POINT_ORDER = "ORDER";
	static final String AGREE_POINT_GUEST = "GUEST_ORDER";

	private final OrderMapper orderMapper;
	private final CartMapper cartMapper;
	private final BrandMapper brandMapper;
	private final ProductMapper productMapper;
	private final CouponMapper couponMapper;
	private final PointService pointService;
	private final MemberMapper memberMapper;
	private final MemberAddressMapper addressMapper;
	private final TermsMapper termsMapper;
	private final PersonalDataCrypto crypto;
	private final DemoPhotos photos;
	private final TossPaymentsClient toss;
	private final PaymentIds paymentIds;
	private final Clock clock;

	public OrderSheetService(OrderMapper orderMapper, CartMapper cartMapper, BrandMapper brandMapper, ProductMapper productMapper,
			CouponMapper couponMapper, PointService pointService, MemberMapper memberMapper, MemberAddressMapper addressMapper,
			TermsMapper termsMapper, PersonalDataCrypto crypto, DemoPhotos photos, TossPaymentsClient toss, PaymentIds paymentIds,
			Clock clock) {
		this.orderMapper = orderMapper;
		this.cartMapper = cartMapper;
		this.brandMapper = brandMapper;
		this.productMapper = productMapper;
		this.couponMapper = couponMapper;
		this.pointService = pointService;
		this.memberMapper = memberMapper;
		this.addressMapper = addressMapper;
		this.termsMapper = termsMapper;
		this.crypto = crypto;
		this.photos = photos;
		this.toss = toss;
		this.paymentIds = paymentIds;
		this.clock = clock;
	}

	LocalDateTime now() {
		return LocalDateTime.now(clock).withNano(0);
	}

	// ---------------------------------------------------------------- 주문서 열기

	/**
	 * @param lines    바로 구매로 고른 옵션들 (장바구니에서 열면 null)
	 * @param cartKeys 장바구니에서 고른 줄 키 (바로 구매면 null)
	 */
	@Transactional(readOnly = true)
	public OrderSheet open(String memberId, List<CartAddLine> lines, Collection<String> cartKeys) {
		return open(memberId, lines, cartKeys, false);
	}

	/** @param guestCart 비회원이 브라우저 장바구니에서 고른 줄(lines): 결제가 끝나면 화면이 장바구니에서 지움 */
	@Transactional(readOnly = true)
	public OrderSheet open(String memberId, List<CartAddLine> lines, Collection<String> cartKeys, boolean guestCart) {
		List<OrderSheet.Item> items = new ArrayList<>();
		boolean fromCart = cartKeys != null;
		if (lines != null && lines.size() > CartService.MAX_LINES) {
			throw new OrderException("한 번에 " + CartService.MAX_LINES + "개 상품까지 주문할 수 있습니다.");
		}
		if (fromCart) {
			Set<String> keys = Set.copyOf(cartKeys);
			for (CartLine c : cartMapper.findLines(memberId, now())) {
				if (keys.contains(c.getKey())) {
					items.add(new OrderSheet.Item(c.getProductCode(), c.getOptionNo(), c.getQuantity()));
				}
			}
		} else if (lines != null) {
			Map<String, OrderSheet.Item> merged = new LinkedHashMap<>();
			for (CartAddLine a : lines) {
				merged.merge(a.productCode() + "-" + a.optionNo(), new OrderSheet.Item(a.productCode(), a.optionNo(), a.quantity()),
						(x, y) -> new OrderSheet.Item(x.productCode(), x.optionNo(), x.quantity() + y.quantity()));
			}
			items.addAll(merged.values());
		}
		if (items.isEmpty()) {
			throw new OrderException("주문할 상품을 골라 주세요.");
		}
		LocalDateTime now = now();
		for (OrderSheet.Item i : items) {
			checkBuyable(orderMapper.findSheetLine(i.productCode(), i.optionNo(), now), i.quantity());
		}
		return new OrderSheet(UUID.randomUUID().toString(), memberId, List.copyOf(items), fromCart || guestCart);
	}

	/** 살 수 있는 줄인지 (판매 중 · 옵션 판매 중 · 재고 · 한 옵션 최대 수량) */
	static SheetLine checkBuyable(SheetLine l, int quantity) {
		if (l == null || !l.isProductOnSale()) {
			throw new OrderException((l == null ? "" : l.getProductName() + ": ") + "판매하지 않는 상품입니다.");
		}
		String label = l.getProductName() + " (" + l.getBrandColorName() + " / " + l.getSizeLabel() + ")";
		if (!l.isOptionActive() || l.getStockQty() <= 0) {
			throw new OrderException(label + "은(는) 품절입니다.");
		}
		if (quantity < 1 || quantity > CartService.MAX_QTY) {
			throw new OrderException("수량은 1개부터 " + CartService.MAX_QTY + "개까지 고를 수 있습니다.");
		}
		if (quantity > l.getStockQty()) {
			throw new OrderException(label + "은(는) 재고가 " + l.getStockQty() + "개 남았습니다. 수량을 줄여 주세요.");
		}
		l.setQuantity(quantity);
		return l;
	}

	// ---------------------------------------------------------------- 지금 값 읽기 (주문서 보기·계산·주문이 같이 씀)

	/** 주문서 줄의 지금 값과 금액 계산에 필요한 것 */
	record Loaded(List<SheetLine> lines, Map<String, List<String>> categoryPaths, Map<String, BrandShippingPolicy> policies,
			MemberGrade grade) {

		List<OrderPricing.Line> pricingLines() {
			List<OrderPricing.Line> out = new ArrayList<>();
			for (SheetLine l : lines) {
				out.add(new OrderPricing.Line(l.getKey(), l.getBrandId(), l.getProductCode(), categoryPaths.get(l.getKey()),
						l.getUnitPrice(), l.getListPrice() + l.getExtraPrice(), l.getQuantity()));
			}
			return out;
		}
	}

	/** 주문서 줄을 지금 값으로 (살 수 없게 된 줄이 있으면 OrderException). 브랜드별로 모음(처음 나온 브랜드 순) */
	Loaded load(OrderSheet sheet, LocalDateTime now) {
		Map<String, List<SheetLine>> byBrand = new LinkedHashMap<>();
		for (OrderSheet.Item i : sheet.items()) {
			SheetLine l = checkBuyable(orderMapper.findSheetLine(i.productCode(), i.optionNo(), now), i.quantity());
			byBrand.computeIfAbsent(l.getBrandId(), k -> new ArrayList<>()).add(l);
		}
		List<SheetLine> lines = byBrand.values().stream().flatMap(List::stream).toList();
		CategoryTree tree = new CategoryTree(productMapper.findCategories());
		Map<String, List<String>> paths = new HashMap<>();
		Map<String, BrandShippingPolicy> policies = new HashMap<>();
		for (SheetLine l : lines) {
			paths.put(l.getKey(), tree.path(l.getCategoryCode()).stream().map(ProductCategory::getCategoryCode).toList());
			policies.computeIfAbsent(l.getBrandId(), brandMapper::findShippingPolicy);
		}
		return new Loaded(lines, paths, policies, OrderOwner.isGuest(sheet.memberId()) ? null : memberMapper.findGradeOf(sheet.memberId()));
	}

	/** 지금 시행 중인 주문 약관 (비회원이면 비회원 개인정보 수집 동의도) */
	List<Terms> terms(String owner, LocalDateTime now) {
		List<Terms> out = new ArrayList<>(termsMapper.findCurrent(AGREE_POINT_ORDER, now));
		if (OrderOwner.isGuest(owner)) {
			out.addAll(termsMapper.findCurrent(AGREE_POINT_GUEST, now));
		}
		return out;
	}

	private List<UsableCoupon> usableCoupons(String owner, LocalDateTime now) {
		return OrderOwner.isGuest(owner) ? List.of() : couponMapper.findUsable(owner, now);
	}

	int pointBalance(String owner) {
		return OrderOwner.isGuest(owner) ? 0 : pointService.balance(owner);
	}

	ExtraArea extraArea(String zipcode) {
		return zipcode == null || zipcode.isBlank() ? null : orderMapper.findExtraArea(zipcode.trim());
	}

	static Map<Integer, UsableCoupon> byNo(List<UsableCoupon> coupons) {
		Map<Integer, UsableCoupon> m = new LinkedHashMap<>();
		coupons.forEach(c -> m.put(c.getMemberCouponNo(), c));
		return m;
	}

	OrderPricing.Input input(Loaded loaded, Map<Integer, UsableCoupon> coupons, ExtraArea area, OrderPricing.Choice choice,
			int point, int balance) {
		return new OrderPricing.Input(loaded.pricingLines(), loaded.policies(), area == null ? null : area.getAreaType(), coupons,
				choice, point, balance, loaded.grade() == null ? null : loaded.grade().getPointRate());
	}

	static OrderCalcView toView(OrderPricing.Result r, ExtraArea area) {
		return new OrderCalcView(
				r.brands().stream().map(b -> new OrderCalcView.Brand(b.brandId(), b.productAmount(), b.shippingFee(), b.extraShippingFee(),
						b.freeShippingLeft())).toList(),
				r.lines().stream().map(l -> new OrderCalcView.Line(l.key(), l.discount(), l.point(), l.earnPoint())).toList(),
				r.coupons().stream().map(c -> new OrderCalcView.Coupon(c.memberCouponNo(), c.couponType(), c.couponName(), c.discount(),
						c.shippingBrandId())).toList(),
				r.listAmount(), r.productAmount(), r.couponDiscount(), r.pointAmount(), r.pointMax(), r.shippingFee(), r.payAmount(),
				r.earnPoint(), area == null ? null : area.getAreaName());
	}

	// ---------------------------------------------------------------- 보기 · 계산

	@Transactional(readOnly = true)
	public OrderSheetView view(OrderSheet sheet) {
		LocalDateTime now = now();
		String memberId = sheet.memberId();
		Loaded loaded = load(sheet, now);
		List<UsableCoupon> coupons = usableCoupons(memberId, now);
		int balance = pointBalance(memberId);
		boolean guest = OrderOwner.isGuest(memberId);

		// 주문자 (비회원은 화면에서 휴대폰 인증)
		MemberAccount m = guest ? null : memberMapper.findById(memberId);
		OrderSheetView.Orderer orderer = guest ? null : new OrderSheetView.Orderer(m.getMemberName(), maskPhone(decryptOrNull(m.getPhoneEnc())),
				m.getEmail());

		// 배송지 (기본 배송지 먼저)
		List<OrderSheetView.Address> addresses = guest ? List.of() : addresses(memberId);

		// 브랜드별 상품 + 줄마다 쓸 수 있는 상품 쿠폰
		Map<String, OrderSheetView.Group> groups = new LinkedHashMap<>();
		Map<String, List<OrderSheetView.Line>> groupLines = new LinkedHashMap<>();
		for (SheetLine l : loaded.lines()) {
			List<String> path = loaded.categoryPaths().get(l.getKey());
			List<CouponOption> productCoupons = new ArrayList<>();
			for (UsableCoupon c : coupons) {
				if (UsableCoupon.PRODUCT.equals(c.getCouponType()) && c.appliesTo(l.getBrandId(), l.getProductCode(), path)) {
					boolean minOk = l.getLineAmount() >= c.getMinOrderAmount();
					productCoupons.add(option(c, minOk ? c.discountOf(l.getLineAmount()) : 0,
							minOk ? null : String.format("상품 금액 %,d원 이상", c.getMinOrderAmount())));
				}
			}
			groupLines.computeIfAbsent(l.getBrandId(), k -> new ArrayList<>())
					.add(new OrderSheetView.Line(l.getKey(), l.getProductCode(), l.getProductName(), l.getBrandColorName(),
							l.getSizeLabel(), l.getQuantity(), l.getUnitPrice(), l.getLineAmount(), l.getListAmount(),
							photos.product(l.getProductCode(), 0, 180, 240), productCoupons));
			groups.putIfAbsent(l.getBrandId(),
					new OrderSheetView.Group(l.getBrandId(), l.getBrandNameEn(), l.getBrandNameKo(), groupLines.get(l.getBrandId())));
		}

		// 장바구니·배송비 쿠폰 (이 쿠폰만 쓸 때의 예상 할인)
		List<CouponOption> cartCoupons = new ArrayList<>();
		List<CouponOption> shippingCoupons = new ArrayList<>();
		for (UsableCoupon c : coupons) {
			if (UsableCoupon.PRODUCT.equals(c.getCouponType())) {
				continue;
			}
			OrderPricing.Choice alone = UsableCoupon.CART.equals(c.getCouponType())
					? new OrderPricing.Choice(Map.of(), c.getMemberCouponNo(), null)
					: new OrderPricing.Choice(Map.of(), null, c.getMemberCouponNo());
			long expect = 0;
			String reason = null;
			try {
				expect = OrderPricing.calc(input(loaded, byNo(coupons), null, alone, 0, 0), false).couponDiscount();
			} catch (OrderException e) {
				reason = e.getMessage();
			}
			(UsableCoupon.CART.equals(c.getCouponType()) ? cartCoupons : shippingCoupons).add(option(c, expect, reason));
		}

		List<OrderSheetView.TermsItem> terms = terms(memberId, now).stream()
				.map(t -> new OrderSheetView.TermsItem(t.getTermsType(), t.getVersion(), t.getTermsName(), "Y".equals(t.getIsRequired()),
						t.getTermsContent()))
				.toList();

		// 처음 금액: 기본(첫) 배송지, 쿠폰·포인트 없이
		ExtraArea area = addresses.isEmpty() ? null : extraArea(addresses.get(0).zipcode());
		OrderCalcView calc = toView(OrderPricing.calc(input(loaded, byNo(coupons), area, OrderPricing.Choice.none(), 0, balance), false),
				area);

		return new OrderSheetView(sheet.key(), orderer, addresses, MAX_ADDRESSES, new ArrayList<>(groups.values()), cartCoupons,
				shippingCoupons, balance, loaded.grade() == null ? null : loaded.grade().getGradeName(),
				loaded.grade() == null ? null : loaded.grade().getPointRate(), terms,
				new OrderSheetView.Toss(toss.clientKey(), paymentIds.customerKey(memberId, sheet.key())), calc, guest);
	}

	/** 배송지·쿠폰·포인트를 바꿀 때마다: 쿠폰을 쓸 수 없으면 OrderException(문장), 포인트는 한도로 줄임 */
	@Transactional(readOnly = true)
	public OrderCalcView calc(OrderSheet sheet, OrderCalcRequest req) {
		LocalDateTime now = now();
		Loaded loaded = load(sheet, now);
		ExtraArea area = extraArea(req.zipcode());
		var coupons = byNo(usableCoupons(sheet.memberId(), now));
		int point = req.point() == null ? 0 : req.point();
		return toView(OrderPricing.calc(input(loaded, coupons, area, req.coupons(), point, pointBalance(sheet.memberId())), false),
				area);
	}

	private static CouponOption option(UsableCoupon c, long expect, String reason) {
		return new CouponOption(c.getMemberCouponNo(), c.getCouponName(), c.getDiscountText(), c.getMinOrderAmount(), c.getExpiresAt(),
				expect, expect > 0 ? null : (reason == null ? "지금 주문에는 쓸 수 없습니다" : reason));
	}

	/** 회원의 저장된 배송지 (연락처는 가림) */
	List<OrderSheetView.Address> addresses(String memberId) {
		List<OrderSheetView.Address> addresses = new ArrayList<>();
		for (MemberAddress a : addressMapper.findByMember(memberId)) {
			addresses.add(new OrderSheetView.Address(a.getAddressNo(), a.getAddressName(), a.getRecipientName(),
					maskPhone(decryptOrNull(a.getRecipientPhoneEnc())), a.getZipcode(), a.getAddress1(), a.getAddress2(),
					"Y".equals(a.getIsDefault()), a.getDeliveryRequest()));
		}
		return addresses;
	}

	String decryptOrNull(String enc) {
		try {
			return crypto.decrypt(enc);
		} catch (RuntimeException e) {
			return null; // 기초 데이터의 가짜 암호문 등
		}
	}

	/** 01012345678 → 010-****-5678 */
	public static String maskPhone(String digits) {
		if (digits == null || digits.length() < 8) {
			return digits == null ? "" : digits;
		}
		return digits.substring(0, 3) + "-****-" + digits.substring(digits.length() - 4);
	}
}
