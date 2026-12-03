package com.fashionmall.brand.domain;

import java.time.LocalDateTime;

/** [브랜드 배송 정책] brand_shipping_policy 테이블 한 행 */
public class BrandShippingPolicy {

	private String brandId; // 브랜드 아이디
	private Long baseShippingFee = 0L; // 기본 배송비 (DB 기본값)
	private Long freeShippingMinAmount; // 무료 배송 기준 금액
	private Long jejuExtraFee = 0L; // 제주 추가 배송비 (DB 기본값)
	private Long remoteExtraFee = 0L; // 도서산간 추가 배송비 (DB 기본값)
	private Long returnShippingFee = 0L; // 반품 배송비 (DB 기본값)
	private Long exchangeShippingFee = 0L; // 교환 배송비 (DB 기본값)
	private String returnZipcode; // 반품 우편번호
	private String returnAddress1; // 반품 기본 주소
	private String returnAddress2; // 반품 상세 주소
	private String createdBy; // 등록자
	private String updatedBy; // 수정자
	private LocalDateTime createdAt; // 등록일시
	private LocalDateTime updatedAt; // 수정일시

	public String getBrandId() {
		return brandId;
	}

	public void setBrandId(String brandId) {
		this.brandId = brandId;
	}

	public Long getBaseShippingFee() {
		return baseShippingFee;
	}

	public void setBaseShippingFee(Long baseShippingFee) {
		this.baseShippingFee = baseShippingFee;
	}

	public Long getFreeShippingMinAmount() {
		return freeShippingMinAmount;
	}

	public void setFreeShippingMinAmount(Long freeShippingMinAmount) {
		this.freeShippingMinAmount = freeShippingMinAmount;
	}

	public Long getJejuExtraFee() {
		return jejuExtraFee;
	}

	public void setJejuExtraFee(Long jejuExtraFee) {
		this.jejuExtraFee = jejuExtraFee;
	}

	public Long getRemoteExtraFee() {
		return remoteExtraFee;
	}

	public void setRemoteExtraFee(Long remoteExtraFee) {
		this.remoteExtraFee = remoteExtraFee;
	}

	public Long getReturnShippingFee() {
		return returnShippingFee;
	}

	public void setReturnShippingFee(Long returnShippingFee) {
		this.returnShippingFee = returnShippingFee;
	}

	public Long getExchangeShippingFee() {
		return exchangeShippingFee;
	}

	public void setExchangeShippingFee(Long exchangeShippingFee) {
		this.exchangeShippingFee = exchangeShippingFee;
	}

	public String getReturnZipcode() {
		return returnZipcode;
	}

	public void setReturnZipcode(String returnZipcode) {
		this.returnZipcode = returnZipcode;
	}

	public String getReturnAddress1() {
		return returnAddress1;
	}

	public void setReturnAddress1(String returnAddress1) {
		this.returnAddress1 = returnAddress1;
	}

	public String getReturnAddress2() {
		return returnAddress2;
	}

	public void setReturnAddress2(String returnAddress2) {
		this.returnAddress2 = returnAddress2;
	}

	public String getCreatedBy() {
		return createdBy;
	}

	public void setCreatedBy(String createdBy) {
		this.createdBy = createdBy;
	}

	public String getUpdatedBy() {
		return updatedBy;
	}

	public void setUpdatedBy(String updatedBy) {
		this.updatedBy = updatedBy;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

	public LocalDateTime getUpdatedAt() {
		return updatedAt;
	}

	public void setUpdatedAt(LocalDateTime updatedAt) {
		this.updatedAt = updatedAt;
	}

}
