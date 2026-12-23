package com.fashionmall.order.mapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.fashionmall.order.domain.OrderBrand;
import com.fashionmall.order.domain.OrderDelivery;
import com.fashionmall.order.domain.OrderDeliveryHistory;
import com.fashionmall.order.domain.OrderItem;
import com.fashionmall.order.domain.OrderTermsAgreement;
import com.fashionmall.order.domain.Orders;
import com.fashionmall.order.dto.ExtraArea;
import com.fashionmall.order.dto.SheetLine;

/** 주문 생성·조회·상태 변경 (resources/mapper/order/OrderMapper.xml) */
@Mapper
public interface OrderMapper {

	// ---- 주문서

	/** 한 옵션의 지금 값 + 카테고리·입점사 (상품에 없는 옵션이면 null) */
	SheetLine findSheetLine(@Param("productCode") String productCode, @Param("optionNo") int optionNo,
			@Param("now") LocalDateTime now);

	/** 이 날짜에 적용 중인 입점사 수수료율 (없으면 null) */
	BigDecimal findCommissionRate(@Param("sellerId") String sellerId, @Param("date") LocalDate date);

	/** 추가 배송비 지역 (목록에 없는 우편번호면 null) */
	ExtraArea findExtraArea(String zipcode);

	// ---- 주문 번호 채번 (주문 트랜잭션과 따로 바로 커밋: OrderNoService)

	/** 채번 일자의 다음 일련번호 (한 문장 INSERT … ON DUPLICATE KEY UPDATE + LAST_INSERT_ID) */
	void nextSerial(OrderNoHolder holder);

	// ---- 주문 생성

	void insertOrder(Orders order);

	void insertBrands(List<OrderBrand> brands);

	void insertItems(List<OrderItem> items);

	void insertDelivery(OrderDelivery delivery);

	void insertTermsAgreements(List<OrderTermsAgreement> rows);

	// ---- 조회

	Orders findOrder(String orderNo);

	Orders findBySheetKey(String orderSheetKey);

	/** 주문 행을 잠그고 읽음 (결제 승인·취소·배치가 같은 주문을 동시에 바꾸지 않게) */
	Orders lockOrder(String orderNo);

	List<OrderItem> findItems(String orderNo);

	List<OrderBrand> findBrands(String orderNo);

	OrderDelivery findDelivery(String orderNo);

	/** 주문 배송지 변경 이력 (최근 먼저, 값은 바뀌기 전 배송지) */
	List<OrderDeliveryHistory> findDeliveryHistories(String orderNo);

	/** 지금 주문 배송지를 변경 이력으로 복사 (이력 번호는 주문별 MAX+1, 주문 행을 잠근 뒤 부름) */
	void insertDeliveryHistory(@Param("orderNo") String orderNo, @Param("actorType") String actorType, @Param("reason") String reason,
			@Param("actor") String actor);

	void updateDelivery(OrderDelivery delivery);

	// ---- 상태

	int markPaid(@Param("orderNo") String orderNo, @Param("paidAt") LocalDateTime paidAt, @Param("actor") String actor);

	int markCancelled(@Param("orderNo") String orderNo, @Param("now") LocalDateTime now, @Param("actor") String actor);

	/** 배송 완료·구매 확정 상품을 반품 완료로 (남은 수량을 모두 반품했을 때, 바뀐 행 수) */
	int markItemReturned(@Param("orderNo") String orderNo, @Param("itemNo") int itemNo, @Param("actor") String actor);

	/** 주문 상세 상태 이력 1행 (이력 번호는 주문 상세별 MAX+1) */
	void insertItemHistory(@Param("orderNo") String orderNo, @Param("itemNo") int itemNo, @Param("prevStatus") String prevStatus,
			@Param("status") String status, @Param("actorType") String actorType, @Param("reason") String reason,
			@Param("actor") String actor);

	/**
	 * 자동 취소할 결제 대기 주문: 가상계좌를 받지 않고 {@code before} 전에 만든 주문(결제창 이탈) + 가상계좌 입금 기한이 지난 주문
	 */
	List<String> findExpiredUnpaid(@Param("before") LocalDateTime before, @Param("now") LocalDateTime now);

	/** 채번 결과를 받는 그릇 (MyBatis selectKey) */
	class OrderNoHolder {
		private LocalDate counterDate;
		private int serial;

		public OrderNoHolder(LocalDate counterDate) {
			this.counterDate = counterDate;
		}

		public LocalDate getCounterDate() { return counterDate; }
		public void setCounterDate(LocalDate counterDate) { this.counterDate = counterDate; }
		public int getSerial() { return serial; }
		public void setSerial(int serial) { this.serial = serial; }
	}

	/** 회원의 결제 대기 주문 수 (회원 행을 잠근 뒤에 셈) */
	int countWaiting(String memberId);

	/** 같은 휴대폰 번호로 만든 비회원 결제 대기 주문 수 */
	int countGuestWaiting(String phoneHash);
}
