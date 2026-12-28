package com.fashionmall.admin.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.fashionmall.community.dto.QuestionView;

/** 운영자 상품 문의 관리 화면 */
public final class AdminQuestionView {

	private AdminQuestionView() {
	}

	public record Row(String productCode, int questionNo, String memberId, String productName, String brandNameEn, String questionType,
			String questionContent, String isSecret, String status, String hideReason, LocalDateTime hiddenAt, String updatedBy, LocalDateTime createdAt,
			String answer) {
	}

	/** memberId는 회원 조회 권한이 있을 때만 (없으면 null, writer는 가린 아이디) */
	public record Item(String productCode, int questionNo, String writer, String memberId, String productName, String brandNameEn, String typeLabel,
			String content, boolean secret, String status, String hideReason, LocalDateTime hiddenAt, String hiddenBy, LocalDateTime createdAt,
			String answer) {
	}

	public record Page(List<Item> questions, List<QuestionView.Option> types, int total, int page, int pages) {
	}
}
