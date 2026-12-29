package com.fashionmall.admin.mapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.fashionmall.admin.dto.AdminOrderView;

/** 운영자 주문 관리 (resources/mapper/admin/AdminOrderMapper.xml) */
@Mapper
public interface AdminOrderMapper {

	/** @param digits 숫자만 넣었을 때 (주문 번호 앞자리·카드 승인번호·송장 번호), @param phoneHash 휴대폰 번호 모양일 때 */
	int count(@Param("q") String q, @Param("digits") String digits, @Param("phoneHash") String phoneHash, @Param("status") String status);

	List<AdminOrderView.Row> find(@Param("q") String q, @Param("digits") String digits, @Param("phoneHash") String phoneHash,
			@Param("status") String status, @Param("limit") int limit, @Param("offset") int offset);

	List<AdminCatalogMapper.StateCount> countByStatus(@Param("q") String q, @Param("digits") String digits, @Param("phoneHash") String phoneHash);

	/** 배송 관리: 주문 상세 상태마다 (주문, 브랜드) 묶음 수 */
	List<AdminCatalogMapper.StateCount> countShippings(@Param("q") String q);

	List<AdminOrderView.Shipping> findShippings(@Param("q") String q, @Param("status") String status, @Param("now") LocalDateTime now,
			@Param("limit") int limit, @Param("offset") int offset);

	List<AdminOrderView.History> histories(String orderNo);

	/** @param closed true면 퇴점한 브랜드만 */
	Set<String> brandIds(@Param("closed") boolean closed);

	/** 교환 재배송 출고 번호 (없으면 null) */
	Integer reshipNo(@Param("orderNo") String orderNo, @Param("claimNo") int claimNo);
}
