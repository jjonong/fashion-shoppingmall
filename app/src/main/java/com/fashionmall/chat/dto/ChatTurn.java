package com.fashionmall.chat.dto;

import java.io.Serializable;
import java.util.List;

/**
 * 쇼핑 도우미와 주고받은 한 번 (세션에만 둠, DB에 남기지 않음).
 *
 * @param pageProduct 물어볼 때 보고 있던 상품 코드 (상품 상세가 아니면 null)
 * @param shown       답과 함께 보여 준 상품 (다음 질문의 "두 번째 거"를 알아듣게)
 */
public record ChatTurn(String question, String pageProduct, String answer, List<Shown> shown) implements Serializable {

	public record Shown(String productCode, String productName) implements Serializable {
	}
}
