package com.fashionmall.chat.service;

/** AI가 답하지 못함 (연결 실패·한도 초과·답변 거절 등). 고객에게는 원인을 나누지 않고 한 문장으로 */
public class ChatAiException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public ChatAiException(String message) {
		super(message);
	}

	public ChatAiException(String message, Throwable cause) {
		super(message, cause);
	}
}
