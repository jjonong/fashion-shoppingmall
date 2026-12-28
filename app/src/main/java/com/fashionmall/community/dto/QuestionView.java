package com.fashionmall.community.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 상품 문의 화면 값. 매퍼 줄(Row)은 서비스 안에서만 쓰고, 응답에는 볼 수 있는 내용만 담은 Item·Mine이 나간다 */
public final class QuestionView {

	private QuestionView() {
	}

	/** 매퍼 줄: 작성자 아이디와 비밀글 내용이 들어 있어 그대로 응답에 담지 않음 */
	public record Row(String productCode, int questionNo, String memberId, String questionType, String questionContent, String isSecret, String status,
			String hideReason, LocalDateTime createdAt, String productName, String brandNameEn, String answerContent, LocalDateTime answeredAt) {
	}

	/** 고르기 값 */
	public record Option(String code, String label) {
	}

	/** 상품 상세의 문의 한 줄. 다른 사람의 비밀글은 content·answer가 null */
	public record Item(int questionNo, String type, String typeLabel, String writer, boolean secret, boolean mine, String content, boolean answered,
			String answer, LocalDateTime answeredAt, LocalDateTime createdAt) {
	}

	/** @param count 거르기 전 게시 중인 문의 수 */
	public record Page(int count, int total, int page, int totalPages, List<Option> types, List<Item> items) {
	}

	/** 내가 쓴 문의. editable: 게시 중이고 아직 답변이 없음 */
	public record Mine(String productCode, int questionNo, String productName, String brandNameEn, String imageUrl, String type, String typeLabel,
			String content, boolean secret, String status, String hideReason, String answer, LocalDateTime answeredAt, LocalDateTime createdAt,
			boolean editable) {
	}

	public record MinePage(Object summary, int total, int page, int totalPages, List<Option> types, List<Mine> items) {
	}

	/** 쓰기·고치기 입력 */
	public record Input(String type, String content, Boolean secret) {
	}
}
