package com.fashionmall.common.privacy;

import java.time.LocalDateTime;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 보관 기간이 지난 개인정보 파기. 한 번에 limit행까지만 (오래 잠그지 않게) */
@Mapper
public interface RetentionMapper {

	int deleteLoginHistory(@Param("before") LocalDateTime before, @Param("limit") int limit);

	int deleteBrandAccessLog(@Param("before") LocalDateTime before, @Param("limit") int limit);

	int deleteAdminAccessLog(@Param("before") LocalDateTime before, @Param("limit") int limit);

	int deleteVisits(@Param("before") java.time.LocalDate before, @Param("limit") int limit);

	int deleteAdminRoleHistory(@Param("before") LocalDateTime before, @Param("limit") int limit);

	int deleteSessions(@Param("before") LocalDateTime before, @Param("limit") int limit);

	/** 운영자·브랜드 관리자의 자동 로그인 기기 */
	int deleteAdminSessions(@Param("before") LocalDateTime before, @Param("limit") int limit);

	int deleteBrandUserSessions(@Param("before") LocalDateTime before, @Param("limit") int limit);

	int deleteTokens(@Param("before") LocalDateTime before, @Param("limit") int limit);

	int clearWithdrawnCi(@Param("before") LocalDateTime before, @Param("limit") int limit);

	int clearWithdrawText(@Param("before") LocalDateTime before, @Param("limit") int limit);

}
