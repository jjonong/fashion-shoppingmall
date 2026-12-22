package com.fashionmall.member.mapper;

import java.time.LocalDateTime;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.fashionmall.member.domain.MemberLogin;
import com.fashionmall.member.domain.MemberLoginHistory;
import com.fashionmall.member.domain.MemberSession;

/** 회원 로그인 상태·로그인 기록 (resources/mapper/member/MemberLoginMapper.xml) */
@Mapper
public interface MemberLoginMapper {

	void insertLogin(MemberLogin login);

	/** 로그인 상태 행을 잠그고 읽음(SELECT ... FOR UPDATE): 같은 회원의 동시 로그인이 실패 횟수·로그인 번호를 겹치게 쓰지 않게 */
	MemberLogin findForUpdate(String memberId);

	/** 실패 횟수·잠금 해제일시·마지막 로그인일시·휴면 예정 안내일시를 객체 값으로 갱신 */
	void updateLogin(MemberLogin login);

	/** 회원별 다음 로그인 번호(MAX+1). 로그인 상태 행을 잠근 뒤에 부름 */
	int nextLoginNo(String memberId);

	void insertHistory(MemberLoginHistory history);

	/** 회원별 다음 세션 번호(MAX+1). 로그인 상태 행을 잠근 뒤에 부름 */
	int nextSessionNo(String memberId);

	void insertSession(MemberSession session);

	/** 리프레시 토큰 검색값으로 세션을 잠그고 읽음: 같은 토큰으로 동시에 이어 가도 한 번만 바뀜 */
	MemberSession findSessionByToken(String hash);

	int rotateSession(MemberSession session);

	int revokeSession(@Param("memberId") String memberId, @Param("sessionNo") int sessionNo, @Param("now") LocalDateTime now,
			@Param("actor") String actor);

}
