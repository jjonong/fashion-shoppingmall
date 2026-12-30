package com.fashionmall.admin.dto;

import java.time.LocalDate;
import java.util.List;

import com.fashionmall.visit.StayView;

/** 운영자 통계 (조회 행 겸 화면 응답). 회원을 알 수 있는 값은 넣지 않음 */
public final class AdminStatView {

	private AdminStatView() {
	}

	/** 하루 매출: 결제한 날·환불한 날 기준. 매출액 = 결제 − 환불 */
	public record SalesDay(LocalDate date, long paid, long refund, int orders) {
	}

	/** @param net 그 달 매출액 */
	public record SalesMonth(int month, long net) {
	}

	/** @param prevNet 지난달 매출액 */
	public record Sales(String ym, List<SalesDay> days, List<SalesMonth> months, long prevNet, LocalDate today) {
	}

	public record Channel(String name, long visitors, long pageViews) {
	}

	/** @param pages 화면 유형마다 머문 시간
	 *  @param from 방문 기록이 남아 있는 가장 오래된 날 (없으면 null) */
	public record Visits(String ym, List<AdminView.DayStat> days, List<Channel> channels, List<StayView.PageRow> pages, LocalDate from, LocalDate today) {
	}

	/** 순위 한 줄. 브랜드·카테고리 순위면 코드·이름만 */
	public record Rank(String code, String name, String brandNameEn, int orders, long quantity, long amount) {
	}

	/** 장바구니·찜에 많이 담긴 상품 */
	public record Interest(String productCode, String productName, String brandNameEn, long salePrice, int members, long quantity, long stock) {
	}

	/** @param rank 판매 순위면 값, 장바구니·찜이면 null */
	public record Item(Rank rank, Interest interest, String imageUrl) {
	}

	/**
	 * 카테고리별 판매를 더 자세히
	 *
	 * @param groupName 1단계  @param name 2단계 (없으면 1단계)  @param leafName 3단계 (null이면 2단계를 모두 더한 줄, 2단계에 바로 든 상품은 2단계 이름)
	 * @param prevAmount 바로 앞 같은 길이의 기간에 팔린 금액
	 */
	public record Cat(String groupName, String name, String leafName, int orders, long quantity, long amount, long prevAmount) {
	}

	/** @param cats 카테고리 순위일 때만, 나머지는 null */
	public record Ranking(String group, LocalDate from, LocalDate to, List<Item> items, List<Cat> cats) {
	}

	/** @param results 가장 최근에 찾은 상품 수 */
	public record Keyword(String keyword, int visitors, int searches, int results) {
	}

	public record Keywords(LocalDate from, LocalDate to, List<Keyword> popular, List<Keyword> noResult) {
	}
}
