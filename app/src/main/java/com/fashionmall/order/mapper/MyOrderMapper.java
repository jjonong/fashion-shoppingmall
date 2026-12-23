package com.fashionmall.order.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.fashionmall.delivery.domain.DeliveryCarrier;
import com.fashionmall.delivery.domain.DeliveryShipment;
import com.fashionmall.delivery.domain.DeliveryShipmentItem;
import com.fashionmall.delivery.domain.DeliveryTracking;
import com.fashionmall.order.domain.OrderItem;
import com.fashionmall.order.domain.Orders;
import com.fashionmall.order.dto.MyItemRow;
import com.fashionmall.payment.domain.PaymentCancelItem;

/** 마이페이지 주문 내역·상세·구매 확정 (resources/mapper/order/MyOrderMapper.xml) */
@Mapper
public interface MyOrderMapper {

	/**
	 * @param group 상태 거르기 ALL/ACTIVE(결제 대기·주문 접수·상품 준비중·배송중)/DELIVERED/CONFIRMED/CANCELLED(주문 취소·취소·반품)
	 */
	int countOrders(@Param("memberId") String memberId, @Param("from") LocalDateTime from, @Param("group") String group);

	List<Orders> findOrders(@Param("memberId") String memberId, @Param("from") LocalDateTime from, @Param("group") String group,
			@Param("offset") int offset, @Param("limit") int limit);

	List<MyItemRow> findItems(@Param("orderNos") List<String> orderNos);

	List<DeliveryShipment> findShipments(String orderNo);

	List<DeliveryShipmentItem> findShipmentItems(String orderNo);

	/** 최근 이벤트부터 */
	List<DeliveryTracking> findTracking(String orderNo);

	List<DeliveryCarrier> findCarriers();

	List<PaymentCancelItem> findCancelItems(String orderNo);

	// ---- 구매 확정

	OrderItem lockItem(@Param("orderNo") String orderNo, @Param("itemNo") int itemNo);

	/** 진행 중인 반품·교환 신청 수 */
	int countOpenClaims(@Param("orderNo") String orderNo, @Param("itemNo") int itemNo);

	/** 배송 완료가 {@code before}보다 앞이고 진행 중인 반품·교환이 없는 배송 완료 주문 상세 (주문 번호·주문 상세 번호만) */
	List<OrderItem> findAutoConfirmable(@Param("before") LocalDateTime before, @Param("limit") int limit);

	/** 마지막 배송 완료 시각 (교환 재배송 포함) */
	LocalDateTime lastDeliveredAt(@Param("orderNo") String orderNo, @Param("itemNo") int itemNo);

	int markConfirmed(@Param("orderNo") String orderNo, @Param("itemNo") int itemNo, @Param("now") LocalDateTime now,
			@Param("actor") String actor);
}
