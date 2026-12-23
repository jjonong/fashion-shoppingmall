package com.fashionmall.chat.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.fashionmall.chat.dto.ChatTurn;

/** 연습용 응답: AI를 부르지 않고(요금 없음) 질문 속 카테고리·색상·가격 낱말로 상품을 찾아 정해진 문장으로 답함. 화면에 연습용이라고 표시 */
public class DemoChatAi implements ChatAi {

	private static final Pattern MAX_PRICE = Pattern.compile("(\\d{1,4})\\s*만\\s*원?\\s*(이하|아래|안|까지|미만|이내)");

	@Override
	public boolean demo() {
		return true;
	}

	@Override
	public Answer answer(List<ChatTurn> history, ChatTurn now, ChatTools tools) {
		String q = now.question();
		if (q.matches("(?s).*(반품|교환|환불).*")) {
			return new Answer(ChatPrompt.RETURNS, List.of());
		}
		if (q.contains("배송")) {
			return new Answer(ChatPrompt.SHIPPING, List.of());
		}
		if (now.pageProduct() != null && q.contains("사이즈")) {
			Map<String, Object> p = tools.run(ChatTools.DETAIL, Map.of("product_code", now.pageProduct()));
			if (!p.containsKey("error")) {
				return new Answer(p.get("name") + "의 사이즈 평가는 " + String.valueOf(p.get("size_votes")).replaceAll("[{}]", "").replace("=", " ") + "명입니다. 상품 상세의 사이즈 정보 표와 가진 옷을 비교해 보세요.", List.of());
			}
		}
		Map<String, Object> in = new HashMap<>();
		List<String> found = new ArrayList<>();
		// 가장 아래 단계 카테고리가 맞으면 그것으로 (목록은 상위 단계가 먼저)
		tools.catalog().categories().forEach((code, path) -> {
			for (String name : path.substring(path.lastIndexOf('>') + 1).strip().split("[/·]")) {
				if (name.length() > 1 && q.contains(name.strip())) {
					in.put("category", code);
				}
			}
		});
		if (in.containsKey("category")) {
			String path = tools.catalog().categories().get(in.get("category"));
			found.add(path.substring(path.lastIndexOf('>') + 1).strip());
		}
		tools.catalog().colors().forEach((code, name) -> {
			if (!in.containsKey("colors") && q.contains(name)) {
				in.put("colors", List.of(code));
				found.add(name);
			}
		});
		Matcher m = MAX_PRICE.matcher(q);
		if (m.find()) {
			in.put("max_price", Long.parseLong(m.group(1)) * 10_000);
			found.add(m.group(1) + "만 원 이하");
		}
		List<?> products = (List<?>) tools.run(ChatTools.SEARCH, in).get("products");
		if (products == null || products.isEmpty()) {
			return new Answer("조건(" + String.join(", ", found) + ")에 맞는 상품이 지금은 없습니다. 조건을 조금 넓혀 다시 물어봐 주세요.", List.of());
		}
		List<String> codes = products.stream().limit(4).map(x -> (String) ((Map<?, ?>) x).get("product_code")).toList();
		return new Answer(found.isEmpty() ? "요즘 인기 있는 상품입니다. 품목이나 색상, 가격을 알려 주시면 더 좁혀 찾아 드립니다."
				: String.join(", ", found) + " 조건으로 인기 있는 상품을 골랐습니다.", codes);
	}
}
