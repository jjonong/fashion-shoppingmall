package com.fashionmall.benefit.dto;

import java.time.LocalDateTime;

import com.fashionmall.product.dto.ProductCard;

/** 찜한 상품: 상품 카드 + 찜 당시 판매가·판매 상태 */
public class LikedProduct extends ProductCard {

	private long likedPrice; // 찜 당시 판매가
	private LocalDateTime likedAt;
	private String saleState; // ON_SALE / ENDED / HIDDEN(판매 중지·검수 전·브랜드 운영 중 아님)
	private boolean soldOut; // 판매 중 옵션에 재고가 없음

	/** 찜한 뒤 내린 금액 (오르거나 같으면 0) */
	public long getPriceDrop() {
		return Math.max(0, likedPrice - getSalePrice());
	}

	public long getLikedPrice() {
		return likedPrice;
	}

	public void setLikedPrice(long likedPrice) {
		this.likedPrice = likedPrice;
	}

	public LocalDateTime getLikedAt() {
		return likedAt;
	}

	public void setLikedAt(LocalDateTime likedAt) {
		this.likedAt = likedAt;
	}

	public String getSaleState() {
		return saleState;
	}

	public void setSaleState(String saleState) {
		this.saleState = saleState;
	}

	public boolean isSoldOut() {
		return soldOut;
	}

	public void setSoldOut(boolean soldOut) {
		this.soldOut = soldOut;
	}
}
