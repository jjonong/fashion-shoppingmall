package com.fashionmall.admin.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.fashionmall.admin.dto.AdminMemberView;

/** 운영자 회원 관리 조회 (resources/mapper/admin/AdminMemberMapper.xml) */
@Mapper
public interface AdminMemberMapper {

	/** @param phoneHash 검색어가 휴대폰 번호면 검색값, 아니면 null */
	int count(@Param("q") String q, @Param("phoneHash") String phoneHash, @Param("status") String status, @Param("grade") String grade);

	List<AdminMemberView.MemberRow> find(@Param("q") String q, @Param("phoneHash") String phoneHash, @Param("status") String status,
			@Param("grade") String grade, @Param("limit") int limit, @Param("offset") int offset);

	List<AdminCatalogMapper.StateCount> countByStatus(@Param("q") String q, @Param("phoneHash") String phoneHash, @Param("grade") String grade);

	List<AdminMemberView.WithdrawReason> withdrawReasons();

	List<AdminMemberView.Withdrawal> findWithdrawals(@Param("reason") String reason, @Param("limit") int limit, @Param("offset") int offset);

	List<AdminMemberView.GradeRow> gradeRows();

	List<String> lockGrades();

	List<AdminMemberView.GradeBenefit> gradeBenefits();

	void updateGrade(@Param("gradeCode") String gradeCode, @Param("b") AdminMemberView.GradeBody b, @Param("actor") String actor);

	AdminMemberView.MemberRow findOne(String memberId);

	/** 비밀번호를 5번 틀려 잠겨 있으면 풀리는 시각, 아니면 null */
	LocalDateTime lockedUntil(String memberId);

	AdminMemberView.Summary summary(String memberId);

	List<AdminMemberView.StatusHistory> statuses(String memberId);

	List<AdminMemberView.GradeHistory> grades(String memberId);

	List<AdminMemberView.Login> logins(@Param("memberId") String memberId, @Param("limit") int limit);

	List<AdminMemberView.Order> orders(@Param("memberId") String memberId, @Param("limit") int limit);
}
