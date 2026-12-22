package com.fashionmall.benefit.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.benefit.domain.MemberPointHistory;
import com.fashionmall.benefit.dto.LikedBrand;
import com.fashionmall.benefit.dto.LikedProduct;
import com.fashionmall.benefit.dto.MyCoupon;
import com.fashionmall.benefit.dto.RestockAlertRow;
import com.fashionmall.benefit.mapper.BenefitMapper;
import com.fashionmall.common.photo.DemoPhotos;
import com.fashionmall.order.dto.MyOrderView;
import com.fashionmall.order.service.MyOrderService;

/** 마이페이지 찜한 상품 · 찜한 브랜드 · 재입고 알림 · 쿠폰 · 포인트 */
@Service
public class BenefitService {

	public static final int POINT_PAGE_SIZE = 20;
	public static final int EXPIRING_DAYS = 30;
	static final Map<String, String> POINT_CHANGE_NAMES = Map.of("EARN_ORDER", "구매 적립", "EARN_REVIEW", "리뷰 적립", "EARN_EVENT", "이벤트 적립",
			"USE", "주문 사용", "USE_CANCEL", "사용 취소", "EARN_CANCEL", "적립 회수", "EXPIRE", "소멸", "ADMIN", "운영자 조정");

	/** 재입고 알림: 사진 주소를 더함 */
	public record Alert(RestockAlertRow row, String imageUrl) {
	}

	/** 내 쿠폰: state USABLE / USED / EXPIRED / REVOKED */
	public record Coupon(int memberCouponNo, String couponName, String couponType, String discountText, long minOrderAmount,
			String brandNameEn, LocalDateTime issuedAt, LocalDateTime expiresAt, LocalDateTime usedAt, String orderNo, String state) {
	}

	public record PointRow(int historyNo, String changeType, String changeName, int changePoint, int afterBalance, Integer remainingPoint,
			LocalDateTime expiresAt, String orderNo, String reason, LocalDateTime createdAt) {
	}

	public record PointPage(int balance, int expiringSoon, int expiringDays, List<PointRow> rows, int page, int totalPages) {
	}

	public record View(MyOrderView.Summary summary, List<LikedProduct> likes, List<LikedBrand> brands, List<Alert> alerts,
			List<Coupon> coupons, List<CouponIssueService.Offer> offers, PointPage points) {
	}

	private final BenefitMapper mapper;
	private final CouponIssueService couponService;
	private final MyOrderService myOrderService;
	private final DemoPhotos photos;
	private final Clock clock;

	public BenefitService(BenefitMapper mapper, CouponIssueService couponService, MyOrderService myOrderService, DemoPhotos photos,
			Clock clock) {
		this.mapper = mapper;
		this.couponService = couponService;
		this.myOrderService = myOrderService;
		this.photos = photos;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public View view(String memberId) {
		LocalDateTime now = LocalDateTime.now(clock);
		MyOrderView.Summary summary = myOrderService.summary(memberId);
		List<LikedProduct> likes = mapper.findLikedProducts(memberId, now);
		for (LikedProduct p : likes) {
			p.setImageUrl(photos.product(p.getProductCode(), 0, 600, 800));
			if (p.getBgColor() == null) {
				p.setBgColor("#eeeeee");
			}
		}
		List<Alert> alerts = mapper.findRestockAlerts(memberId, now).stream()
				.map(r -> new Alert(r, photos.product(r.productCode(), 0, 180, 240))).toList();
		List<Coupon> coupons = mapper.findMyCoupons(memberId, now).stream().map(c -> coupon(c, now)).toList();
		return new View(summary, likes, mapper.findLikedBrands(memberId, now), alerts, coupons,
				couponService.offers(memberId, c -> true), points(memberId, 1, summary.pointBalance()));
	}

	@Transactional(readOnly = true)
	public PointPage points(String memberId, int page) {
		return points(memberId, page, myOrderService.summary(memberId).pointBalance());
	}

	private PointPage points(String memberId, int page, int balance) {
		LocalDateTime now = LocalDateTime.now(clock);
		int total = mapper.countPointHistory(memberId);
		int pages = Math.max(1, (total + POINT_PAGE_SIZE - 1) / POINT_PAGE_SIZE);
		int p = Math.min(Math.max(page, 1), pages);
		List<PointRow> rows = mapper.findPointHistory(memberId, POINT_PAGE_SIZE, (p - 1) * POINT_PAGE_SIZE).stream().map(BenefitService::row)
				.toList();
		return new PointPage(balance, mapper.sumExpiring(memberId, now, now.plusDays(EXPIRING_DAYS)), EXPIRING_DAYS, rows, p, pages);
	}

	private static PointRow row(MemberPointHistory h) {
		return new PointRow(h.getHistoryNo(), h.getChangeType(), POINT_CHANGE_NAMES.getOrDefault(h.getChangeType(), h.getChangeType()),
				h.getChangePoint(), h.getAfterPointBalance(), h.getRemainingPoint(), h.getExpiresAt(), h.getOrderNo(), h.getReason(),
				h.getCreatedAt());
	}

	private static Coupon coupon(MyCoupon c, LocalDateTime now) {
		String state = switch (c.status()) {
		case "USED" -> "USED";
		case "REVOKED" -> "REVOKED";
		default -> c.expiresAt().isAfter(now) ? "USABLE" : "EXPIRED";
		};
		return new Coupon(c.memberCouponNo(), c.couponName(), c.couponType(),
				CouponIssueService.discountText(c.discountType(), c.discountValue(), c.maxDiscountAmount()), c.minOrderAmount(), c.brandNameEn(),
				c.issuedAt(), c.expiresAt(), c.usedAt(), "USED".equals(state) ? c.orderNo() : null, state);
	}
}
