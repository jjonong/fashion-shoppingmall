package com.fashionmall.benefit.dto;

import java.time.LocalDateTime;

/**
 * 내 재입고 알림 신청 (열 순서 = 생성자 순서)
 *
 * @param notifiedAt 알림 보낸 시각 (NULL이면 대기 중)
 * @param saleState ON_SALE / ENDED / HIDDEN
 */
public record RestockAlertRow(String productCode, int optionNo, String productName, String brandNameEn, String brandColorName,
		String sizeLabel, int stockQty, String optionStatus, LocalDateTime notifiedAt, LocalDateTime createdAt, String saleState) {
}
