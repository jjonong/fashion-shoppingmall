package com.fashionmall.common.photo;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 예시 사진(docs/demo-photos.json, Unsplash).
 * <p>
 * 기초 데이터의 이미지 주소(cdn.example.com)는 가짜라 화면에서는 상품 코드별 예시 사진으로 바꿔 보여 준다.
 * 실제 이미지 서버를 붙이면 이 클래스 대신 저장된 주소를 그대로 쓴다.
 * 사진을 쓴 작가는 요청마다 모아 화면 아래에 표기한다(요청 속성 {@value #CREDITS}).
 */
@Component
public class DemoPhotos {

	public static final String CREDITS = "photoCredits";

	/** 사진 한 장: Unsplash 사진 아이디와 작가, 잘라 쓸 범위(원본 픽셀 x,y,폭,높이, 없으면 null) */
	public record Photo(String id, String who, String rect) {
	}

	private final Map<String, List<Photo>> product = new LinkedHashMap<>();
	private final List<Photo> hero = new ArrayList<>();
	private final Photo banner;
	private final Photo review;

	public DemoPhotos() throws IOException {
		try (InputStream in = new ClassPathResource("demo-photos.json").getInputStream()) {
			JsonNode root = JsonMapper.builder().build().readTree(in);
			for (Map.Entry<String, JsonNode> e : root.get("product").properties()) {
				List<Photo> list = new ArrayList<>();
				e.getValue().forEach(n -> list.add(photo(n)));
				product.put(e.getKey(), list);
			}
			root.get("hero").forEach(n -> hero.add(photo(n)));
			banner = photo(root.get("banner"));
			review = photo(root.get("review"));
		}
	}

	private static Photo photo(JsonNode n) {
		return new Photo(n.get("id").asString(), n.get("who").asString(), n.has("rect") ? n.get("rect").asString() : null);
	}

	/** 상품의 k번째 사진 (사진 수보다 크면 처음부터 다시) */
	public String product(String productCode, int k, int w, int h) {
		List<Photo> list = product.getOrDefault(productCode, List.of(banner));
		return url(list.get(Math.floorMod(k, list.size())), w, h);
	}

	public int productCount(String productCode) {
		return product.getOrDefault(productCode, List.of(banner)).size();
	}

	/** 메인 슬라이드 k번째 사진 */
	public String hero(int k, int w, int h) {
		return url(hero.get(Math.floorMod(k, hero.size())), w, h);
	}

	/** 리뷰 사진: 리뷰용 사진 1장 + 그 상품 사진을 돌려 씀 */
	public String review(String productCode, int k, int w, int h) {
		List<Photo> pool = new ArrayList<>();
		pool.add(review);
		pool.addAll(product.getOrDefault(productCode, List.of()));
		return url(pool.get(Math.floorMod(k, pool.size())), w, h);
	}

	public String url(Photo p, int w, int h) {
		credit(p.who());
		return "https://images.unsplash.com/photo-" + p.id() + "?" + (p.rect() == null ? "" : "rect=" + p.rect() + "&") + "auto=format&fit=crop&q=75&w=" + w + (h > 0 ? "&h=" + h : "");
	}

	/** 이번 요청에서 쓴 사진의 작가 (화면 꼬리말 표기) */
	@SuppressWarnings("unchecked")
	public static java.util.List<String> credits() {
		RequestAttributes req = RequestContextHolder.getRequestAttributes();
		Set<String> set = req == null ? null : (Set<String>) req.getAttribute(CREDITS, RequestAttributes.SCOPE_REQUEST);
		return set == null ? java.util.List.of() : java.util.List.copyOf(set);
	}

	@SuppressWarnings("unchecked")
	private static void credit(String who) {
		RequestAttributes req = RequestContextHolder.getRequestAttributes();
		if (req == null) {
			return;
		}
		Set<String> set = (Set<String>) req.getAttribute(CREDITS, RequestAttributes.SCOPE_REQUEST);
		if (set == null) {
			set = new LinkedHashSet<>();
			req.setAttribute(CREDITS, set, RequestAttributes.SCOPE_REQUEST);
		}
		set.add(who);
	}
}
