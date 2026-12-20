package com.fashionmall.member.dto;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 가입 화면에서 인증번호로 확인한 이메일 (고객이 받은 인증번호를 맞힌 주소).
 *
 * @param email      인증한 이메일
 * @param verifiedAt 이메일 인증일시 (회원의 이메일 인증일시로 저장)
 */
public record VerifiedEmail(String email, LocalDateTime verifiedAt) implements Serializable {
}
