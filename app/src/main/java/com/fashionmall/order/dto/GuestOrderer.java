package com.fashionmall.order.dto;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 휴대폰 인증을 마친 비회원 주문자 (세션에 둠).
 *
 * @param phone 휴대폰 번호 숫자만
 */
public record GuestOrderer(String name, String phone, LocalDateTime verifiedAt) implements Serializable {

	/** 인증한 뒤 이 시간 안에 주문해야 함 */
	public static final int VALID_MINUTES = 60;

	public boolean valid(LocalDateTime now) {
		return !now.isAfter(verifiedAt.plusMinutes(VALID_MINUTES));
	}
}
