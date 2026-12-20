package com.fashionmall.product.dto;

/** 옵션 한 칸(컬러 × 사이즈)의 재고 */
public class OptionCell {

	private int optionNo;
	private int colorNo;
	private int sizeNo;
	private int stockQty; // 판매 가능 재고
	private long extraPrice; // 옵션 추가 금액 (판매가에 더함)
	private boolean onSale; // 옵션 판매중(ACTIVE)이고 재고가 있음

	public int getOptionNo() {
		return optionNo;
	}

	public void setOptionNo(int optionNo) {
		this.optionNo = optionNo;
	}

	public int getColorNo() {
		return colorNo;
	}

	public void setColorNo(int colorNo) {
		this.colorNo = colorNo;
	}

	public int getSizeNo() {
		return sizeNo;
	}

	public void setSizeNo(int sizeNo) {
		this.sizeNo = sizeNo;
	}

	public long getExtraPrice() {
		return extraPrice;
	}

	public void setExtraPrice(long extraPrice) {
		this.extraPrice = extraPrice;
	}

	public int getStockQty() {
		return stockQty;
	}

	public void setStockQty(int stockQty) {
		this.stockQty = stockQty;
	}

	public boolean isOnSale() {
		return onSale;
	}

	public void setOnSale(boolean onSale) {
		this.onSale = onSale;
	}

}
