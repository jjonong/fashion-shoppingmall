package com.fashionmall.order.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.brand.domain.BrandShippingPolicy;
import com.fashionmall.brand.mapper.BrandMapper;
import com.fashionmall.common.photo.DemoPhotos;
import com.fashionmall.order.dto.CartAddLine;
import com.fashionmall.order.dto.CartGroup;
import com.fashionmall.order.dto.CartLine;
import com.fashionmall.order.dto.CartLine.Status;
import com.fashionmall.order.dto.CartView;
import com.fashionmall.order.mapper.CartMapper;

/**
 * 장바구니. 회원은 DB에, 비회원은 브라우저에(상품 코드·옵션 번호·수량만) 두고 서버는 지금 값으로 계산만 해 준다. 로그인하면 합침.
 * <ul>
 * <li>같은 옵션을 다시 담으면 수량을 더함. 한 옵션은 최대 {@value #MAX_QTY}개와 재고 중 작은 수까지(상품 상세와 같음)
 * <li>담을 수 있는 줄은 최대 {@value #MAX_LINES}개
 * <li>가격·배송비는 저장하지 않고 늘 현재가로 계산. 재고는 장바구니에서 차감하지 않음(결제 요청 때)
 * <li>판매 종료·품절이 된 줄도 지우지 않고 보여 주고, 합계에서는 뺌
 * </ul>
 */
@Service
public class CartService {

	/** 한 옵션에 담을 수 있는 최대 수량 (상품 상세 MAX_QTY와 같음) */
	public static final int MAX_QTY = 10;
	/** 장바구니에 담을 수 있는 최대 줄 수 */
	public static final int MAX_LINES = 100;

	private final CartMapper cartMapper;
	private final BrandMapper brandMapper;
	private final DemoPhotos photos;
	private final Clock clock;

	public CartService(CartMapper cartMapper, BrandMapper brandMapper, DemoPhotos photos, Clock clock) {
		this.cartMapper = cartMapper;
		this.brandMapper = brandMapper;
		this.photos = photos;
		this.clock = clock;
	}

	// ---------------------------------------------------------------- 보기

	/**
	 * @param unselected 고르지 않은 줄 키(상품 코드-옵션 번호). 화면 체크박스를 끈 줄, 합계에서 뺌
	 */
	@Transactional(readOnly = true)
	public CartView view(String memberId, Collection<String> unselected) {
		return view(cartMapper.findLines(memberId, LocalDateTime.now(clock)), unselected);
	}

	/** 비회원 장바구니: 브라우저가 보낸 줄(최근 담은 순)을 지금 값으로. 없는 옵션은 뺌 */
	@Transactional(readOnly = true)
	public CartView viewGuest(List<CartAddLine> saved, Collection<String> unselected) {
		LocalDateTime now = LocalDateTime.now(clock);
		Map<String, CartLine> lines = new LinkedHashMap<>();
		for (CartAddLine a : saved == null ? List.<CartAddLine>of() : saved) {
			String key = a.productCode() + "-" + a.optionNo();
			if (lines.size() >= MAX_LINES || lines.containsKey(key) || a.quantity() < 1) {
				continue;
			}
			CartLine l = cartMapper.findOption(a.productCode(), a.optionNo(), now);
			if (l != null) {
				l.setQuantity(Math.min(a.quantity(), MAX_QTY));
				lines.put(key, l);
			}
		}
		return view(new ArrayList<>(lines.values()), unselected);
	}

	private CartView view(List<CartLine> lines, Collection<String> unselected) {
		Set<String> off = unselected == null ? Set.of() : Set.copyOf(unselected);

		// 브랜드별로 묶음 (최근 담은 줄이 있는 브랜드가 위)
		Map<String, List<CartLine>> byBrand = new LinkedHashMap<>();
		for (CartLine l : lines) {
			decide(l);
			l.setImageUrl(photos.product(l.getProductCode(), 0, 300, 400));
			l.setSelected(l.isOrderable() && !off.contains(l.getKey()));
			byBrand.computeIfAbsent(l.getBrandId(), k -> new ArrayList<>()).add(l);
		}
		List<CartGroup> groups = new ArrayList<>();
		long listAmount = 0;
		long productAmount = 0;
		long shippingFee = 0;
		int selectedCount = 0;
		for (List<CartLine> ls : byBrand.values()) {
			CartLine first = ls.get(0);
			BrandShippingPolicy policy = brandMapper.findShippingPolicy(first.getBrandId());
			long amount = ls.stream().filter(CartLine::isSelected).mapToLong(CartLine::getLineAmount).sum();
			long fee = ShippingFees.baseFee(policy, amount);
			groups.add(new CartGroup(first.getBrandId(), first.getBrandNameEn(), first.getBrandNameKo(), ls, amount, fee,
					policy == null ? 0 : policy.getBaseShippingFee(), policy == null ? null : policy.getFreeShippingMinAmount(),
					ShippingFees.freeShippingLeft(policy, amount)));
			listAmount += ls.stream().filter(CartLine::isSelected).mapToLong(CartLine::getListAmount).sum();
			productAmount += amount;
			shippingFee += fee;
			selectedCount += (int) ls.stream().filter(CartLine::isSelected).count();
		}
		return new CartView(groups, lines.size(), selectedCount, listAmount, productAmount, shippingFee, productAmount + shippingFee);
	}

	/** 헤더의 장바구니 수 */
	@Transactional(readOnly = true)
	public int count(String memberId) {
		return cartMapper.countLines(memberId);
	}

	/** 줄 상태와 둘 수 있는 최대 수량 */
	private static void decide(CartLine l) {
		if (!l.isProductOnSale()) {
			l.setStatus(Status.ENDED);
		} else if (!l.isOptionActive() || l.getStockQty() <= 0) {
			l.setStatus(Status.SOLD_OUT);
		} else if (l.getQuantity() > l.getStockQty()) {
			l.setStatus(Status.OVER_STOCK);
		} else {
			l.setStatus(Status.ON_SALE);
		}
		l.setMaxQty(l.getStatus() == Status.ON_SALE || l.getStatus() == Status.OVER_STOCK ? Math.min(MAX_QTY, l.getStockQty()) : 0);
	}

	/** 담거나 바꿀 수 있는 옵션인지 확인하고 지금 값을 돌려줌 */
	private CartLine buyableOption(String productCode, int optionNo) {
		CartLine o = cartMapper.findOption(productCode, optionNo, LocalDateTime.now(clock));
		if (o == null || !o.isProductOnSale()) {
			throw new CartException("판매하지 않는 상품입니다.");
		}
		if (!o.isOptionActive() || o.getStockQty() <= 0) {
			throw new CartException(label(o) + "은(는) 품절입니다.");
		}
		return o;
	}

	private static String label(CartLine o) {
		return o.getBrandColorName() + " / " + o.getSizeLabel();
	}

	private static void checkQty(int quantity) {
		if (quantity < 1 || quantity > MAX_QTY) {
			throw new CartException("수량은 1개부터 " + MAX_QTY + "개까지 고를 수 있습니다.");
		}
	}

	/** 담은 뒤 수량이 한도(10개와 재고 중 작은 수) 안인지: 넘으면 예외 → 트랜잭션 롤백으로 담기 전으로 */
	private void checkTotal(String memberId, CartLine o, int added) {
		int total = cartMapper.findQuantity(memberId, o.getProductCode(), o.getOptionNo());
		int max = Math.min(MAX_QTY, o.getStockQty());
		if (total > max) {
			int before = total - added;
			if (before <= 0) {
				throw new CartException(label(o) + "은(는) 최대 " + max + "개까지 담을 수 있습니다.");
			}
			throw new CartException(label(o) + "은(는) 장바구니에 " + before + "개가 있어 "
					+ (max > before ? (max - before) + "개까지 더 담을 수 있습니다." : "더 담을 수 없습니다(최대 " + max + "개)."));
		}
	}

	// ---------------------------------------------------------------- 담기 · 고치기 · 지우기

	/** 상품 상세에서 고른 옵션들을 한 번에 담음 (하나라도 안 되면 하나도 담지 않음) */
	@Transactional
	public void add(String memberId, List<CartAddLine> lines) {
		if (lines == null || lines.isEmpty()) {
			throw new CartException("담을 옵션을 골라 주세요.");
		}
		for (CartAddLine a : lines) {
			checkQty(a.quantity());
			CartLine o = buyableOption(a.productCode(), a.optionNo());
			cartMapper.upsertLine(memberId, o.getProductCode(), o.getOptionNo(), a.quantity());
			checkTotal(memberId, o, a.quantity());
		}
		if (cartMapper.countLines(memberId) > MAX_LINES) {
			throw new CartException("장바구니에는 최대 " + MAX_LINES + "개까지 담을 수 있습니다. 담아 둔 상품을 정리해 주세요.");
		}
	}

	/** 로그인할 때 비회원 장바구니를 합침: 살 수 없는 줄은 건너뛰고, 같은 옵션은 더하되 한도(10개와 재고 중 작은 수)까지만 */
	@Transactional
	public void merge(String memberId, List<CartAddLine> saved) {
		List<CartAddLine> lines = saved == null ? List.of() : saved;
		int count = cartMapper.countLines(memberId);
		// 최근 담은 줄이 위에 오도록 오래된 것부터
		for (int i = Math.min(lines.size(), MAX_LINES) - 1; i >= 0; i--) {
			CartAddLine a = lines.get(i);
			CartLine o = a.quantity() < 1 ? null : cartMapper.findOption(a.productCode(), a.optionNo(), LocalDateTime.now(clock));
			if (o == null || !o.isProductOnSale() || !o.isOptionActive() || o.getStockQty() <= 0) {
				continue;
			}
			Integer had = cartMapper.findQuantity(memberId, o.getProductCode(), o.getOptionNo());
			if (had == null && count >= MAX_LINES) {
				continue;
			}
			int add = Math.min(Math.min(a.quantity(), MAX_QTY), Math.min(MAX_QTY, o.getStockQty()) - (had == null ? 0 : had));
			if (add > 0) {
				cartMapper.upsertLine(memberId, o.getProductCode(), o.getOptionNo(), add);
				count += had == null ? 1 : 0;
			}
		}
	}

	/** 수량 바꾸기 (주문할 수 있는 줄만) */
	@Transactional
	public void changeQuantity(String memberId, String productCode, int optionNo, int quantity) {
		checkQty(quantity);
		requireLine(memberId, productCode, optionNo);
		CartLine o = buyableOption(productCode, optionNo);
		if (quantity > o.getStockQty()) {
			throw new CartException(label(o) + "은(는) 재고가 " + o.getStockQty() + "개 남았습니다.");
		}
		cartMapper.updateQuantity(memberId, productCode, optionNo, quantity);
	}

	/**
	 * 옵션(컬러·사이즈) 바꾸기: 같은 상품의 다른 옵션으로, 수량은 그대로. 바꿀 옵션이 이미 담겨 있으면 한 줄로 합침.
	 */
	@Transactional
	public void changeOption(String memberId, String productCode, int optionNo, int newOptionNo) {
		int qty = requireLine(memberId, productCode, optionNo);
		if (newOptionNo == optionNo) {
			return;
		}
		CartLine o = buyableOption(productCode, newOptionNo);
		cartMapper.deleteLine(memberId, productCode, optionNo);
		cartMapper.upsertLine(memberId, productCode, newOptionNo, qty);
		checkTotal(memberId, o, qty);
	}

	/** 지우기: 고른 줄들 (없는 줄은 무시) */
	@Transactional
	public void remove(String memberId, Collection<String> keys) {
		for (String key : keys) {
			int dash = key.lastIndexOf('-');
			if (dash < 1) {
				continue;
			}
			try {
				cartMapper.deleteLine(memberId, key.substring(0, dash), Integer.parseInt(key.substring(dash + 1)));
			} catch (NumberFormatException ignored) {
				// 틀린 키는 무시
			}
		}
	}

	/** 장바구니에 있는 줄의 수량 (없으면 예외) */
	private int requireLine(String memberId, String productCode, int optionNo) {
		Integer qty = cartMapper.findQuantity(memberId, productCode, optionNo);
		if (qty == null) {
			throw new CartLineNotFoundException();
		}
		return qty;
	}

	/** 장바구니에 없는 줄을 고치려 함 (다른 창에서 지운 경우 등) */
	public static class CartLineNotFoundException extends CartException {
		public CartLineNotFoundException() {
			super("장바구니에 없는 상품입니다. 화면을 새로 고쳐 주세요.");
		}
	}
}
