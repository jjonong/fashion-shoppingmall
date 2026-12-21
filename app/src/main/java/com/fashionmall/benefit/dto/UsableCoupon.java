package com.fashionmall.benefit.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.fashionmall.benefit.domain.CouponTarget;

/**
 * 회원이 가진 쿠폰 한 장 + 쿠폰 정의 + 적용 대상 (주문서에서 고를 수 있는 쿠폰).
 * 매퍼가 회원 쿠폰·쿠폰·쿠폰 적용 대상을 이어서 채운다.
 */
public class UsableCoupon {

	public static final String PRODUCT = "PRODUCT";
	public static final String CART = "CART";
	public static final String SHIPPING = "SHIPPING";

	private int memberCouponNo;
	private String couponCode;
	private String couponName;
	private String couponType; // PRODUCT/CART/SHIPPING
	private String discountType; // RATE/AMOUNT
	private int discountValue;
	private Long maxDiscountAmount;
	private long minOrderAmount;
	private String brandId; // 브랜드 쿠폰이면 그 브랜드
	private BigDecimal brandBurdenRate;
	private LocalDateTime expiresAt;
	private List<CouponTarget> targets = new ArrayList<>();

	/**
	 * 이 상품에 쓸 수 있는지: 브랜드 쿠폰이면 같은 브랜드, 적용 대상이 있으면 상품 또는 카테고리(하위 포함)가 맞아야 함. 제외 대상이 우선.
	 *
	 * @param categoryPath 상품 카테고리와 그 상위 카테고리 코드들
	 */
	public boolean appliesTo(String productBrandId, String productCode, List<String> categoryPath) {
		if (brandId != null && !brandId.equals(productBrandId)) {
			return false;
		}
		boolean hasInclude = false;
		boolean included = false;
		for (CouponTarget t : targets) {
			boolean match = productCode.equals(t.getProductCode())
					|| (t.getCategoryCode() != null && categoryPath.contains(t.getCategoryCode()));
			if ("Y".equals(t.getIsExcluded())) {
				if (match) {
					return false;
				}
			} else {
				hasInclude = true;
				included |= match;
			}
		}
		return !hasInclude || included;
	}

	/** 할인 금액: 정률은 원 미만 버림 + 최대 할인 금액, 정액은 할인 값. 대상 금액을 넘지 않음 */
	public long discountOf(long base) {
		if (base <= 0) {
			return 0;
		}
		long d;
		if ("RATE".equals(discountType)) {
			d = base * discountValue / 100;
			if (maxDiscountAmount != null) {
				d = Math.min(d, maxDiscountAmount);
			}
		} else {
			d = discountValue;
		}
		return Math.min(d, base);
	}

	/** 화면 표시: "10%(최대 10,000원)" / "5,000원" */
	public String getDiscountText() {
		if ("RATE".equals(discountType)) {
			return discountValue + "%" + (maxDiscountAmount == null ? "" : String.format("(최대 %,d원)", maxDiscountAmount));
		}
		return String.format("%,d원", discountValue);
	}

	public int getMemberCouponNo() { return memberCouponNo; }
	public void setMemberCouponNo(int memberCouponNo) { this.memberCouponNo = memberCouponNo; }
	public String getCouponCode() { return couponCode; }
	public void setCouponCode(String couponCode) { this.couponCode = couponCode; }
	public String getCouponName() { return couponName; }
	public void setCouponName(String couponName) { this.couponName = couponName; }
	public String getCouponType() { return couponType; }
	public void setCouponType(String couponType) { this.couponType = couponType; }
	public String getDiscountType() { return discountType; }
	public void setDiscountType(String discountType) { this.discountType = discountType; }
	public int getDiscountValue() { return discountValue; }
	public void setDiscountValue(int discountValue) { this.discountValue = discountValue; }
	public Long getMaxDiscountAmount() { return maxDiscountAmount; }
	public void setMaxDiscountAmount(Long maxDiscountAmount) { this.maxDiscountAmount = maxDiscountAmount; }
	public long getMinOrderAmount() { return minOrderAmount; }
	public void setMinOrderAmount(long minOrderAmount) { this.minOrderAmount = minOrderAmount; }
	public String getBrandId() { return brandId; }
	public void setBrandId(String brandId) { this.brandId = brandId; }
	public BigDecimal getBrandBurdenRate() { return brandBurdenRate; }
	public void setBrandBurdenRate(BigDecimal brandBurdenRate) { this.brandBurdenRate = brandBurdenRate; }
	public LocalDateTime getExpiresAt() { return expiresAt; }
	public void setExpiresAt(LocalDateTime expiresAt) { this.expiresAt = expiresAt; }
	public List<CouponTarget> getTargets() { return targets; }
	public void setTargets(List<CouponTarget> targets) { this.targets = targets; }
}
