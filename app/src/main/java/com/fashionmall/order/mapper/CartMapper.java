package com.fashionmall.order.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.fashionmall.order.dto.CartLine;

@Mapper
public interface CartMapper {

	/** 회원의 장바구니 줄 + 상품·옵션의 지금 값 (최근 담은 순). 판매 종료·품절도 그대로 보여 줌 */
	List<CartLine> findLines(@Param("memberId") String memberId, @Param("now") LocalDateTime now);

	/** 한 옵션의 지금 상태 (담기 전 확인용, 장바구니에 없어도). 상품에 없는 옵션이면 null */
	CartLine findOption(@Param("productCode") String productCode, @Param("optionNo") int optionNo,
			@Param("now") LocalDateTime now);

	int countLines(String memberId);

	/** 장바구니 줄의 수량 (없으면 null) */
	Integer findQuantity(@Param("memberId") String memberId, @Param("productCode") String productCode,
			@Param("optionNo") int optionNo);

	/** 담기: 같은 옵션이 있으면 수량을 더함 (한 문장이라 동시에 담아도 수량이 빠지지 않음) */
	void upsertLine(@Param("memberId") String memberId, @Param("productCode") String productCode,
			@Param("optionNo") int optionNo, @Param("quantity") int quantity);

	int updateQuantity(@Param("memberId") String memberId, @Param("productCode") String productCode,
			@Param("optionNo") int optionNo, @Param("quantity") int quantity);

	int deleteLine(@Param("memberId") String memberId, @Param("productCode") String productCode,
			@Param("optionNo") int optionNo);
}
