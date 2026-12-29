package com.fashionmall.common.desk;

import java.util.List;

/**
 * 운영자·브랜드 관리자 대시보드에 그림으로 보여 주는 값
 *
 * @param hours 최근 4주 결제한 주문의 요일·시간대별 건수 (0인 칸은 없음)
 * @param tops 최근 30일 많이 팔린 상품 (볼 수 없는 사람에게는 null)
 * @param stocks 곧 품절될 옵션 (볼 수 없는 사람에게는 null)
 */
public record DeskCharts(List<Hour> hours, List<Top> tops, List<Stock> stocks) {

	/** @param week 0 = 월요일 … 6 = 일요일 */
	public record Hour(int week, int hour, int orders) {
	}

	public record TopRow(String productCode, String productName, String brandNameEn, long quantity, long amount) {
	}

	public record Top(TopRow row, String imageUrl) {
	}

	/** @param soldQty 최근 30일 팔린 수량 */
	public record StockRow(String productCode, int optionNo, String productName, String optionName, int stockQty, int soldQty) {
	}

	/** @param daysLeft 최근 30일처럼 팔리면 남은 날 (팔린 적이 없으면 null) */
	public record Stock(StockRow row, Integer daysLeft, String imageUrl) {
	}
}
