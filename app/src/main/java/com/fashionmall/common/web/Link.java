package com.fashionmall.common.web;

/** 화면의 링크 하나(거르기·정렬·쪽 번호·카테고리 메뉴) */
public class Link {

	private final String label;
	private final String url;
	private final boolean on; // 지금 선택된 링크
	private final int depth; // 카테고리 메뉴 들여쓰기(0부터)

	public Link(String label, String url, boolean on) {
		this(label, url, on, 0);
	}

	public Link(String label, String url, boolean on, int depth) {
		this.label = label;
		this.url = url;
		this.on = on;
		this.depth = depth;
	}

	public String getLabel() {
		return label;
	}

	public String getUrl() {
		return url;
	}

	public boolean isOn() {
		return on;
	}

	public int getDepth() {
		return depth;
	}
}
