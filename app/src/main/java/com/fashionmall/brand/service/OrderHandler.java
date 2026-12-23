package com.fashionmall.brand.service;

import java.util.Set;

/**
 * 취소 신청·반품·교환을 처리하는 사람. 브랜드 관리자({@code PartnerUser}: 맡은 브랜드만)와 운영자(모든 브랜드, 사유 필수)가 같은 처리 코드를 쓴다.
 * 이력의 처리 주체 유형·등록자가 여기서 정해지고, 운영자의 접속 기록은 운영자 쪽 서비스가 남긴다.
 */
public interface OrderHandler {

	/** 등록자·수정자에 적는 값 (B:아이디 또는 A:아이디) */
	String actor();

	/** 처리 주체 유형 BRAND/ADMIN */
	String actorType();

	/** 처리할 수 있는 브랜드 */
	Set<String> brandIds();

	/** 화면의 브랜드 고르기 값: 처리할 수 있는 브랜드면 그 브랜드만, 아니면 전체 */
	default Set<String> scope(String brandId) {
		Set<String> all = brandIds();
		return brandId != null && all.contains(brandId) ? Set.of(brandId) : all;
	}

	/** 운영자가 적은 처리 사유 (브랜드 관리자는 없음) */
	default String reason() {
		return null;
	}

	/** 목록에 보이는 이름 (운영자에게는 가려서) */
	default String showName(String name) {
		return name;
	}

	/** 이력에 남길 문장: 운영자면 처리 사유를 덧붙임 */
	default String note(String text) {
		String why = reason();
		String s = why == null || text != null && text.contains(why) ? text : text == null ? why : text + " · " + why;
		return s == null || s.length() <= 200 ? s : s.substring(0, 200);
	}
}
