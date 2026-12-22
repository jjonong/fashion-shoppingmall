package com.fashionmall.member.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.fashionmall.member.domain.MemberTermsAgreement;
import com.fashionmall.member.domain.Terms;

/** 약관·회원 약관 동의 (resources/mapper/member/TermsMapper.xml) */
@Mapper
public interface TermsMapper {

	/** 동의 시점(JOIN/ORDER/GUEST_ORDER)별 지금 시행 중인 약관: 유형마다 시행일시가 지난 가장 최근 버전, 공통 코드 정렬 순서대로 */
	List<Terms> findCurrent(@Param("agreePointType") String agreePointType, @Param("now") LocalDateTime now);

	void insertAgreements(List<MemberTermsAgreement> agreements);


	/** 회원별 다음 동의 번호(MAX+1) */
	int nextAgreementNo(String memberId);
}
