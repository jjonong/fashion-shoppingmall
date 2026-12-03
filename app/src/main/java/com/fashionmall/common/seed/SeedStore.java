package com.fashionmall.common.seed;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.json.JsonMapper;

/**
 * 기초 데이터(docs/seed/*.json) 저장소.
 * <p>
 * DB 접근 방식(MyBatis·JPA)을 정하기 전까지 화면이 이 데이터를 읽는다. 각 영역의 Seed*Repository만 이 클래스를 쓰고,
 * 나중에 DB로 바꿀 때는 Seed*Repository 대신 DB 구현을 넣으면 서비스·화면은 그대로다.
 * 행은 테이블별 목록이고, 컬럼 이름(snake_case)을 도메인 클래스 필드(camelCase)로 바꿔 돌려준다.
 */
@Component
public class SeedStore {

	/** 기초 데이터의 일시 "2026-09-01 10:00:00" → Java가 읽는 ISO 형식 "2026-09-01T10:00:00" */
	private static final Pattern DATETIME = Pattern.compile("^\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}$");

	private final JsonMapper mapper = JsonMapper.builder()
			.propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
			.disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
			.build();

	private final Map<String, List<Map<String, Object>>> tables = new LinkedHashMap<>();
	private final Map<String, List<?>> cache = new ConcurrentHashMap<>();

	public SeedStore() throws IOException {
		Resource[] files = new PathMatchingResourcePatternResolver().getResources("classpath:seed/*.json");
		for (Resource file : files) {
			try (InputStream in = file.getInputStream()) {
				JsonNode root = mapper.readTree(in);
				for (Map.Entry<String, JsonNode> table : root.get("tables").properties()) {
					List<Map<String, Object>> rows = new ArrayList<>();
					for (JsonNode row : table.getValue()) {
						Map<String, Object> values = new LinkedHashMap<>();
						for (Map.Entry<String, JsonNode> col : row.properties()) {
							values.put(col.getKey(), value(col.getValue()));
						}
						rows.add(values);
					}
					tables.put(table.getKey(), rows);
				}
			}
		}
		if (tables.isEmpty()) {
			throw new IllegalStateException("기초 데이터(classpath:seed/*.json)가 없습니다. pom.xml의 ../docs/seed 리소스 설정을 확인하세요.");
		}
	}

	private static Object value(JsonNode node) {
		if (node.isNull()) {
			return null;
		}
		if (node.isString()) {
			String s = node.asString();
			return DATETIME.matcher(s).matches() ? s.replace(' ', 'T') : s;
		}
		if (node.isIntegralNumber()) {
			return node.longValue();
		}
		if (node.isNumber()) {
			return node.decimalValue();
		}
		return node.asString();
	}

	/** 테이블의 모든 행 (읽기 전용 목록) */
	@SuppressWarnings("unchecked")
	public <T> List<T> rows(String table, Class<T> type) {
		return (List<T>) cache.computeIfAbsent(table + "|" + type.getName(), key -> {
			List<T> list = new ArrayList<>();
			for (Map<String, Object> row : tables.getOrDefault(table, List.of())) {
				list.add(mapper.convertValue(row, type));
			}
			return Collections.unmodifiableList(list);
		});
	}
}
