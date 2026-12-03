package com.fashionmall.member.repository;

import java.util.List;
import java.util.Optional;

import com.fashionmall.member.domain.MemberBody;
import com.fashionmall.member.domain.MemberGrade;

/** 회원 조회 (로그인·회원가입을 만들 때 넓힘) */
public interface MemberRepository {

	Optional<MemberBody> findBody(String memberId);

	/** 회원 등급 기준표, 등급 순 */
	List<MemberGrade> findGrades();

	Optional<MemberGrade> findGradeOf(String memberId);
}
