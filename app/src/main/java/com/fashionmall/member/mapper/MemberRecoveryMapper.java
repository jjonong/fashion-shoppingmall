package com.fashionmall.member.mapper;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.fashionmall.member.domain.MemberAccount;
import com.fashionmall.member.domain.MemberToken;

/** 아이디 찾기 · 비밀번호 재설정 */
@Mapper
public interface MemberRecoveryMapper {

	MemberAccount findByCiHash(@Param("ciHash") String ciHash);

	List<String> findProviders(@Param("memberId") String memberId);

	int deleteUnusedTokens(@Param("memberId") String memberId, @Param("type") String type);

	int insertToken(@Param("memberId") String memberId, @Param("type") String type, @Param("hash") String hash,
			@Param("expiresAt") LocalDateTime expiresAt, @Param("now") LocalDateTime now);

	MemberToken findTokenForUpdate(@Param("hash") String hash);

	MemberToken findToken(@Param("hash") String hash);

	int useToken(@Param("memberId") String memberId, @Param("tokenNo") int tokenNo, @Param("now") LocalDateTime now);

	int clearLoginLock(@Param("memberId") String memberId);

}
