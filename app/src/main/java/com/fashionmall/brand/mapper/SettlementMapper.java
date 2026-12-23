package com.fashionmall.brand.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.fashionmall.brand.dto.SettlementRows;

/** 정산 SQL: 아직 정산하지 않은 금액 모으기, 정산서·정산 상세 저장과 조회 */
@Mapper
public interface SettlementMapper {

	/** 정산하는 입점사: 자체 브랜드(플랫폼 매출)가 아닌 브랜드가 있음 */
	boolean settles(@Param("sellerId") String sellerId);

	/** 이 달 정산서가 아직 없는 입점사 */
	List<String> findSellersWithout(@Param("ym") String ym);

	/** 집계가 겹치지 않게 입점사 행을 잠그고 상태를 읽음 */
	String lockSeller(@Param("sellerId") String sellerId);

	/** {@code to} 전에 구매 확정되고 아직 정산하지 않은 주문 상세 */
	List<SettlementRows.Sale> findSales(@Param("sellerId") String sellerId, @Param("to") LocalDateTime to);

	/** 상품이 모두 끝난(구매 확정·취소·반품) 주문 브랜드의 브랜드 몫 배송비 (마지막으로 끝난 시각이 {@code to} 전) */
	List<SettlementRows.Fee> findShippingFees(@Param("sellerId") String sellerId, @Param("to") LocalDateTime to);

	/** 끝난 반품·교환 신청에서 고객이 낸 배송비 (환불에서 뺐거나 따로 결제, 돌려준 금액은 뺌) */
	List<SettlementRows.Fee> findClaimFees(@Param("sellerId") String sellerId, @Param("to") LocalDateTime to);

	/** 이미 정산한 판매에서 {@code to} 전에 끝난 환불 중 아직 정산에서 빼지 않은 것 (정산 전에 뺀 수량인지는 서비스가 판단) */
	List<SettlementRows.Refund> findRefunds(@Param("sellerId") String sellerId, @Param("to") LocalDateTime to);

	/** {@code ym}보다 앞선 가장 최근 정산서 */
	SettlementRows.Carry findPrevious(@Param("sellerId") String sellerId, @Param("ym") String ym);

	void insertSheet(@Param("s") SettlementRows.Sheet sheet, @Param("actor") String actor);

	void insertLine(@Param("sellerId") String sellerId, @Param("ym") String ym, @Param("no") int no, @Param("l") SettlementRows.Line line,
			@Param("actor") String actor);

	List<SettlementRows.Sheet> findSheets(@Param("sellerId") String sellerId);

	SettlementRows.Sheet lockSheet(@Param("sellerId") String sellerId, @Param("ym") String ym);

	List<SettlementRows.Line> findLines(@Param("sellerId") String sellerId, @Param("ym") String ym);

	int confirm(@Param("sellerId") String sellerId, @Param("ym") String ym, @Param("now") LocalDateTime now, @Param("actor") String actor);

	int pay(@Param("sellerId") String sellerId, @Param("ym") String ym, @Param("a") SettlementRows.Account account,
			@Param("now") LocalDateTime now, @Param("actor") String actor);

	List<SettlementRows.Commission> findCommissions(@Param("sellerId") String sellerId);

	SettlementRows.Account findAccount(@Param("sellerId") String sellerId);

	/** 보류·보류 해제. 확정일시·보류 사유는 새 상태에 맞게 (없으면 null) */
	void changeStatus(@Param("sellerId") String sellerId, @Param("ym") String ym, @Param("status") String status,
			@Param("confirmedAt") LocalDateTime confirmedAt, @Param("reason") String reason, @Param("actor") String actor);

	/** 정산하는 브랜드(자체 브랜드 아님)의 영문명, 이 입점사 브랜드가 아니면 null */
	String findSettledBrand(@Param("sellerId") String sellerId, @Param("brandId") String brandId);

	/** 이 달보다 뒤의 정산서가 있는지 */
	boolean existsAfter(@Param("sellerId") String sellerId, @Param("ym") String ym);

	int nextLineNo(@Param("sellerId") String sellerId, @Param("ym") String ym);

	void addAdjust(@Param("sellerId") String sellerId, @Param("ym") String ym, @Param("amount") long amount, @Param("actor") String actor);

	void updateTaxInvoice(@Param("sellerId") String sellerId, @Param("ym") String ym, @Param("no") String no, @Param("actor") String actor);

	/** 등록 또는 변경, 예금주 확인일시는 비움 */
	void saveAccount(@Param("sellerId") String sellerId, @Param("bankCode") String bankCode, @Param("accountNoEnc") String accountNoEnc,
			@Param("holder") String holder, @Param("actor") String actor);

	int verifyAccount(@Param("sellerId") String sellerId, @Param("now") LocalDateTime now, @Param("actor") String actor);
}
