package com.fashionmall.common.desk;

import java.util.List;

/**
 * 이번 달 매출 목표와 달성 정도. 달성률은 저장하지 않고 화면을 열 때 계산
 *
 * @param ym 목표 월 (2026-12)
 * @param goalAmount 목표 금액 (목표가 없으면 null)
 * @param salesAmount 이번 달 1일부터 지금까지의 매출 (쇼핑몰은 결제 − 환불, 브랜드는 판매 금액). 목표를 정한 브랜드만 더함
 * @param timeRate 이번 달이 지나간 정도 (%)
 * @param forecast 지금 속도로 본 월말 예상 (초반 사흘은 들쭉날쭉해서 null)
 * @param brandCount 더한 브랜드 수 (쇼핑몰 전체면 0)
 * @param noGoalBrands 보고 있는 브랜드 중 목표가 없는 브랜드 이름
 * @param editable 목표를 정할 수 있는 사람인지
 */
public record SalesGoalView(String ym, Long goalAmount, long salesAmount, int timeRate, Long forecast, int brandCount, List<String> noGoalBrands,
		boolean editable) {

	/** 브랜드별 목표. 목표가 없으면 goalAmount가 null */
	public record BrandGoal(String brandId, String brandNameEn, Long goalAmount, long salesAmount) {
	}

	/** 목표 1행. 쇼핑몰 전체면 brandId가 null */
	public record Goal(String brandId, String goalYm, long goalAmount) {
	}

	/**
	 * 목표를 정하는 칸
	 *
	 * @param months 고칠 수 있는 달 (이번 달부터, 2026-12)
	 * @param targets 목표를 정할 대상 (쇼핑몰 전체면 하나, id가 null)
	 * @param goals 이미 정한 목표
	 */
	public record Form(List<String> months, List<Target> targets, List<Goal> goals) {
	}

	public record Target(String brandId, String name) {
	}
}
