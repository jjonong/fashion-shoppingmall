package com.fashionmall.brand.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.fashionmall.community.dto.QuestionView;

/** 브랜드 관리자 센터 상품 문의 화면 */
public final class PartnerQuestionView {

	private PartnerQuestionView() {
	}

	public record Row(String productCode, int questionNo, String memberId, String questionType, String questionContent, String isSecret,
			LocalDateTime createdAt, String productName, String brandNameEn, String answerContent, String answeredBy, LocalDateTime answeredAt,
			LocalDateTime answerUpdatedAt) {
	}

	public record Summary(int count, int unanswered) {
	}

	public record Answer(String content, String writer, LocalDateTime createdAt, boolean edited) {
	}

	public record Question(String productCode, int questionNo, String brandNameEn, String productName, String writer, String typeLabel, boolean secret,
			String content, LocalDateTime createdAt, Answer answer) {
	}

	public record Page(Summary summary, List<QuestionView.Option> types, int page, int totalPages, int total, List<Question> questions) {
	}
}
