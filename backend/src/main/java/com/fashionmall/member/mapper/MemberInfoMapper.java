package com.fashionmall.member.mapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.fashionmall.member.domain.MemberAccount;
import com.fashionmall.member.domain.MemberBody;
import com.fashionmall.member.domain.MemberGradeBenefit;
import com.fashionmall.member.domain.MemberNotificationSetting;
import com.fashionmall.member.domain.MemberSession;
import com.fashionmall.member.domain.MemberSocialAccount;
import com.fashionmall.member.domain.MemberWithdrawal;

/** 회원 정보 (resources/mapper/member/MemberInfoMapper.xml) */
@Mapper
public interface MemberInfoMapper {

	/** 회원 행을 잠그고 읽음: 닉네임·비밀번호·탈퇴처럼 회원 행을 바꾸는 요청이 겹치지 않게 */
	MemberAccount lockAccount(String memberId);

	void updateNickname(@Param("memberId") String memberId, @Param("nickname") String nickname, @Param("now") LocalDateTime now);

	void updatePassword(@Param("memberId") String memberId, @Param("hash") String hash);

	void updateEmail(@Param("memberId") String memberId, @Param("email") String email, @Param("now") LocalDateTime now);

	void updatePhone(@Param("memberId") String memberId, @Param("phoneEnc") String phoneEnc, @Param("phoneHash") String phoneHash,
			@Param("ciHash") String ciHash, @Param("now") LocalDateTime now);

	boolean existsOtherCi(@Param("memberId") String memberId, @Param("ciHash") String ciHash);

	/** 바뀌기 전 비밀번호 해시 (최근 순) */
	List<String> findPasswordHistory(String memberId);

	void insertPasswordHistory(@Param("memberId") String memberId, @Param("hash") String hash);

	void deleteOldPasswordHistory(@Param("memberId") String memberId, @Param("keep") int keep);

	List<MemberSession> findActiveSessions(@Param("memberId") String memberId, @Param("now") LocalDateTime now);

	String findSessionHash(@Param("memberId") String memberId, @Param("sessionNo") int sessionNo);

	int revokeSessions(@Param("memberId") String memberId, @Param("keepNo") Integer keepNo, @Param("now") LocalDateTime now,
			@Param("actor") String actor);

	void saveBody(MemberBody body);

	void deleteBody(String memberId);

	void deleteStyles(String memberId);

	MemberNotificationSetting findNotification(String memberId);

	void updateNotification(MemberNotificationSetting setting);

	List<MemberSocialAccount> findSocials(String memberId);

	MemberSocialAccount findSocialOwner(@Param("provider") String provider, @Param("providerUserId") String providerUserId);

	void insertSocial(MemberSocialAccount social);

	int deleteSocial(@Param("memberId") String memberId, @Param("provider") String provider);

	List<MemberGradeBenefit> findGradeBenefits();

	// ---------------------------------------------------------------- 탈퇴

	int countOpenOrders(String memberId);

	Integer findPointBalance(String memberId);

	void insertPointExpire(@Param("memberId") String memberId, @Param("point") int point);

	void zeroPointRemaining(String memberId);

	void decreaseProductLikes(String memberId);

	void decreaseBrandLikes(String memberId);

	void decreaseHelpful(String memberId);

	void clearReviewBody(String memberId);

	void deleteUnusedCoupons(String memberId);

	/** 탈퇴 때 지우는 표. 자식 → 부모 순으로 선언하고 SQL 식별자에 임의 문자열을 받지 않는다. */
	enum WithdrawTable {
		PRODUCT_LIKE, BRAND_LIKE, PRODUCT_REVIEW_HELPFUL, PRODUCT_RESTOCK_ALERT,
		SEARCH_LOG, CART_ITEM, MEMBER_SESSION, MEMBER_TOKEN, MEMBER_PASSWORD_HISTORY, MEMBER_STYLE, MEMBER_TERMS_AGREEMENT,
		MEMBER_NOTIFICATION_SETTING, MEMBER_BODY, MEMBER_ADDRESS, MEMBER_REFUND_ACCOUNT, MEMBER_POINT, MEMBER_SOCIAL_ACCOUNT,
		MEMBER_LOGIN;

		public String getTableName() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	void deleteRows(@Param("table") WithdrawTable table, @Param("memberId") String memberId);

	void maskAccount(@Param("memberId") String memberId, @Param("now") LocalDateTime now);

	void insertWithdrawal(MemberWithdrawal withdrawal);

	void insertStatusHistory(@Param("memberId") String memberId, @Param("prevStatus") String prevStatus, @Param("status") String status,
			@Param("reason") String reason);
}
