package com.fashionmall.brand.mapper;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.fashionmall.brand.domain.BrandUser;
import com.fashionmall.brand.domain.BrandUserAccessLog;
import com.fashionmall.brand.domain.BrandUserLogin;
import com.fashionmall.brand.dto.PartnerRows;
import com.fashionmall.brand.web.PartnerUser;

/**
 * 브랜드 관리자 센터: 브랜드 관리자 로그인·접속 기록, 맡은 브랜드의 주문·출고·취소 신청 (resources/mapper/brand/PartnerMapper.xml).
 * 조회는 모두 맡은 브랜드 목록 {@code brandIds}로 거른다.
 */
@Mapper
public interface PartnerMapper {

	// ---------------------------------------------------------------- 로그인

	BrandUser findUser(String brandUserId);

	/** 브랜드 관리자 로그인 상태 행 잠금 (실패 횟수·접속 기록 번호를 겹치지 않게) */
	BrandUserLogin lockLogin(String brandUserId);

	void updateLogin(BrandUserLogin login);

	/** 같은 입점사의 담당자 (퇴사 제외) */
	List<com.fashionmall.brand.service.PartnerLoginService.Staff> findStaff(String sellerId);

	void updatePassword(@Param("brandUserId") String brandUserId, @Param("passwordHash") String passwordHash, @Param("now") LocalDateTime now,
			@Param("actor") String actor);

	/** 접속 기록 1행 (기록 번호는 관리자별 MAX+1, 로그인 상태 행을 잠근 뒤 부름) */
	void insertAccessLog(BrandUserAccessLog log);

	String findSellerName(String sellerId);

	/** 맡은 브랜드: 대표 관리자면 입점사의 모든 브랜드({@code staffId} null), 담당자면 담당 브랜드 */
	List<PartnerUser.PartnerBrand> findBrands(@Param("sellerId") String sellerId, @Param("staffId") String staffId);

	// ---------------------------------------------------------------- 대시보드

	PartnerRows.Counts counts(@Param("brandIds") Collection<String> brandIds);

	PartnerRows.Settle findOpenSettle(String sellerId);

	/** from부터 to까지 날마다 1행 (없는 날은 0) */
	List<PartnerRows.DayStat> findDayStats(@Param("brandIds") Collection<String> brandIds, @Param("from") java.time.LocalDate from,
			@Param("to") java.time.LocalDate to);

	long countLikes(@Param("brandIds") Collection<String> brandIds);

	List<PartnerRows.ItemLine> recentItems(@Param("brandIds") Collection<String> brandIds, @Param("limit") int limit);

	// ---------------------------------------------------------------- 주문·출고

	int countOrderBrands(@Param("brandIds") Collection<String> brandIds, @Param("status") String status, @Param("q") String q);

	List<PartnerRows.OrderBrandRow> findOrderBrands(@Param("brandIds") Collection<String> brandIds, @Param("status") String status,
			@Param("q") String q, @Param("offset") int offset, @Param("limit") int limit);

	/** 주문들의 이 브랜드들 상품 줄 (취소 수량·진행 중 취소 신청 수량·일반 출고에 담은 수량) */
	List<PartnerRows.ItemLine> findItems(@Param("orderNos") Collection<String> orderNos, @Param("brandIds") Collection<String> brandIds);

	List<PartnerRows.ShipmentRow> findShipments(@Param("orderNos") Collection<String> orderNos, @Param("brandIds") Collection<String> brandIds);

	List<PartnerRows.ShipmentItem> findShipmentItems(@Param("orderNos") Collection<String> orderNos,
			@Param("brandIds") Collection<String> brandIds);

	PartnerRows.Receiver findReceiver(@Param("orderNo") String orderNo, @Param("brandIds") Collection<String> brandIds);

	/** 주문 상세 상태 바꾸기 (지금 상태가 {@code from}일 때만, 바뀐 행 수) */
	int updateItemStatus(@Param("orderNo") String orderNo, @Param("itemNo") int itemNo, @Param("from") String from, @Param("to") String to,
			@Param("actor") String actor);

	int nextShipmentNo(String orderNo);

	void insertShipment(@Param("orderNo") String orderNo, @Param("shipmentNo") int shipmentNo, @Param("brandId") String brandId,
			@Param("actor") String actor);

	void insertShipmentItem(@Param("orderNo") String orderNo, @Param("shipmentNo") int shipmentNo, @Param("itemNo") int itemNo,
			@Param("brandId") String brandId, @Param("quantity") int quantity, @Param("actor") String actor);

	PartnerRows.ShipmentRow lockShipment(@Param("orderNo") String orderNo, @Param("shipmentNo") int shipmentNo);

	List<com.fashionmall.brand.dto.PartnerView.Carrier> findCarriers();

	boolean carrierActive(String carrierCode);

	/** 같은 택배사·송장 번호로 아직 배송이 끝나지 않은 다른 출고가 있는지 */
	boolean invoiceInUse(@Param("orderNo") String orderNo, @Param("shipmentNo") int shipmentNo, @Param("carrierCode") String carrierCode,
			@Param("invoiceNo") String invoiceNo);

	/** 배송지가 바뀐 뒤로 이 입점사의 브랜드 관리자가 받는 분을 열어 본 적이 없는지 (같은 초면 안 본 것으로) */
	boolean addressUnseen(@Param("orderNo") String orderNo, @Param("sellerId") String sellerId);

	int updateInvoice(@Param("orderNo") String orderNo, @Param("shipmentNo") int shipmentNo, @Param("carrierCode") String carrierCode,
			@Param("invoiceNo") String invoiceNo, @Param("now") LocalDateTime now, @Param("actor") String actor);

	/** 출고 상태 바꾸기 (배송중이면 배송 시작일시, 배송 완료면 배송 완료일시도) */
	int updateShipmentStatus(@Param("orderNo") String orderNo, @Param("shipmentNo") int shipmentNo, @Param("from") String from,
			@Param("to") String to, @Param("now") LocalDateTime now, @Param("actor") String actor);

	void insertTracking(@Param("orderNo") String orderNo, @Param("shipmentNo") int shipmentNo, @Param("eventType") String eventType,
			@Param("location") String location, @Param("message") String message, @Param("eventAt") LocalDateTime eventAt);

	/** 주문 상세의 배송 완료된 일반 출고 수량 합계 */
	int deliveredQty(@Param("orderNo") String orderNo, @Param("itemNo") int itemNo);

	// ---------------------------------------------------------------- 취소 신청

	List<PartnerRows.CancelRow> findCancels(@Param("brandIds") Collection<String> brandIds, @Param("orderNo") String orderNo,
			@Param("status") String status);

	/** 취소 신청들의 상품 줄 */
	List<PartnerRows.CancelItem> findCancelItems(@Param("orderNos") Collection<String> orderNos, @Param("brandIds") Collection<String> brandIds);
}
