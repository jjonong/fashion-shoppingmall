package com.fashionmall.benefit.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;

import com.fashionmall.benefit.domain.Coupon;
import com.fashionmall.benefit.domain.CouponTarget;
import com.fashionmall.benefit.repository.CouponRepository;
import com.fashionmall.product.domain.Product;

/** 쿠폰: 상품 상세에 보여 줄 쿠폰 고르기 */
@Service
public class CouponService {

	private final CouponRepository couponRepository;

	public CouponService(CouponRepository couponRepository) {
		this.couponRepository = couponRepository;
	}

	/**
	 * 이 상품에 쓸 수 있는 상품 쿠폰: 발급 중 + 상품 쿠폰 + (브랜드 쿠폰이면 같은 브랜드) + 적용 대상.
	 * 적용 대상: 제외 대상에 걸리면 안 됨(제외 우선), 포함 대상이 있으면 그중 하나에 걸려야 함, 없으면 전체.
	 * 카테고리 대상은 하위 카테고리 포함이라 상품 카테고리의 경로(최상위 → 말단) 중 하나와 같으면 걸림.
	 */
	public List<Coupon> productCoupons(Product p, List<String> categoryPath, LocalDateTime now) {
		return couponRepository.findIssuing(now).stream()
				.filter(c -> "PRODUCT".equals(c.getCouponType()))
				.filter(c -> c.getBrandId() == null || c.getBrandId().equals(p.getBrandId()))
				.filter(c -> {
					List<CouponTarget> targets = couponRepository.findTargets(c.getCouponCode());
					boolean excluded = targets.stream().anyMatch(t -> "Y".equals(t.getIsExcluded()) && hit(t, p, categoryPath));
					List<CouponTarget> includes = targets.stream().filter(t -> !"Y".equals(t.getIsExcluded())).toList();
					return !excluded && (includes.isEmpty() || includes.stream().anyMatch(t -> hit(t, p, categoryPath)));
				}).toList();
	}

	/** 내려받는 장바구니 쿠폰(주문서에서 적용) */
	public List<Coupon> downloadableCartCoupons(LocalDateTime now) {
		return couponRepository.findIssuing(now).stream()
				.filter(c -> "CART".equals(c.getCouponType()) && "DOWNLOAD".equals(c.getIssueType())).toList();
	}

	private static boolean hit(CouponTarget t, Product p, List<String> categoryPath) {
		return (t.getCategoryCode() != null && categoryPath.contains(t.getCategoryCode()))
				|| (t.getProductCode() != null && t.getProductCode().equals(p.getProductCode()));
	}
}
