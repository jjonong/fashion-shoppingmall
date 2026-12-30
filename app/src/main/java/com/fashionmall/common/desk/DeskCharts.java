package com.fashionmall.common.desk;

import java.util.List;

/**
 * 운영자·브랜드 관리자 대시보드에 그림으로 보여 주는 값
 *
 * @param hours 최근 4주 결제한 주문의 요일·시간대별 건수 (0인 칸은 없음)
 * @param tops 최근 30일 많이 팔린 상품 (볼 수 없는 사람에게는 null)
 * @param cats 최근 30일 카테고리별 판매 (볼 수 없는 사람에게는 null)
 * @param flows 최근 30일 입점사별 판매가 어디까지 갔는지 (볼 수 없는 사람에게는 null)
 * @param stocks 곧 품절될 옵션 (볼 수 없는 사람에게는 null)
 */
public record DeskCharts(List<Hour> hours, List<Top> tops, List<Cat> cats, List<Flow> flows, List<Stock> stocks) {

	/** @param week 0 = 월요일 … 6 = 일요일 */
	public record Hour(int week, int hour, int orders) {
	}

	public record TopRow(String productCode, String productName, String brandNameEn, long quantity, long amount) {
	}

	public record Top(TopRow row, String imageUrl) {
	}

	/** @param groupName 1단계 카테고리  @param name 2단계 카테고리 (없으면 1단계) */
	public record Cat(String groupName, String name, long quantity, long amount) {
	}

	/** @param own 자체 브랜드인지 (정산하지 않는 쇼핑몰 매출)  @param status 주문 상품 상태  @param fee 수수료율로 계산한 예상 수수료 */
	public record Flow(String sellerName, boolean own, String status, long amount, long fee) {
	}

	/** @param soldQty 최근 30일 팔린 수량 */
	public record StockRow(String productCode, int optionNo, String productName, String optionName, int stockQty, int soldQty) {
	}

	/** @param daysLeft 최근 30일처럼 팔리면 남은 날 (팔린 적이 없으면 null) */
	public record Stock(StockRow row, Integer daysLeft, String imageUrl) {
	}
}
