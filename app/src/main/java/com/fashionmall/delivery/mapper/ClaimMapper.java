package com.fashionmall.delivery.mapper;

import java.time.LocalDateTime;
import java.util.Collection;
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

	/** 진행 중인 반품 신청의 비회원 환불 계좌 */
	int updateRefundAccount(@Param("orderNo") String orderNo, @Param("claimNo") int claimNo, @Param("account") MemberRefundAccount account,
			@Param("actor") String actor);

	List<DeliveryCarrier> findCarriers();

	int nextClaimNo(String orderNo);

	void insertClaim(DeliveryClaim claim);

	void insertPickup(DeliveryClaimPickup pickup);

	void insertItem(DeliveryClaimItem item);

	/** 처리 이력 1행 (이력 번호 = 신청별 MAX + 1, 신청 행을 잠근 트랜잭션 안에서) */
	void insertHistory(@Param("orderNo") String orderNo, @Param("claimNo") int claimNo, @Param("prevStatus") String prevStatus,
			@Param("status") String status, @Param("actorType") String actorType, @Param("reason") String reason,
			@Param("actor") String actor);

	DeliveryClaim findClaim(@Param("orderNo") String orderNo, @Param("claimNo") int claimNo);

	DeliveryClaim lockClaim(@Param("orderNo") String orderNo, @Param("claimNo") int claimNo);

	DeliveryClaimPickup findPickup(@Param("orderNo") String orderNo, @Param("claimNo") int claimNo);

	List<DeliveryClaimItem> findClaimItems(@Param("orderNo") String orderNo, @Param("claimNo") int claimNo);

	/** 신청 상태에서 끝냄 (철회) → 바뀐 행 수 */
	int close(@Param("orderNo") String orderNo, @Param("claimNo") int claimNo, @Param("status") String status,
			@Param("now") LocalDateTime now, @Param("actor") String actor);

	void updateInvoice(@Param("orderNo") String orderNo, @Param("claimNo") int claimNo, @Param("carrierCode") String carrierCode,
			@Param("invoiceNo") String invoiceNo, @Param("actor") String actor);

	// ---------------------------------------------------------------- 브랜드 관리자 센터

	int countForPartner(@Param("brandIds") Collection<String> brandIds, @Param("orderNo") String orderNo, @Param("type") String type, @Param("status") String status);

	/**
	 * 맡은 브랜드의 신청 (최신 순).
	 *
	 * @param status TODO(브랜드가 할 일: 신청·검수·재배송 송장 전, 배송비 결제 전 교환은 빼고) / CLOSED(완료·거부·철회) / 상태 코드 / null(전체)
	 */
	List<ClaimRows.PartnerRow> findForPartner(@Param("brandIds") Collection<String> brandIds, @Param("orderNo") String orderNo, @Param("type") String type,
			@Param("status") String status, @Param("offset") int offset, @Param("limit") int limit);

	List<ClaimRows.PartnerLineRow> findPartnerLines(@Param("orderNos") Collection<String> orderNos,
			@Param("brandIds") Collection<String> brandIds);

	List<ClaimRows.StepRow> findPartnerSteps(@Param("orderNos") Collection<String> orderNos, @Param("brandIds") Collection<String> brandIds);

	ClaimRows.PickupRow findPickupContact(@Param("orderNo") String orderNo, @Param("claimNo") int claimNo);

	/** 상태 바꾸기 (지금 상태가 {@code from}일 때만) + 그 상태의 시각: 회수중 승인일시, 회수 완료일시, 완료·거부 종료일시 → 바뀐 행 수 */
	int updateStatus(@Param("orderNo") String orderNo, @Param("claimNo") int claimNo, @Param("from") String from, @Param("to") String to,
			@Param("rejectReason") String rejectReason, @Param("now") LocalDateTime now, @Param("actor") String actor);

	/** 귀책 유형과 배송비 바꾸기 (교환 → 반품 전환이면 신청 유형도) */
	void updateFault(@Param("orderNo") String orderNo, @Param("claimNo") int claimNo, @Param("claimType") String claimType,
			@Param("faultType") String faultType, @Param("fee") long fee, @Param("feePayMethod") String feePayMethod,
			@Param("actor") String actor);

	/** 반품으로 바꾼 신청의 교환 옵션을 비움 */
	void clearExchangeOption(@Param("orderNo") String orderNo, @Param("claimNo") int claimNo, @Param("actor") String actor);

	/** 검수 결과: 승인 수량·재입고 수량 */
	void updateInspected(@Param("orderNo") String orderNo, @Param("claimNo") int claimNo, @Param("itemNo") int itemNo,
			@Param("accepted") int accepted, @Param("restock") int restock, @Param("actor") String actor);

	/** 교환 재배송 출고 (출고 준비) */
	void insertReshipment(@Param("orderNo") String orderNo, @Param("shipmentNo") int shipmentNo, @Param("brandId") String brandId,
			@Param("claimNo") int claimNo, @Param("actor") String actor);

	/** 배송비 결제 없이 시간이 지난 교환 신청 */
	List<DeliveryClaim> findFeeUnpaidBefore(LocalDateTime before);

	/** 아래 다섯 조회: 회원이면 회원의 모든 주문, 비회원(memberId = null)이면 비회원 주문 orderNo 한 건 */
	List<ClaimRows.ClaimRow> findClaims(@Param("memberId") String memberId, @Param("orderNo") String orderNo);

	List<ClaimRows.LineRow> findLines(@Param("memberId") String memberId, @Param("orderNo") String orderNo);

	List<ClaimRows.StepRow> findSteps(@Param("memberId") String memberId, @Param("orderNo") String orderNo);

	List<ClaimRows.CancelRow> findCancelRequests(@Param("memberId") String memberId, @Param("orderNo") String orderNo);

	List<ClaimRows.CancelLineRow> findCancelLines(@Param("memberId") String memberId, @Param("orderNo") String orderNo);
}
