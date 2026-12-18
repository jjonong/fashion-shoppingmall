package com.fashionmall.member.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.fashionmall.member.domain.MemberAccount;
import com.fashionmall.member.domain.MemberBody;
import com.fashionmall.member.domain.MemberGrade;
import com.fashionmall.member.domain.MemberGradeHistory;
import com.fashionmall.member.domain.MemberNotificationSetting;
import com.fashionmall.member.domain.MemberStatusHistory;
import com.fashionmall.member.domain.MemberStyle;
import com.fashionmall.member.domain.Style;

/** 회원 계정과 가입 때 함께 만드는 행 (resources/mapper/member/MemberMapper.xml) */
@Mapper
public interface MemberMapper {

	// ---- 중복 확인 (PK·UNIQUE로 조회, 이메일·닉네임은 대소문자 무시 콜레이션) ----

	boolean existsMemberId(String memberId);

	boolean existsEmail(String email);

	boolean existsNickname(String nickname);

	boolean existsCi(String ciHash);

	/** 이 시각 이후에 탈퇴한 같은 사람(CI)이 있는지: 탈퇴 후 30일 재가입 제한 */
	boolean existsWithdrawnCiSince(@Param("ciHash") String ciHash, @Param("since") LocalDateTime since);

	// ---- 조회 ----

	MemberAccount findById(String memberId);

	// ---- 가입 ----

	void insertAccount(MemberAccount account);

	void insertStatusHistory(MemberStatusHistory history);

	void insertGradeHistory(MemberGradeHistory history);

	void insertNotificationSetting(MemberNotificationSetting setting);

	void insertStyles(List<MemberStyle> styles);

	/** 가입·회원 정보 화면에서 고를 수 있는 스타일(사용 여부 Y), 정렬 순서대로 */
	List<Style> findActiveStyles();

	/** 선택할 수 있는 스타일(사용 여부 Y) 중 이 코드들이 몇 개인지 */
	int countActiveStyles(List<String> styleCodes);


	/** 회원 체형 (없으면 null) */
	MemberBody findBody(String memberId);

	/** 회원의 지금 등급 */
	MemberGrade findGradeOf(String memberId);

	/** 사용 중인 등급 (낮은 등급부터) */
	List<MemberGrade> findActiveGrades();
}
