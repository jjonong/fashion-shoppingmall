package com.fashionmall.common.web;

import java.util.ArrayList;
import java.util.List;

/** 표 한 줄: 제목 + 값 (+ 보조 값, 여러 칸) */
public class Row {

	private final String label;
	private final String value;
	private final String note;
	private final List<String> cells;

	public Row(String label, String value) {
		this(label, value, null, new ArrayList<>());
	}

	public Row(String label, String value, String note) {
		this(label, value, note, new ArrayList<>());
	}

	public Row(String label, List<String> cells) {
		this(label, null, null, cells);
	}

	private Row(String label, String value, String note, List<String> cells) {
		this.label = label;
		this.value = value;
		this.note = note;
		this.cells = cells;
	}

	public String getLabel() {
		return label;
	}

	public String getValue() {
		return value;
	}

	public String getNote() {
		return note;
	}

	public List<String> getCells() {
		return cells;
	}
}
