package com.fashionmall.benefit.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.fashionmall.benefit.domain.MemberPoint;
import com.fashionmall.benefit.domain.MemberPointHistory;

/** 회원 포인트 잔액·포인트 내역 (resources/mapper/benefit/MemberPointMapper.xml) */
@Mapper
public interface MemberPointMapper {

	/** 가입 때 잔액 0으로 함께 만듦 */
	void insert(MemberPoint point);

	MemberPoint findById(String memberId);

	/**
	 * 잔액 바꾸기 (조건부: 바꾼 뒤 0 이상일 때만, 바뀐 행 수). 이 문장이 회원 포인트 행을 잠가서 같은 회원의 내역 번호가 겹치지 않음
	 */
	int addBalance(@Param("memberId") String memberId, @Param("delta") int delta, @Param("actor") String actor);

	int nextHistoryNo(String memberId);

	void insertHistory(MemberPointHistory history);

	/** 쓸 수 있는 적립 행(남은 포인트 > 0, 만료 전): 만료 빠른 순 (사용할 때 이 순서로 줄임) */
	List<MemberPointHistory> lockEarnRowsToUse(@Param("memberId") String memberId, @Param("now") LocalDateTime now);

	/** 쓴 적이 있는 적립 행(남은 포인트 &lt; 적립 포인트, 만료 전): 만료 늦은 순 (환원할 때 이 순서로 채움) */
	List<MemberPointHistory> lockEarnRowsToRestore(@Param("memberId") String memberId, @Param("now") LocalDateTime now);

	void updateRemaining(@Param("memberId") String memberId, @Param("historyNo") int historyNo,
			@Param("remaining") int remaining, @Param("actor") String actor);
}
