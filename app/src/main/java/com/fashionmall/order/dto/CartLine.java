package com.fashionmall.order.dto;

/**
 * 장바구니 한 줄(옵션 하나). 매퍼가 담긴 행 + 상품·옵션의 지금 값을 채우고, 서비스가 상태·금액을 계산한다
 * (가격은 저장하지 않고 늘 현재가).
 */
public class CartLine {

	/** 줄 상태: 주문 가능 / 품절(옵션 판매 중지·재고 0) / 판매 종료(상품·브랜드가 판매 중이 아님) / 담은 수량이 재고보다 많음 */
	public enum Status {
		ON_SALE, SOLD_OUT, ENDED, OVER_STOCK
	}

	// ---- 매퍼가 채움
	private String productCode;
	private int optionNo;
	private int quantity;
	private String productName;
	private String brandId;
	private String brandNameEn;
	private String brandNameKo;
	private int colorNo;
	private int sizeNo;
	private String brandColorName;
	private String sizeLabel;
	private long listPrice; // 정가
	private long salePrice; // 판매가
	private long extraPrice; // 옵션 추가 금액
	private int stockQty;
	private boolean productOnSale; // 상품 노출·판매 중 + 브랜드 운영 중
	private boolean optionActive; // 옵션 판매 중
	private int optionCount; // 이 상품의 판매 중 옵션 수 (1개뿐이면 옵션 변경 없음)

	// ---- 서비스가 채움
	private String imageUrl;
	private Status status;
	private boolean selected; // 주문할 상품으로 골랐는지 (화면 체크박스, 저장하지 않음)
	private int maxQty; // 이 줄에 둘 수 있는 최대 수량 (10개와 재고 중 작은 수, 살 수 없으면 0)

	/** 줄 키: 상품 코드-옵션 번호 (화면의 선택·수정 대상) */
	public String getKey() {
		return productCode + "-" + optionNo;
	}

	/** 주문할 수 있는 줄 */
	public boolean isOrderable() {
		return status == Status.ON_SALE;
	}

	/** 한 개 값 = 판매가 + 추가 금액 */
	public long getUnitPrice() {
		return salePrice + extraPrice;
	}

	/** 줄 금액 = (판매가 + 추가 금액) × 수량 */
	public long getLineAmount() {
		return getUnitPrice() * quantity;
	}

	/** 정가 기준 줄 금액 (할인 전 표시용) */
	public long getListAmount() {
		return (listPrice + extraPrice) * quantity;
	}

	public String getProductCode() { return productCode; }
	public void setProductCode(String productCode) { this.productCode = productCode; }
	public int getOptionNo() { return optionNo; }
	public void setOptionNo(int optionNo) { this.optionNo = optionNo; }
	public int getQuantity() { return quantity; }
	public void setQuantity(int quantity) { this.quantity = quantity; }
	public String getProductName() { return productName; }
	public void setProductName(String productName) { this.productName = productName; }
	public String getBrandId() { return brandId; }
	public void setBrandId(String brandId) { this.brandId = brandId; }
	public String getBrandNameEn() { return brandNameEn; }
	public void setBrandNameEn(String brandNameEn) { this.brandNameEn = brandNameEn; }
	public String getBrandNameKo() { return brandNameKo; }
	public void setBrandNameKo(String brandNameKo) { this.brandNameKo = brandNameKo; }
	public int getColorNo() { return colorNo; }
	public void setColorNo(int colorNo) { this.colorNo = colorNo; }
	public int getSizeNo() { return sizeNo; }
	public void setSizeNo(int sizeNo) { this.sizeNo = sizeNo; }
	public String getBrandColorName() { return brandColorName; }
	public void setBrandColorName(String brandColorName) { this.brandColorName = brandColorName; }
	public String getSizeLabel() { return sizeLabel; }
	public void setSizeLabel(String sizeLabel) { this.sizeLabel = sizeLabel; }
	public long getListPrice() { return listPrice; }
	public void setListPrice(long listPrice) { this.listPrice = listPrice; }
	public long getSalePrice() { return salePrice; }
	public void setSalePrice(long salePrice) { this.salePrice = salePrice; }
	public long getExtraPrice() { return extraPrice; }
	public void setExtraPrice(long extraPrice) { this.extraPrice = extraPrice; }
	public int getStockQty() { return stockQty; }
	public void setStockQty(int stockQty) { this.stockQty = stockQty; }
	public boolean isProductOnSale() { return productOnSale; }
	public void setProductOnSale(boolean productOnSale) { this.productOnSale = productOnSale; }
	public boolean isOptionActive() { return optionActive; }
	public void setOptionActive(boolean optionActive) { this.optionActive = optionActive; }
	public int getOptionCount() { return optionCount; }
	public void setOptionCount(int optionCount) { this.optionCount = optionCount; }
	public String getImageUrl() { return imageUrl; }
	public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
	public Status getStatus() { return status; }
	public void setStatus(Status status) { this.status = status; }
	public boolean isSelected() { return selected; }
	public void setSelected(boolean selected) { this.selected = selected; }
	public int getMaxQty() { return maxQty; }
	public void setMaxQty(int maxQty) { this.maxQty = maxQty; }
}
