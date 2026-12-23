package com.fashionmall.member.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.fashionmall.member.service.MemberGradeService;
import com.fashionmall.delivery.dto.ClaimView;
import com.fashionmall.order.dto.MyOrderView;

/** 마이페이지 회원 정보 화면 (탭: 회원 정보 · 배송지 · 환불 계좌 · 체형 · 알림 설정 · 소셜 연동 · 등급) */
public final class MyInfoView {

	private MyInfoView() {
	}

	public record Code(String code, String name) {
	}

	/**
	 * @param phone 휴대폰 (가운데를 가림)
	 * @param nicknameChangeableOn 닉네임을 다시 바꿀 수 있는 날 (지금 바꿀 수 있으면 null)
	 */
	public record Account(String memberId, String memberName, String phone, LocalDate birthDate, String gender, LocalDate verifiedAt,
			String email, LocalDate emailVerifiedAt, String nickname, LocalDate nicknameChangeableOn, LocalDate joinedAt) {
	}

	/** 배송지 (본인 화면이라 고치기용 휴대폰 번호 전체도 보냄) */
	public record Address(int addressNo, String addressName, String recipientName, String phone, String phoneMasked, String zipcode,
			String address1, String address2, boolean isDefault, String deliveryRequest) {
	}

	public record Body(Integer heightCm, Integer weightKg, String topSize, String bottomSize, Integer shoeSizeMm, boolean reviewPublic) {
	}

	public record Notification(boolean sms, boolean email, boolean push, boolean nightPush, boolean likeAlert, LocalDate marketingAgreedOn) {
	}

	/** 자동 로그인 기기 */
	public record Device(int sessionNo, String deviceName, String channel, String ipAddress, LocalDateTime lastUsedAt,
			LocalDateTime createdAt, boolean current) {
	}

	public record Social(String provider, String name, boolean linked, String providerEmail, LocalDate linkedOn) {
	}

	public record Grade(String gradeCode, String gradeName, long minScore, String pointRate, String slogan, boolean current,
			List<String> benefits) {
	}

	/**
	 * @param openOrders 끝나지 않은 주문 수 (있으면 탈퇴 불가)
	 */
	public record Info(MyOrderView.Summary summary, Account account, List<Address> addresses, int maxAddresses,
			ClaimView.RefundAccount refundAccount, List<ClaimView.Code> banks, Body body, Notification notification, List<Device> devices,
			List<Social> socials, List<Grade> grades, MemberGradeService.Status gradeStatus, List<Code> withdrawReasons, int openOrders, int pointBalance) {
	}
}
