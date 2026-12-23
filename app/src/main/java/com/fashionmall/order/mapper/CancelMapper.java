package com.fashionmall.order.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.fashionmall.member.domain.MemberRefundAccount;
import com.fashionmall.order.domain.OrderCancelRequest;
import com.fashionmall.order.dto.CancelRows;

/** 결제 후 주문 취소: 취소 신청·신청 상세·처리 이력, 결제 취소 상세, 주문 상세·주문 상태 (resources/mapper/order/CancelMapper.xml) */
@Mapper
public interface CancelMapper {

	List<CancelRows.ItemRow> findItems(String orderNo);

	List<CancelRows.CouponRow> findOpenCoupons(String orderNo);

	List<CancelRows.AllocRow> findAllocs(String orderNo);

	CancelRows.ShippingDone findShippingDone(@Param("orderNo") String orderNo, @Param("brandId") String brandId);

	int nextRequestNo(String orderNo);

	void insertRequest(OrderCancelRequest request);

	void insertRequestItem(@Param("orderNo") String orderNo, @Param("requestNo") int requestNo, @Param("itemNo") int itemNo,
			@Param("brandId") String brandId, @Param("quantity") int quantity, @Param("actor") String actor);

	void insertHistory(@Param("orderNo") String orderNo, @Param("requestNo") int requestNo, @Param("actionType") String actionType,
			@Param("prevStatus") String prevStatus, @Param("status") String status, @Param("actorType") String actorType,
			@Param("reason") String reason, @Param("cancelPaymentNo") Integer cancelPaymentNo, @Param("actor") String actor);

	OrderCancelRequest lockRequest(@Param("orderNo") String orderNo, @Param("requestNo") int requestNo);

	/** 신청 상태일 때만 끝냄 (바뀐 행 수) */
	int closeRequest(@Param("orderNo") String orderNo, @Param("requestNo") int requestNo, @Param("status") String status,
			@Param("now") LocalDateTime now, @Param("actor") String actor);

	/** 취소 신청에 담은 줄 (주문 상세 번호·수량) */
	List<CancelRows.RequestPick> findRequestItems(@Param("orderNo") String orderNo, @Param("requestNo") int requestNo);

	/** 신청 상태일 때만 거부로 (바뀐 행 수) */
	int rejectRequest(@Param("orderNo") String orderNo, @Param("requestNo") int requestNo, @Param("reason") String reason,
			@Param("now") LocalDateTime now, @Param("actor") String actor);

	void insertCancelItem(@Param("orderNo") String orderNo, @Param("paymentNo") int paymentNo, @Param("itemNo") int itemNo,
			@Param("quantity") int quantity, @Param("cancelAmount") long cancelAmount, @Param("pointRefund") long pointRefund,
			@Param("shippingRefund") long shippingRefund, @Param("shippingDeduct") long shippingDeduct, @Param("couponDeduct") long couponDeduct,
			@Param("actor") String actor);

	/** 주문 접수·상품 준비중인 줄만 취소 완료로 (바뀐 행 수) */
	int markItemCancelled(@Param("orderNo") String orderNo, @Param("itemNo") int itemNo, @Param("actor") String actor);

	void updateEarnPoint(@Param("orderNo") String orderNo, @Param("itemNo") int itemNo, @Param("earnPoint") int earnPoint,
			@Param("actor") String actor);

	/** 송장을 넣기 전(출고 준비) 출고에서 취소한 수량을 뺌: 남은 수량이 0이면 그 상품 줄을 지움 */
	default void shrinkReadyShipment(String orderNo, int itemNo, int remain) {
		if (remain == 0) {
			deleteReadyShipmentItem(orderNo, itemNo);
		} else {
			capReadyShipmentItem(orderNo, itemNo, remain);
		}
	}

	void deleteReadyShipmentItem(@Param("orderNo") String orderNo, @Param("itemNo") int itemNo);

	void capReadyShipmentItem(@Param("orderNo") String orderNo, @Param("itemNo") int itemNo, @Param("remain") int remain);

	/** 상품이 하나도 남지 않은 출고 준비 출고를 지움 */
	void deleteEmptyReadyShipments(String orderNo);

	/** 결제 완료 주문을 주문 취소로 (모든 상품을 취소했을 때) */
	int markOrderCancelled(@Param("orderNo") String orderNo, @Param("now") LocalDateTime now, @Param("actor") String actor);

	/** 주문 쿠폰 사용: 할인을 회수한 결제 취소 행(없으면 null)·회원 쿠폰을 돌려준 시각(기한이 지나 못 돌려주면 null) */
	void markCouponRecovered(@Param("orderNo") String orderNo, @Param("useNo") int useNo, @Param("cancelPaymentNo") Integer cancelPaymentNo,
			@Param("restoredAt") LocalDateTime restoredAt, @Param("actor") String actor);

	/** 브랜드 확인을 기다리는 취소 신청의 비회원 환불 계좌 */
	int updateRefundAccount(@Param("orderNo") String orderNo, @Param("requestNo") int requestNo, @Param("account") MemberRefundAccount account,
			@Param("actor") String actor);
}
