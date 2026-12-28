package com.fashionmall.chat.service;

import java.util.List;

import com.fashionmall.chat.dto.ChatTurn;

/** 쇼핑 도우미의 답을 만드는 쪽. 실제 AI({@link ClaudeChatAi})와 요금이 들지 않는 연습용({@link DemoChatAi})을 설정으로 바꿔 끼움 */
public interface ChatAi {

	/** @param productCodes 답과 함께 보여 줄 상품 코드 (서버가 DB에서 다시 확인하고 보여 줌) */
	record Answer(String text, List<String> productCodes) {
	}

	/**
	 * @param history 앞서 주고받은 대화 (오래된 순)
	 * @param now     지금 질문 (answer는 비어 있음)
	 * @throws ChatAiException 답을 만들지 못함
	 */
	Answer answer(List<ChatTurn> history, ChatTurn now, ChatTools tools);

	/** 추천에 쓰는 상품 정보. similar = 본 상품과 비슷한 후보인지(아니면 다른 품목) */
	record Item(String productCode, String brand, String name, String category, long price, boolean similar) {
	}

	record Pick(String productCode, String reason) {
	}

	/**
	 * 최근 본 상품을 보고 후보에서 고름. 연습용은 고르지 않음(빈 목록)
	 *
	 * @throws ChatAiException 고르지 못함
	 */
	default List<Pick> pick(List<Item> seen, List<Item> candidates, int count) {
		return List.of();
	}

	/** 연습용 응답인지 (화면에 표시) */
	boolean demo();
}
