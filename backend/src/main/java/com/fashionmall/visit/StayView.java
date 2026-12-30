package com.fashionmall.visit;

import java.time.LocalDate;
import java.util.List;

/** 머문 시간 통계 (조회 행 겸 화면 응답). 합계만 있어 누가 봤는지는 알 수 없음 */
public final class StayView {

	private StayView() {
	}

	/** 화면 유형 하나. 평균 = seconds ÷ views */
	public record PageRow(String pageType, String name, long views, long seconds) {
	}

	/**
	 * 상품 하나. 주문·판매 수량은 같은 기간에 결제한 것(나중에 취소·반품해도 그대로)
	 *
	 * @param options 판매 중인 옵션 수  @param soldOut 그중 품절
	 */
	public record Row(String productCode, String productName, String brandNameEn, long salePrice, long views, long seconds, int orders, long quantity,
			int options, int soldOut, int reviews, int images, int measures) {
	}

	/** @param checks 살펴볼 점 (상품 정보에서 바로 알 수 있는 것만) */
	public record Item(Row row, long avgSeconds, String imageUrl, List<String> checks) {
	}

	/**
	 * @param group     STAY = 오래 본 상품 / MISS = 관심은 높지만 판매가 적은 상품
	 * @param avgSeconds 이 범위 상품의 평균 머문 시간  @param orderRate 조회 100번당 주문 수
	 */
	public record Products(String group, String sort, LocalDate from, LocalDate to, int minViews, long avgSeconds, double orderRate, List<Item> items) {
	}

}
