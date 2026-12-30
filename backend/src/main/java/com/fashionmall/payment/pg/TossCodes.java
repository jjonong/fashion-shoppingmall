package com.fashionmall.payment.pg;

import java.util.Map;

/**
 * 토스페이먼츠 값 ↔ 우리 코드.
 * <ul>
 * <li>결제 수단: 결제위젯이 고른 값(CARD/TRANSFER/VIRTUAL_ACCOUNT/MOBILE_PHONE, 간편결제는 CARD + easyPay)과
 * 승인 응답의 method(카드/간편결제/가상계좌/계좌이체/휴대폰) → 공통 코드 PAY_METHOD
 * <li>간편결제: TOSSPAY 같은 요청 코드 또는 "토스페이" 같은 이름 → 공통 코드 EASY_PAY_PROVIDER (목록에 없는 페이는 null)
 * <li>은행: 토스 2자리 → 금융결제원 3자리 (공통 코드 BANK_CODE)
 * <li>카드사: 토스 카드사 코드(2자리)를 그대로 저장하고(공통 코드 CARD_COMPANY_CODE는 PG 코드표) 화면 이름만 바꿈
 * </ul>
 */
public final class TossCodes {

	private TossCodes() {
	}

	private static final Map<String, String> EASY_PAY = Map.ofEntries(
			Map.entry("TOSSPAY", "TOSSPAY"), Map.entry("토스페이", "TOSSPAY"),
			Map.entry("KAKAOPAY", "KAKAOPAY"), Map.entry("카카오페이", "KAKAOPAY"),
			Map.entry("NAVERPAY", "NAVERPAY"), Map.entry("네이버페이", "NAVERPAY"),
			Map.entry("PAYCO", "PAYCO"), Map.entry("페이코", "PAYCO"),
			Map.entry("SAMSUNGPAY", "SAMSUNGPAY"), Map.entry("삼성페이", "SAMSUNGPAY"),
			Map.entry("SSG", "SSGPAY"), Map.entry("SSGPAY", "SSGPAY"), Map.entry("SSG페이", "SSGPAY"),
			Map.entry("SMILEPAY", "SMILEPAY"), Map.entry("스마일페이", "SMILEPAY"));

	public static final Map<String, String> EASY_PAY_NAMES = Map.of("NAVERPAY", "네이버페이", "SSGPAY", "SSG페이", "SMILEPAY",
			"스마일페이", "KAKAOPAY", "카카오페이", "TOSSPAY", "토스페이", "SAMSUNGPAY", "삼성페이", "PAYCO", "페이코");

	public static final Map<String, String> PAY_METHOD_NAMES = Map.of("CARD", "신용·체크카드", "EASY_PAY", "간편결제",
			"VIRTUAL_ACCOUNT", "가상계좌", "BANK_TRANSFER", "실시간 계좌이체", "MOBILE", "휴대폰");

	/** 토스 은행 코드(2자리) → 금융결제원 3자리 */
	private static final Map<String, String> BANK = Map.ofEntries(Map.entry("39", "039"), Map.entry("34", "034"),
			Map.entry("06", "004"), Map.entry("03", "003"), Map.entry("11", "011"), Map.entry("31", "031"),
			Map.entry("32", "032"), Map.entry("07", "007"), Map.entry("88", "088"), Map.entry("20", "020"),
			Map.entry("71", "071"), Map.entry("37", "037"), Map.entry("81", "081"), Map.entry("90", "090"),
			Map.entry("92", "092"), Map.entry("89", "089"), Map.entry("23", "023"), Map.entry("27", "027"),
			Map.entry("45", "045"), Map.entry("48", "048"), Map.entry("02", "002"), Map.entry("12", "012"));

	public static final Map<String, String> BANK_NAMES = Map.ofEntries(Map.entry("039", "경남은행"), Map.entry("034", "광주은행"),
			Map.entry("004", "KB국민은행"), Map.entry("003", "IBK기업은행"), Map.entry("011", "NH농협은행"),
			Map.entry("031", "iM뱅크"), Map.entry("032", "부산은행"), Map.entry("007", "Sh수협은행"),
			Map.entry("088", "신한은행"), Map.entry("020", "우리은행"), Map.entry("071", "우체국"), Map.entry("037", "전북은행"),
			Map.entry("081", "하나은행"), Map.entry("090", "카카오뱅크"), Map.entry("092", "토스뱅크"), Map.entry("089", "케이뱅크"),
			Map.entry("023", "SC제일은행"), Map.entry("027", "씨티은행"), Map.entry("045", "새마을금고"), Map.entry("048", "신협"),
			Map.entry("002", "KDB산업은행"), Map.entry("012", "지역농축협"));

	/** 카드사 이름 (토스 2자리 코드 + 기초 데이터의 영문 코드) */
	private static final Map<String, String> CARD_NAMES = Map.ofEntries(Map.entry("41", "신한카드"), Map.entry("11", "KB국민카드"),
			Map.entry("51", "삼성카드"), Map.entry("61", "현대카드"), Map.entry("71", "롯데카드"), Map.entry("21", "하나카드"),
			Map.entry("31", "BC카드"), Map.entry("33", "우리카드"), Map.entry("W1", "우리카드"), Map.entry("91", "NH농협카드"),
			Map.entry("36", "씨티카드"), Map.entry("15", "카카오뱅크"), Map.entry("24", "토스뱅크"), Map.entry("3A", "케이뱅크"),
			Map.entry("46", "광주카드"), Map.entry("35", "전북카드"), Map.entry("42", "제주카드"), Map.entry("3K", "기업BC"),
			Map.entry("30", "KDB산업카드"), Map.entry("4V", "VISA"), Map.entry("4M", "MASTER"), Map.entry("3C", "유니온페이"),
			Map.entry("7A", "AMEX"), Map.entry("4J", "JCB"), Map.entry("SHINHAN", "신한카드"), Map.entry("KOOKMIN", "KB국민카드"),
			Map.entry("HYUNDAI", "현대카드"), Map.entry("SAMSUNG", "삼성카드"), Map.entry("LOTTE", "롯데카드"), Map.entry("HANA", "하나카드"),
			Map.entry("BC", "BC카드"), Map.entry("WOORI", "우리카드"), Map.entry("NH", "NH농협카드"));

	/** 결제위젯에서 고른 결제 수단 → [결제 수단, 간편결제 종류] */
	public static String[] fromWidget(String method, String easyPay) {
		String provider = easyPay == null ? null : EASY_PAY.get(easyPay.toUpperCase());
		if (provider != null) {
			return new String[] { "EASY_PAY", provider };
		}
		String m = method == null ? "" : method.toUpperCase();
		return new String[] { switch (m) {
		case "TRANSFER" -> "BANK_TRANSFER";
		case "VIRTUAL_ACCOUNT" -> "VIRTUAL_ACCOUNT";
		case "MOBILE_PHONE" -> "MOBILE";
		default -> "CARD"; // CARD·KEYIN(카드 번호 입력)·해외 간편결제 등은 카드로
		}, null };
	}

	/** 승인 응답의 method·easyPay.provider → [결제 수단, 간편결제 종류] (모르는 값은 null) */
	public static String[] fromResponse(String method, String easyPayProvider) {
		String provider = easyPayProvider == null ? null : EASY_PAY.get(easyPayProvider.toUpperCase());
		if (provider != null) {
			return new String[] { "EASY_PAY", provider };
		}
		String m = method == null ? "" : method;
		String code = switch (m) {
		case "카드", "CARD" -> "CARD";
		case "가상계좌", "VIRTUAL_ACCOUNT" -> "VIRTUAL_ACCOUNT";
		case "계좌이체", "TRANSFER" -> "BANK_TRANSFER";
		case "휴대폰", "MOBILE_PHONE" -> "MOBILE";
		default -> null; // 간편결제인데 목록에 없는 페이(애플페이 등)면 카드로 둠(카드 정보가 함께 옴)
		};
		return new String[] { code, null };
	}

	public static String bank(String tossCode) {
		if (tossCode == null) {
			return null;
		}
		return tossCode.length() == 3 ? tossCode : BANK.get(tossCode);
	}

	public static String bankName(String code) {
		return code == null ? null : BANK_NAMES.getOrDefault(code, code);
	}

	public static String cardName(String code) {
		return code == null ? null : CARD_NAMES.getOrDefault(code, "카드사 " + code);
	}
}
