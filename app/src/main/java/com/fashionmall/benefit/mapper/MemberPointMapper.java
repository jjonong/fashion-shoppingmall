package com.fashionmall.benefit.mapper;

import org.apache.ibatis.annotations.Mapper;

import com.fashionmall.benefit.domain.MemberPoint;

/** 회원 포인트 잔액 (resources/mapper/benefit/MemberPointMapper.xml) */
@Mapper
public interface MemberPointMapper {

	/** 가입 때 잔액 0으로 함께 만듦 */
	void insert(MemberPoint point);

	MemberPoint findById(String memberId);

}
