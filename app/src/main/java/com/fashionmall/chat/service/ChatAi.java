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

	/** 연습용 응답인지 (화면에 표시) */
	boolean demo();
}
