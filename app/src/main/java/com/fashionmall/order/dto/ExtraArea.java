package com.fashionmall.order.dto;

/** 추가 배송비 지역 (제주 JEJU / 도서산간 REMOTE) */
public class ExtraArea {

	private String areaType;
	private String areaName;

	public String getAreaType() { return areaType; }
	public void setAreaType(String areaType) { this.areaType = areaType; }
	public String getAreaName() { return areaName; }
	public void setAreaName(String areaName) { this.areaName = areaName; }
}
