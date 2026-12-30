package com.fashionmall.admin.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.fashionmall.benefit.domain.Coupon;

/** 운영자 쿠폰 관리 화면 값 */
public final class AdminCouponView {

	private AdminCouponView() {
	}

	/** @param state ISSUING / SCHEDULED(시작 전) / PAUSED / SOLD_OUT / ENDED */
	public record Row(String couponCode, String couponName, String brandNameEn, String couponType, String discountType, int discountValue,
			Long maxDiscountAmount, String issueType, String autoIssueType, String gradeCode, Integer issueLimitCount, int issuedCount, int usedCount,
			LocalDateTime issueStartAt, LocalDateTime issueEndAt, String state) {
	}

	public record Page(List<Row> coupons, int total, int page, int pages) {
	}

	/** 지금 사용 가능·사용·만료·회수 장 수와 주문에 쓴 할인(돌려준 쿠폰 제외) */
	public record Stats(int activeCount, int usedCount, int expiredCount, int revokedCount, long discountAmount, long brandBurdenAmount) {
	}

	public record Target(String categoryCode, String productCode, String name, boolean excluded) {
	}

	/** @param locked 한 장이라도 발급해서 할인·조건을 변경할 수 없음 */
	public record Detail(Coupon coupon, String brandNameEn, String state, boolean locked, Stats stats, List<Target> targets) {
	}

	public record Named(String code, String name) {
	}

	public record Refs(List<Named> brands, List<Named> categories, List<Named> grades) {
	}

	/** 한 회원이 받은 이 쿠폰 한 장 */
	public record Held(int memberCouponNo, String status, LocalDateTime createdAt, LocalDateTime expiresAt, LocalDateTime usedAt,
			LocalDateTime revokedAt) {
	}

	public record HeldBy(String memberId, List<Held> coupons) {
	}

	public record Failed(String memberId, String reason) {
	}

	public record Given(int count, List<Failed> failed, String message) {
	}

	public record TargetInput(String categoryCode, String productCode, Boolean excluded) {
	}

	public record CouponInput(String couponName, String brandId, String couponType, String discountType, Integer discountValue,
			Long maxDiscountAmount, Long minOrderAmount, String burdenType, BigDecimal brandBurdenRate, String issueType, String autoIssueType,
			String gradeCode, String promoCode, Integer issueLimitCount, Integer perMemberLimit, LocalDateTime issueStartAt, LocalDateTime issueEndAt,
			Integer validDays, LocalDateTime validEndAt, List<TargetInput> targets) {
	}
}
