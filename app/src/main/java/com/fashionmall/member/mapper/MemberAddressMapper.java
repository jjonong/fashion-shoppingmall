package com.fashionmall.member.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.fashionmall.member.domain.MemberAddress;

/** 회원 배송지 (resources/mapper/member/MemberAddressMapper.xml) */
@Mapper
public interface MemberAddressMapper {

	/** 기본 배송지 먼저, 그다음 최근 등록 순 */
	List<MemberAddress> findByMember(String memberId);

	MemberAddress find(@Param("memberId") String memberId, @Param("addressNo") int addressNo);

	int count(String memberId);

	int nextNo(String memberId);

	/** 기본 배송지 해제 (새 기본 배송지를 넣기 전에: 회원당 기본 배송지 1개는 함수 기반 UNIQUE) */
	void clearDefault(@Param("memberId") String memberId, @Param("actor") String actor);

	void insert(MemberAddress address);

	int update(MemberAddress address);

	int delete(@Param("memberId") String memberId, @Param("addressNo") int addressNo);

	void makeLatestDefault(@Param("memberId") String memberId, @Param("actor") String actor);
}
