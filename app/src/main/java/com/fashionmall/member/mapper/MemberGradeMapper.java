package com.fashionmall.member.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.fashionmall.member.domain.MemberGradeHistory;

/** 회원 등급 월 산정 (resources/mapper/member/MemberGradeMapper.xml) */
@Mapper
public interface MemberGradeMapper {

	/** 이 달 등급을 아직 산정하지 않은 회원: 이 달 1일 전에 가입했고, 이 달 적용된 등급 이력(월 산정·예외 승급·관리자 조정)이 없음 */
	List<String> findUngraded(LocalDateTime monthStart);

	boolean existsAppliedSince(@Param("memberId") String memberId, @Param("monthStart") LocalDateTime monthStart);

	/** 구매 금액 점수: 기간 안에 처음 배송 완료된 상품의 결제한 금액(쿠폰·포인트 제외, 취소·반품 수량 제외) */
	long purchaseScore(@Param("memberId") String memberId, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

	/** 활동포인트 점수: 기간 안의 리뷰 적립(지운 리뷰 제외) + 이벤트 적립 */
	long activityScore(@Param("memberId") String memberId, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

	int nextHistoryNo(String memberId);

	void updateGrade(@Param("memberId") String memberId, @Param("gradeCode") String gradeCode, @Param("actor") String actor);

	/** 가장 최근 월 산정 (없으면 null) */
	MemberGradeHistory findLastMonthly(String memberId);
}
