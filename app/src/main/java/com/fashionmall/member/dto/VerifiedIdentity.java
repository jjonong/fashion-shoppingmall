package com.fashionmall.member.dto;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 휴대폰 본인인증 결과 (본인확인기관이 돌려준 값, 고객이 직접 입력하지 않음).
 * 실제 본인인증 연동(PASS 등)은 프론트 단계에서 붙이고, 그 결과를 이 모양으로 가입에 넘긴다.
 *
 * @param name 이름(실명)
 * @param phone 휴대폰 번호(숫자만 또는 하이픈 포함)
 * @param birthDate 생년월일
 * @param gender 성별 F/M
 * @param ci 연계정보(같은 사람이면 어느 사이트든 같은 값)
 * @param verifiedAt 본인인증일시
 */
public record VerifiedIdentity(String name, String phone, LocalDate birthDate, String gender, String ci,
		LocalDateTime verifiedAt) implements Serializable {
}
