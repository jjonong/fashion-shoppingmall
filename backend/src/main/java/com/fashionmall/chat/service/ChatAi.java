package com.fashionmall.chat.service;

import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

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

	/**
	 * 정해진 모양의 답을 받는 일 (답변 초안, 리뷰 요약, 운영 비서…)
	 *
	 * @param name   기록에 남길 이름
	 * @param fields 답의 칸 이름 → JSON 스키마 (모두 필수)
	 * @param quick  짧게 생각하고 빨리 답함 (고르기만 하는 일)
	 */
	record Job(String name, String system, Map<String, Object> fields, boolean quick) {

		Job(String name, String system, Map<String, Object> fields) {
			this(name, system, fields, false);
		}
	}

	/** AI가 부를 수 있는 조회 기능. fields = 입력 칸 이름 → JSON 스키마 (모두 선택) */
	record Skill(String name, String description, Map<String, Object> fields) {
	}

	/** 앞서 주고받은 말 */
	record Said(String question, String answer) {
	}

	/**
	 * @param skills 비우면 조회 없이 한 번에 답함
	 * @param run    기능 이름과 입력 → 결과 (입력이 틀리면 error에 이유)
	 * @throws ChatAiException 답을 만들지 못함 (연습용은 늘)
	 */
	default <T> T work(Job job, List<Said> history, String input, List<Skill> skills, BiFunction<String, Map<?, ?>, Map<String, Object>> run, Class<T> type) {
		throw new ChatAiException("연습용");
	}

	default <T> T write(Job job, String input, Class<T> type) {
		return work(job, List.of(), input, List.of(), (n, in) -> Map.of(), type);
	}

	/**
	 * 사진을 보고 정해진 모양으로 답함
	 *
	 * @param photos JPEG, 순서대로 1번부터 번호를 붙여 알려 줌
	 * @throws ChatAiException 답을 만들지 못함 (연습용은 늘)
	 */
	default <T> T see(Job job, List<byte[]> photos, String input, Class<T> type) {
		throw new ChatAiException("연습용");
	}

	/** 연습용 응답인지 (화면에 표시) */
	boolean demo();
}
