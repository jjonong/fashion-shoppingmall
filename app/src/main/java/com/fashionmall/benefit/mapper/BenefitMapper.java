package com.fashionmall.benefit.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.fashionmall.benefit.domain.MemberPointHistory;
import com.fashionmall.benefit.dto.CodeCount;
import com.fashionmall.benefit.dto.IssuableCoupon;
import com.fashionmall.benefit.dto.LikedBrand;
import com.fashionmall.benefit.dto.LikedProduct;
import com.fashionmall.benefit.dto.MyCoupon;
import com.fashionmall.benefit.dto.RestockAlertRow;
import com.fashionmall.product.domain.ProductRestockAlert;
import com.fashionmall.product.dto.OptionCell;

/** 마이페이지 찜 · 재입고 알림 · 쿠폰 · 포인트 (resources/mapper/benefit/BenefitMapper.xml) */
@Mapper
public interface BenefitMapper {

	List<LikedProduct> findLikedProducts(@Param("memberId") String memberId, @Param("now") LocalDateTime now);

	List<LikedBrand> findLikedBrands(@Param("memberId") String memberId, @Param("now") LocalDateTime now);

	// ---------------------------------------------------------------- 재입고 알림

	List<RestockAlertRow> findRestockAlerts(@Param("memberId") String memberId, @Param("now") LocalDateTime now);

	OptionCell findOptionStock(@Param("productCode") String productCode, @Param("optionNo") int optionNo);

	ProductRestockAlert findRestockAlert(@Param("memberId") String memberId, @Param("productCode") String productCode,
			@Param("optionNo") int optionNo);

	void insertRestockAlert(@Param("memberId") String memberId, @Param("productCode") String productCode, @Param("optionNo") int optionNo);

	int reopenRestockAlert(@Param("memberId") String memberId, @Param("productCode") String productCode, @Param("optionNo") int optionNo,
			@Param("now") LocalDateTime now);

	int deleteRestockAlert(@Param("memberId") String memberId, @Param("productCode") String productCode, @Param("optionNo") int optionNo);

	List<Integer> findAlertedOptions(@Param("memberId") String memberId, @Param("productCode") String productCode);

	int markRestocked(LocalDateTime now);

	int deleteOldNotified(LocalDateTime before);

	// ---------------------------------------------------------------- 쿠폰

	List<MyCoupon> findMyCoupons(@Param("memberId") String memberId, @Param("now") LocalDateTime now);

	List<IssuableCoupon> findDownloadable(LocalDateTime now);

	IssuableCoupon findIssuable(String couponCode);

	IssuableCoupon findByPromoCode(String promoCode);

	List<CodeCount> findIssuedCounts(String memberId);

	// ---------------------------------------------------------------- 포인트

	int countPointHistory(String memberId);

	List<MemberPointHistory> findPointHistory(@Param("memberId") String memberId, @Param("size") int size, @Param("offset") int offset);

	int sumExpiring(@Param("memberId") String memberId, @Param("now") LocalDateTime now, @Param("until") LocalDateTime until);
}
