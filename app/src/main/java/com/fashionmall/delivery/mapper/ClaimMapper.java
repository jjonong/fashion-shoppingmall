package com.fashionmall.delivery.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.fashionmall.delivery.domain.DeliveryCarrier;
import com.fashionmall.delivery.domain.DeliveryClaim;
import com.fashionmall.delivery.domain.DeliveryClaimItem;
import com.fashionmall.delivery.domain.DeliveryClaimPickup;
import com.fashionmall.delivery.dto.ClaimRows;
import com.fashionmall.member.domain.MemberRefundAccount;

/** 반품·교환 신청 (resources/mapper/delivery/ClaimMapper.xml) */
@Mapper
public interface ClaimMapper {

	/** 결제 취소한 수량 (반품 환불은 빼고: 반품은 신청 수량으로 셈) */
	int cancelledQty(@Param("orderNo") String orderNo, @Param("itemNo") int itemNo);

	/** 진행 중이거나 완료된 반품·교환 신청 수량 (거부·철회 제외) */
	int claimedQty(@Param("orderNo") String orderNo, @Param("itemNo") int itemNo);

	/** 배송 완료 시각 (일반 출고, 없으면 null) */
	LocalDateTime deliveredAt(@Param("orderNo") String orderNo, @Param("itemNo") int itemNo);

	/** 교환할 수 있는 옵션: 같은 상품의 다른 판매 중 옵션, 추가 금액이 같은 것만 (재고 0도 품절로 보여 줌) */
	List<ClaimRows.OptionRow> findExchangeOptions(@Param("productCode") String productCode, @Param("optionNo") int optionNo,
			@Param("extraPrice") long extraPrice);

	MemberRefundAccount findRefundAccount(String memberId);

	/** 회원 환불 계좌 저장 (있으면 바꿈) */
	void saveRefundAccount(MemberRefundAccount account);

	List<DeliveryCarrier> findCarriers();

	int nextClaimNo(String orderNo);

	void insertClaim(DeliveryClaim claim);

	void insertPickup(DeliveryClaimPickup pickup);

	void insertItem(DeliveryClaimItem item);

	/** 처리 이력 1행 (이력 번호 = 신청별 MAX + 1, 신청 행을 잠근 트랜잭션 안에서) */
	void insertHistory(@Param("orderNo") String orderNo, @Param("claimNo") int claimNo, @Param("prevStatus") String prevStatus,
			@Param("status") String status, @Param("actorType") String actorType, @Param("reason") String reason,
			@Param("actor") String actor);

	DeliveryClaim lockClaim(@Param("orderNo") String orderNo, @Param("claimNo") int claimNo);

	DeliveryClaimPickup findPickup(@Param("orderNo") String orderNo, @Param("claimNo") int claimNo);

	List<DeliveryClaimItem> findClaimItems(@Param("orderNo") String orderNo, @Param("claimNo") int claimNo);

	/** 신청 상태에서 끝냄 (철회) → 바뀐 행 수 */
	int close(@Param("orderNo") String orderNo, @Param("claimNo") int claimNo, @Param("status") String status,
			@Param("now") LocalDateTime now, @Param("actor") String actor);

	void updateInvoice(@Param("orderNo") String orderNo, @Param("claimNo") int claimNo, @Param("carrierCode") String carrierCode,
			@Param("invoiceNo") String invoiceNo, @Param("actor") String actor);

	/** 배송비 결제 없이 시간이 지난 교환 신청 */
	List<DeliveryClaim> findFeeUnpaidBefore(LocalDateTime before);

	List<ClaimRows.ClaimRow> findClaims(String memberId);

	List<ClaimRows.LineRow> findLines(String memberId);

	List<ClaimRows.StepRow> findSteps(String memberId);

	List<ClaimRows.CancelRow> findCancelRequests(String memberId);

	List<ClaimRows.CancelLineRow> findCancelLines(String memberId);
}
