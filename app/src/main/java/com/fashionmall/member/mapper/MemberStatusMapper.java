package com.fashionmall.member.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 휴면 안내·전환·해제, 정지 기간 만료 (resources/mapper/member/MemberStatusMapper.xml) */
@Mapper
public interface MemberStatusMapper {

	/** 정지 기간이 끝난 회원 (기한 없는 정지는 제외) */
	List<String> findSuspensionEnded(LocalDateTime now);

	/** 마지막 로그인(한 번도 안 했으면 가입)이 이 시각 이전이고 아직 휴면 예정 안내를 하지 않은 이용 중인 회원 */
	List<String> findToNotice(LocalDateTime idleSince);

	/** 마지막 로그인이 idleSince 이전이고 휴면 예정 안내를 noticedBefore 이전에 한 이용 중인 회원 */
	List<String> findToDormant(@Param("idleSince") LocalDateTime idleSince, @Param("noticedBefore") LocalDateTime noticedBefore);

	/** 휴면 예정 안내일시 기록 (그 사이 로그인했으면 바뀐 행 0) */
	int markNotice(@Param("memberId") String memberId, @Param("idleSince") LocalDateTime idleSince, @Param("now") LocalDateTime now);

	void clearNotice(String memberId);

	/** 상태를 바꾸고 정지 종료일시를 비움 */
	int changeStatus(@Param("memberId") String memberId, @Param("from") String from, @Param("to") String to, @Param("actor") String actor);

	void insertHistory(@Param("memberId") String memberId, @Param("prevStatus") String prevStatus, @Param("status") String status,
			@Param("actorType") String actorType, @Param("reason") String reason, @Param("actor") String actor);

	/** @param until 정지 종료일시, null이면 기한 없음 */
	void suspend(@Param("memberId") String memberId, @Param("until") LocalDateTime until, @Param("actor") String actor);

	void insertSuspendHistory(@Param("memberId") String memberId, @Param("prevStatus") String prevStatus, @Param("until") LocalDateTime until,
			@Param("reason") String reason, @Param("actor") String actor);

}
