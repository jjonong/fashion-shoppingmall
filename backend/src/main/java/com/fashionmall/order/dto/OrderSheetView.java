package com.fashionmall.order.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 주문서 화면: 주문자 · 배송지 목록 · 브랜드별 상품 · 고를 수 있는 쿠폰 · 포인트 · 약관 · 결제위젯 키 + 처음 금액.
 *
 * @param orderer      주문자 (비회원 주문서면 null: 화면에서 휴대폰 인증)
 * @param maxAddresses 회원이 저장할 수 있는 배송지 수 (이미 다 찼으면 새 배송지를 저장하지 못함)
 */
public record OrderSheetView(String sheetKey, Orderer orderer, List<Address> addresses, int maxAddresses, List<Group> groups,
		List<CouponOption> cartCoupons, List<CouponOption> shippingCoupons, int pointBalance, String gradeName, BigDecimal pointRate,
		List<TermsItem> terms, Toss toss, OrderCalcView calc, boolean guest) {

	/** @param phone 가린 휴대폰 번호 (010-****-5678) */
	public record Orderer(String name, String phone, String email) {
	}

	public record Address(int addressNo, String addressName, String recipientName, String phone, String zipcode, String address1,
			String address2, boolean isDefault, String deliveryRequest) {
	}

	public record Group(String brandId, String brandNameEn, String brandNameKo, List<Line> lines) {
	}

	/** @param productCoupons 이 줄에 쓸 수 있는 상품 쿠폰 */
	public record Line(String key, String productCode, String productName, String brandColorName, String sizeLabel, int quantity,
			long unitPrice, long amount, long listAmount, String imageUrl, List<CouponOption> productCoupons) {
	}

	/**
	 * 고를 수 있는 쿠폰 한 장.
	 *
	 * @param expectDiscount 이 쿠폰만 쓸 때 예상 할인 (0이면 지금 조건으로는 못 씀: reason)
	 */
	public record CouponOption(int memberCouponNo, String couponName, String discountText, long minOrderAmount, LocalDateTime expiresAt,
			long expectDiscount, String reason) {
	}

	public record TermsItem(String termsType, int version, String termsName, boolean required, String content) {
	}

	/** 결제위젯: 클라이언트 키(공개 값), 구매자 키 */
	public record Toss(String clientKey, String customerKey) {
	}
}
