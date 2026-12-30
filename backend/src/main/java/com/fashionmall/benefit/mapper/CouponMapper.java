package com.fashionmall.benefit.mapper;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.fashionmall.benefit.domain.Coupon;
import com.fashionmall.benefit.domain.MemberCoupon;
import com.fashionmall.benefit.domain.OrderCoupon;
import com.fashionmall.benefit.domain.OrderItemCoupon;
import com.fashionmall.benefit.dto.UsableCoupon;

/** 쿠폰 발급·사용·복원 (resources/mapper/benefit/CouponMapper.xml) */
@Mapper
public interface CouponMapper {

	/** 지금 쓸 수 있는 회원 쿠폰(사용 가능 + 만료 전), 만료 빠른 순 */
	List<UsableCoupon> findUsable(@Param("memberId") String memberId, @Param("now") LocalDateTime now);

	/** 주문에 쓸 회원 쿠폰들을 잠그고 읽음 (사용 가능 + 만료 전인 것만 돌려줌) */
	List<UsableCoupon> lockUsable(@Param("memberId") String memberId, @Param("nos") Collection<Integer> memberCouponNos,
			@Param("now") LocalDateTime now);

	/** 사용 처리 (사용 가능일 때만, 바뀐 행 수) */
	int markUsed(@Param("memberId") String memberId, @Param("no") int memberCouponNo, @Param("now") LocalDateTime now);

	/** 돌려주기: 사용 → 사용 가능 (기한이 남았을 때만, 바뀐 행 수) */
	int restore(@Param("memberId") String memberId, @Param("no") int memberCouponNo, @Param("now") LocalDateTime now,
			@Param("actor") String actor);

	// ---- 자동 발급 (가입 등)

	/** 지금 발급 중인 자동 발급 쿠폰 */
	List<Coupon> findAutoIssue(@Param("autoIssueType") String autoIssueType, @Param("now") LocalDateTime now);

	/** 발급 수 +1 (선착순이면 남았을 때만, 바뀐 행 수). 발급 수만 바꾸므로 수정일시·수정자는 그대로 */
	int increaseIssued(String couponCode);

	/** 쓸 수 있는 회원 쿠폰 수 (사용 가능 + 만료 전) */
	int countActive(@Param("memberId") String memberId, @Param("now") LocalDateTime now);

	int countIssuedTo(@Param("memberId") String memberId, @Param("couponCode") String couponCode);

	/** since부터 받은 장 수 (null이면 전체) */
	int countIssuedSince(@Param("memberId") String memberId, @Param("couponCode") String couponCode, @Param("since") LocalDateTime since);

	/** 생일(월-일)이 이 중 하나이고 since부터 생일 쿠폰을 받지 않은 이용 중인 회원 */
	List<String> findBirthdayMembers(@Param("days") Collection<String> monthDays, @Param("since") LocalDateTime since);

	/** 기한이 지난 사용 가능 쿠폰을 만료로 (바뀐 장 수) */
	int expireOverdue(@Param("now") LocalDateTime now, @Param("limit") int limit);

	int nextMemberCouponNo(String memberId);

	void insertMemberCoupon(MemberCoupon coupon);

	// ---- 주문 쿠폰 사용

	void insertOrderCoupon(OrderCoupon use);

	void insertOrderItemCoupons(List<OrderItemCoupon> rows);

	List<OrderCoupon> findOrderCoupons(String orderNo);

	void markOrderCouponRestored(@Param("orderNo") String orderNo, @Param("useNo") int useNo, @Param("now") LocalDateTime now,
			@Param("actor") String actor);
}
