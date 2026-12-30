package com.fashionmall.admin.dto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 운영자 상품 목록·카테고리·재고·재입고 신청 (조회 행 겸 화면 응답) */
public final class AdminCatalogView {

	private AdminCatalogView() {
	}

	public record Code(String code, String name) {
	}

	/**
	 * 상품 목록 한 줄.
	 *
	 * @param state   ON_SALE 판매중 / SOLD_OUT 품절 / PAUSED 판매 중지 / ENDED 판매 종료 / INSPECT 검수 전
	 * @param stock   판매 중인 옵션의 재고 합계
	 * @param visible 지금 고객 화면에 보이는지
	 */
	public record Goods(String productCode, String productName, String brandNameEn, String categoryName, long listPrice, long salePrice,
			String state, long stock, boolean visible, LocalDateTime saleStartedAt, LocalDateTime createdAt) {
	}

	public record GoodsItem(Goods row, String imageUrl) {
	}

	/** @param counts 상태마다 개수 (검색 조건은 그대로, ALL = 전체)  @param categories 이름은 1단부터의 경로 */
	public record GoodsPage(List<GoodsItem> rows, Map<String, Integer> counts, int total, int page, int pages, List<Code> brands,
			List<Code> categories) {
	}

	/** @param soldQty 최근 30일 결제 수량, waiting = 재입고 알림을 기다리는 회원 수 */
	public record Stock(String productCode, int optionNo, String productName, String brandNameEn, String optionName, String optionStatus,
			int stockQty, int soldQty, int waiting, LocalDateTime changedAt) {
	}

	public record StockItem(Stock row, String imageUrl) {
	}

	public record StockPage(List<StockItem> rows, Map<String, Integer> counts, int total, int page, int pages, int low, List<Code> brands) {
	}

	public record StockHistory(LocalDateTime at, String changeName, int changeQty, int afterQty, String orderNo, String reason, String actorName) {
	}

	/** 옵션마다 모은 재입고 알림 신청 (누가 신청했는지는 보내지 않음) */
	public record Restock(String productCode, int optionNo, String productName, String brandNameEn, String optionName, int stockQty, int waiting,
			int notified, LocalDateTime firstWaitingAt, LocalDateTime lastNotifiedAt) {
	}

	public record RestockItem(Restock row, String imageUrl) {
	}

	public record RestockPage(List<RestockItem> rows, Map<String, Integer> counts, int total, int page, int pages) {
	}

	/** @param products 이 카테고리에 바로 등록된 상품 수, onSale = 그중 판매 중(검수 승인) */
	public record Category(String categoryCode, String parentCode, String categoryName, int depth, int sortOrder, String itemType,
			String noticeType, boolean active, int products, int onSale, String updatedBy, LocalDateTime updatedAt) {
	}

	public record CategoryPage(List<Category> categories, List<Code> noticeTypes, List<Code> itemTypes) {
	}

	/** 카테고리 추가·수정 입력. 추가할 때만 categoryCode·parentCode */
	public record CategoryBody(String categoryCode, String parentCode, String categoryName, Integer sortOrder, String noticeType, Boolean active) {
	}
}
