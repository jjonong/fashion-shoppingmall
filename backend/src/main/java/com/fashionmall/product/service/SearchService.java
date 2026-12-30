package com.fashionmall.product.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.product.dto.CategoryCount;
import com.fashionmall.product.dto.ProductListPage;
import com.fashionmall.product.dto.ProductSearch;
import com.fashionmall.product.mapper.SearchMapper;

/**
 * 상품 검색.
 * <ul>
 * <li>검색어는 공백을 하나로·앞뒤 공백 제거·영문 소문자로 맞춘 값(검색 기록에도 이 값)</li>
 * <li>찾는 곳: 상품 이름·브랜드 이름(영문·한글)·카테고리(상위 포함)·소재·컬러, 낱말마다 그중 하나에 있어야 함</li>
 * <li>검색 1번 = 검색 기록 1행(새로 검색했을 때만, 정렬·쪽을 바꿀 때는 남기지 않음). 회원·비회원 모두, 비회원은 브라우저 방문자 키</li>
 * <li>연관 검색어는 연관 검색어 표(매일 배치가 다시 셈), 인기 검색어는 표 없이 최근 검색 기록 집계</li>
 * </ul>
 */
@Service
public class SearchService {

	public static final int MAX_KEYWORD = 50; // 화면 입력 한도 (컬럼은 100자)
	static final int RELATED_LIMIT = 10;
	static final int POPULAR_LIMIT = 10;
	static final int RECENT_LIMIT = 10;
	static final int RELATED_WINDOW_DAYS = 30;
	static final int RELATED_GAP_MINUTES = 30;
	static final int KEEP_DAYS = 90;

	private final SearchMapper searchMapper;
	private final ProductService productService;
	private final Clock clock;
	private final int relatedMinCount;
	private final int popularDays;

	public SearchService(SearchMapper searchMapper, ProductService productService, Clock clock,
			@Value("${fashionmall.search.related-min-count:5}") int relatedMinCount,
			@Value("${fashionmall.search.popular-days:30}") int popularDays) {
		this.searchMapper = searchMapper;
		this.productService = productService;
		this.clock = clock;
		this.relatedMinCount = relatedMinCount;
		this.popularDays = popularDays;
	}

	/** 검색어 정규화: 공백 정리·영문 소문자, 50자까지. 비면 null */
	public static String normalize(String q) {
		if (q == null) {
			return null;
		}
		String s = q.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
		if (s.length() > MAX_KEYWORD) {
			s = s.substring(0, MAX_KEYWORD).strip();
		}
		return s.isEmpty() ? null : s;
	}

	/**
	 * 검색 결과 (검색어가 없으면 결과 없이 인기 검색어만).
	 * @param who 누가 어디서 (검색 기록용)
	 * @param inputType TYPED/RELATED/POPULAR: 새로 검색했을 때만, null이면 기록하지 않음(정렬·쪽 바꾸기)
	 */
	@Transactional
	public Result search(ProductSearch cond, Who who, String inputType) {
		String q = normalize(cond.getQ());
		cond.setQ(q);
		if (q == null) {
			return new Result(null, null, List.of(), List.of(), popular());
		}
		ProductListPage page = productService.list(cond, who.memberId());
		if (inputType != null) {
			log(who, q, page.getTotal(), inputType);
		}
		// 거르기의 카테고리 수는 검색어로만 셈 (고른 거르기에 따라 보기가 사라지지 않게)
		ProductSearch keywordOnly = new ProductSearch();
		keywordOnly.setQ(q);
		List<CategoryCount> categories = productService.rootCategoryCounts(keywordOnly);
		// 인기 검색어는 검색어에 맞는 상품이 아예 없을 때만 (거르기 때문에 0개면 거르기를 풀면 됨)
		return new Result(q, page, categories, searchMapper.findRelated(q, relatedMinCount, RELATED_LIMIT),
				categories.isEmpty() ? popular() : List.of());
	}

	private void log(Who who, String q, int total, String inputType) {
		LocalDateTime now = LocalDateTime.now(clock);
		String type = List.of("TYPED", "RELATED", "POPULAR").contains(inputType) ? inputType : "TYPED";
		String actor = who.memberId() != null ? who.memberId() : "GUEST";
		try {
			searchMapper.insertLog(who.visitorKey(), who.memberId(), q, total, type, who.channel(), actor, now);
		} catch (DuplicateKeyException e) { // 같은 방문자의 검색이 동시에: 번호를 다시 받아 한 번 더
			searchMapper.insertLog(who.visitorKey(), who.memberId(), q, total, type, who.channel(), actor, now);
		}
	}

	/** 검색창 아래: 최근 검색어 + 인기 검색어 */
	public Suggest suggest(String memberId, String visitorKey) {
		List<String> recent = memberId == null && visitorKey == null ? List.of()
				: searchMapper.findRecent(memberId, visitorKey, RECENT_LIMIT);
		return new Suggest(recent, popular());
	}

	/** 최근 검색어 지우기 (keyword가 null이면 모두) */
	@Transactional
	public Suggest deleteRecent(String memberId, String visitorKey, String keyword) {
		if (memberId != null || visitorKey != null) {
			searchMapper.deleteRecent(memberId, visitorKey, keyword == null ? null : normalize(keyword));
		}
		return suggest(memberId, visitorKey);
	}

	public List<String> popular() {
		return searchMapper.findPopular(LocalDateTime.now(clock).minusDays(popularDays), POPULAR_LIMIT);
	}

	/** 연관 검색어 다시 계산 (now 기준 최근 30일) */
	@Transactional(propagation = Propagation.REQUIRED)
	public void recomputeRelated(LocalDateTime now) {
		LocalDateTime since = now.minusDays(RELATED_WINDOW_DAYS);
		searchMapper.upsertRelated(since, now, RELATED_GAP_MINUTES);
		searchMapper.zeroStaleRelated(since, now, RELATED_GAP_MINUTES);
		searchMapper.deleteStaleRelated(since, now, RELATED_GAP_MINUTES);
	}

	/** 보관 기간(90일)이 지난 검색 기록 지우기 */
	@Transactional
	public int deleteOldLogs() {
		return searchMapper.deleteOld(LocalDateTime.now(clock).minusDays(KEEP_DAYS));
	}

	/** 검색한 사람 (visitorKey: 브라우저 쿠키 UUID) */
	public record Who(String memberId, String visitorKey, String channel) {
	}

	/** @param categories 검색어에 맞는 상품의 대분류별 수 (거르기) @param popular 결과가 없을 때 보여 줄 인기 검색어 */
	public record Result(String keyword, ProductListPage page, List<CategoryCount> categories, List<String> related, List<String> popular) {
	}

	public record Suggest(List<String> recent, List<String> popular) {
	}

}
