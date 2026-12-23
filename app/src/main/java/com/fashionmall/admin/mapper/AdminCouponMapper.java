package com.fashionmall.admin.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.fashionmall.admin.dto.AdminCouponView;
import com.fashionmall.benefit.domain.Coupon;
import com.fashionmall.benefit.domain.CouponTarget;

/** 운영자 쿠폰 관리 (resources/mapper/admin/AdminCouponMapper.xml) */
@Mapper
public interface AdminCouponMapper {

	int count(@Param("state") String state, @Param("issueType") String issueType, @Param("q") String q, @Param("now") LocalDateTime now);

	List<AdminCouponView.Row> find(@Param("state") String state, @Param("issueType") String issueType, @Param("q") String q,
			@Param("now") LocalDateTime now, @Param("limit") int limit, @Param("offset") int offset);

	Coupon findCoupon(String couponCode);

	Coupon lockCoupon(String couponCode);

	String findState(@Param("code") String couponCode, @Param("now") LocalDateTime now);

	AdminCouponView.Stats findStats(String couponCode);

	List<AdminCouponView.Target> findTargets(String couponCode);

	/** 퇴점하지 않은 브랜드 */
	List<AdminCouponView.Named> findBrands();

	List<AdminCouponView.Named> findCategories();

	List<AdminCouponView.Named> findGrades();

	String findBrandName(String brandId);

	/** 상품의 브랜드 (없는 상품이면 null) */
	String findProductBrand(String productCode);

	String findMaxCode(String prefix);

	void insert(Coupon coupon);

	void update(Coupon coupon);

	void updateStatus(@Param("code") String couponCode, @Param("status") String status, @Param("actor") String actor);

	void deleteTargets(String couponCode);

	void insertTarget(CouponTarget target);

	List<AdminCouponView.Held> findHeld(@Param("memberId") String memberId, @Param("code") String couponCode);

	/** 사용 가능 → 회수 (바뀐 행 수) */
	int revoke(@Param("memberId") String memberId, @Param("no") int memberCouponNo, @Param("code") String couponCode, @Param("now") LocalDateTime now,
			@Param("actor") String actor);
}
