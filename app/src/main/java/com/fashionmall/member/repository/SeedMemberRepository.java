package com.fashionmall.member.repository;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Repository;

import com.fashionmall.common.seed.SeedStore;
import com.fashionmall.member.domain.MemberAccount;
import com.fashionmall.member.domain.MemberBody;
import com.fashionmall.member.domain.MemberGrade;

/** 회원 조회: 기초 데이터 구현 */
@Repository
public class SeedMemberRepository implements MemberRepository {

	private final SeedStore seed;

	public SeedMemberRepository(SeedStore seed) {
		this.seed = seed;
	}

	@Override
	public Optional<MemberBody> findBody(String memberId) {
		return seed.rows("member_body", MemberBody.class).stream().filter(b -> b.getMemberId().equals(memberId)).findFirst();
	}

	@Override
	public List<MemberGrade> findGrades() {
		return seed.rows("member_grade", MemberGrade.class).stream().filter(g -> "Y".equals(g.getIsActive()))
				.sorted(Comparator.comparing(MemberGrade::getGradeLevel)).toList();
	}

	/** 회원 계정의 현재 등급 코드(member_account.grade_code)로 등급을 찾음 */
	@Override
	public Optional<MemberGrade> findGradeOf(String memberId) {
		Optional<String> code = seed.rows("member_account", MemberAccount.class).stream()
				.filter(m -> m.getMemberId().equals(memberId)).map(MemberAccount::getGradeCode).findFirst();
		return code.flatMap(c -> findGrades().stream().filter(g -> g.getGradeCode().equals(c)).findFirst());
	}
}
