package com.fashionmall.product.dto;

import java.util.List;
import java.util.Map;

import com.fashionmall.brand.domain.Brand;
import com.fashionmall.brand.domain.BrandShippingPolicy;
import com.fashionmall.brand.domain.Seller;
import com.fashionmall.common.web.Row;
import com.fashionmall.community.dto.ReviewSection;
import com.fashionmall.product.domain.Product;
import com.fashionmall.product.domain.ProductCategory;
import com.fashionmall.product.domain.ProductColor;
import com.fashionmall.product.domain.ProductMeasureItem;
import com.fashionmall.product.domain.ProductSize;
import com.fashionmall.product.domain.ProductStat;

/** 상품 상세 화면 값 */
public class ProductDetailView {

	private Product product;
	private Brand brand;
	private Seller seller;
	private BrandShippingPolicy shipping;
	private ProductStat stat;
	private boolean liked; // 보는 회원이 찜했는지 (비회원이면 false)
	private List<ProductCategory> path; // 카테고리 경로
	private int discountRate;
	private String pointNote; // 적립 안내
	private Long pointAmount; // 적립 예정 포인트(로그인 회원만)
	private List<String> galleryThumbs;
	private List<String> galleryImages;
	private List<ProductColor> colors;
	private Map<String, String> colorHex; // 표준 색상 코드 → 색
	private List<ProductSize> sizes;
	private List<OptionCell> cells; // 컬러 × 사이즈 재고
	private int selectedColorNo; // 처음 고른 컬러
	private int selectedSizeNo; // 처음 고른 사이즈(재고 있는 첫 사이즈, 없으면 0)
	private String detailHtml; // 상세 본문(상품 상세)
	private List<ProductMeasureItem> measureItems; // 사이즈 정보 표 열
	private List<Row> sizeRows; // 사이즈 정보 표 행
	private List<Row> materials; // 소재: 부위·소재·혼용률
	private List<Row> cares; // 세탁 방법: 분류·기호
	private String careNote; // 관리 방법 문구 (고시의 취급 시 주의사항): 세탁 기호가 없는 신발·가방은 이 문구를 보여 줌
	private String noticeTypeLabel; // 고시 유형 이름
	private List<Row> noticeRows; // 상품정보제공 고시
	private List<Row> sellerRows; // 판매자 정보
	private List<Row> shippingRows; // 배송·교환/반품
	private ReviewSection reviews;
	private List<com.fashionmall.benefit.service.CouponIssueService.Offer> coupons; // 이 상품에 쓸 수 있는 내려받기 쿠폰
	private List<Integer> alertedOptions; // 보는 회원이 재입고 알림을 신청해 둔(대기 중) 옵션 번호

	public List<com.fashionmall.benefit.service.CouponIssueService.Offer> getCoupons() {
		return coupons;
	}

	public void setCoupons(List<com.fashionmall.benefit.service.CouponIssueService.Offer> coupons) {
		this.coupons = coupons;
	}

	public List<Integer> getAlertedOptions() {
		return alertedOptions;
	}

	public void setAlertedOptions(List<Integer> alertedOptions) {
		this.alertedOptions = alertedOptions;
	}

	public Product getProduct() {
		return product;
	}

	public void setProduct(Product product) {
		this.product = product;
	}

	public Brand getBrand() {
		return brand;
	}

	public void setBrand(Brand brand) {
		this.brand = brand;
	}

	public Seller getSeller() {
		return seller;
	}

	public void setSeller(Seller seller) {
		this.seller = seller;
	}

	public BrandShippingPolicy getShipping() {
		return shipping;
	}

	public void setShipping(BrandShippingPolicy shipping) {
		this.shipping = shipping;
	}

	public ProductStat getStat() {
		return stat;
	}

	public void setStat(ProductStat stat) {
		this.stat = stat;
	}

	public boolean isLiked() {
		return liked;
	}

	public void setLiked(boolean liked) {
		this.liked = liked;
	}

	public List<ProductCategory> getPath() {
		return path;
	}

	public void setPath(List<ProductCategory> path) {
		this.path = path;
	}

	public int getDiscountRate() {
		return discountRate;
	}

	public void setDiscountRate(int discountRate) {
		this.discountRate = discountRate;
	}

	public String getPointNote() {
		return pointNote;
	}

	public void setPointNote(String pointNote) {
		this.pointNote = pointNote;
	}

	public Long getPointAmount() {
		return pointAmount;
	}

	public void setPointAmount(Long pointAmount) {
		this.pointAmount = pointAmount;
	}

	public List<String> getGalleryThumbs() {
		return galleryThumbs;
	}

	public void setGalleryThumbs(List<String> galleryThumbs) {
		this.galleryThumbs = galleryThumbs;
	}

	public List<String> getGalleryImages() {
		return galleryImages;
	}

	public void setGalleryImages(List<String> galleryImages) {
		this.galleryImages = galleryImages;
	}

	public List<ProductColor> getColors() {
		return colors;
	}

	public void setColors(List<ProductColor> colors) {
		this.colors = colors;
	}

	public Map<String, String> getColorHex() {
		return colorHex;
	}

	public void setColorHex(Map<String, String> colorHex) {
		this.colorHex = colorHex;
	}

	public List<ProductSize> getSizes() {
		return sizes;
	}

	public void setSizes(List<ProductSize> sizes) {
		this.sizes = sizes;
	}

	public List<OptionCell> getCells() {
		return cells;
	}

	public void setCells(List<OptionCell> cells) {
		this.cells = cells;
	}

	public int getSelectedColorNo() {
		return selectedColorNo;
	}

	public void setSelectedColorNo(int selectedColorNo) {
		this.selectedColorNo = selectedColorNo;
	}

	public int getSelectedSizeNo() {
		return selectedSizeNo;
	}

	public void setSelectedSizeNo(int selectedSizeNo) {
		this.selectedSizeNo = selectedSizeNo;
	}

	public String getDetailHtml() {
		return detailHtml;
	}

	public void setDetailHtml(String detailHtml) {
		this.detailHtml = detailHtml;
	}

	public List<ProductMeasureItem> getMeasureItems() {
		return measureItems;
	}

	public void setMeasureItems(List<ProductMeasureItem> measureItems) {
		this.measureItems = measureItems;
	}

	public List<Row> getSizeRows() {
		return sizeRows;
	}

	public void setSizeRows(List<Row> sizeRows) {
		this.sizeRows = sizeRows;
	}

	public List<Row> getMaterials() {
		return materials;
	}

	public void setMaterials(List<Row> materials) {
		this.materials = materials;
	}

	public List<Row> getCares() {
		return cares;
	}

	public void setCares(List<Row> cares) {
		this.cares = cares;
	}

	public String getCareNote() {
		return careNote;
	}

	public void setCareNote(String careNote) {
		this.careNote = careNote;
	}

	public String getNoticeTypeLabel() {
		return noticeTypeLabel;
	}

	public void setNoticeTypeLabel(String noticeTypeLabel) {
		this.noticeTypeLabel = noticeTypeLabel;
	}

	public List<Row> getNoticeRows() {
		return noticeRows;
	}

	public void setNoticeRows(List<Row> noticeRows) {
		this.noticeRows = noticeRows;
	}

	public List<Row> getSellerRows() {
		return sellerRows;
	}

	public void setSellerRows(List<Row> sellerRows) {
		this.sellerRows = sellerRows;
	}

	public List<Row> getShippingRows() {
		return shippingRows;
	}

	public void setShippingRows(List<Row> shippingRows) {
		this.shippingRows = shippingRows;
	}

	public ReviewSection getReviews() {
		return reviews;
	}

	public void setReviews(ReviewSection reviews) {
		this.reviews = reviews;
	}

}
