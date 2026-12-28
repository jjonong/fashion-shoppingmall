package com.fashionmall.chat.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.fashionmall.common.security.RateLimiter;
import com.fashionmall.community.dto.ReviewView;
import com.fashionmall.community.service.ReviewService;
import com.fashionmall.product.mapper.ProductMapper;

/**
 * 상품 상세의 리뷰 요약. 공개된 리뷰의 글과 별점만 보내고(작성자·체형은 보내지 않음), 리뷰가 바뀌기 전까지 만든 요약을 다시 쓴다(서버 메모리).
 * AI가 꺼졌거나 실패하면 요약 없이 리뷰만 보인다.
 */
@Service
public class ReviewSummaryService {

	private static final Logger log = LoggerFactory.getLogger(ReviewSummaryService.class);

	/** 이보다 적으면 직접 읽는 편이 빨라 요약하지 않음 */
	public static final int MIN_REVIEWS = 3;
	private static final int MAX_REVIEWS = 40;
	private static final int CACHE_SIZE = 500;
	/** 실패했을 때 다시 해 보기까지 */
	private static final Duration RETRY = Duration.ofMinutes(10);

	/** @param count 요약에 쓴 리뷰 수 */
	public record Summary(int count, String summary, List<String> good, List<String> care) {
	}

	record SummaryJson(String summary, List<String> good, List<String> care) {
	}

	/** @param reviews 요약할 때의 리뷰 내용 (달라지면 다시 만듦), summary = null이면 실패 */
	private record Cached(int reviews, Summary summary, Instant until) {
	}

	private static final Map<String, Object> PHRASES = Map.of("type", "array", "items", Map.of("type", "string"));
	private static final ChatAi.Job JOB = new ChatAi.Job("리뷰 요약", ChatPrompt.REVIEWS,
			Map.of("summary", Map.of("type", "string"), "good", PHRASES, "care", PHRASES));

	private final ChatService chat;
	private final ReviewService reviewService;
	private final ProductMapper productMapper;
	private final RateLimiter limiter;
	private final Clock clock;
	private final Set<String> making = ConcurrentHashMap.newKeySet();
	private final Map<String, Cached> cache = new LinkedHashMap<>(64, 0.75f, true) {
		private static final long serialVersionUID = 1L;

		@Override
		protected boolean removeEldestEntry(Map.Entry<String, Cached> eldest) {
			return size() > CACHE_SIZE;
		}
	};

	public ReviewSummaryService(ChatService chat, ReviewService reviewService, ProductMapper productMapper, RateLimiter limiter, Clock clock) {
		this.chat = chat;
		this.reviewService = reviewService;
		this.productMapper = productMapper;
		this.limiter = limiter;
		this.clock = clock;
	}

	/** @return 요약이 없으면 null (리뷰가 적음, AI 꺼짐·실패, 다른 요청이 만드는 중) */
	public Summary summary(String productCode) {
		if (chat.ai() == null || chat.demo() || productMapper.findVisibleProduct(productCode, LocalDateTime.now(clock)) == null) {
			return null;
		}
		List<ReviewView> reviews = reviewService.section(productCode, false, false, null).getReviews();
		if (reviews.size() < MIN_REVIEWS) {
			return null;
		}
		List<String> lines = reviews.stream().limit(MAX_REVIEWS).map(v -> "별점 " + v.getReview().getRating()
				+ (v.getSizeFitLabel() == null ? "" : ", 사이즈 " + v.getSizeFitLabel()) + ": " + DraftService.clean(v.getReview().getContent(), 300)).toList();
		int hash = lines.hashCode();
		synchronized (cache) {
			Cached c = cache.get(productCode);
			if (c != null && c.reviews() == hash && (c.summary() != null || c.until().isAfter(clock.instant()))) {
				return c.summary();
			}
		}
		if (!making.add(productCode)) {
			return null; // 같은 상품을 여러 사람이 함께 열어도 한 번만
		}
		try {
			if (limiter.acquire("summary-total", "all") > 0) {
				return null;
			}
			Summary s = make(lines);
			synchronized (cache) {
				cache.put(productCode, new Cached(hash, s, clock.instant().plus(RETRY)));
			}
			return s;
		} finally {
			making.remove(productCode);
		}
	}

	private Summary make(List<String> lines) {
		try {
			SummaryJson a = chat.ai().write(JOB, "<reviews>\n" + String.join("\n", lines) + "\n</reviews>\n요약해 줘.", SummaryJson.class);
			String text = DraftService.plain(a.summary(), 200);
			if (text.isEmpty() || suspicious(text)) {
				return null;
			}
			return new Summary(lines.size(), text, phrases(a.good(), 3), phrases(a.care(), 2));
		} catch (ChatAiException e) {
			log.warn("리뷰 요약을 만들지 못함 ({})", e.getMessage());
			return null;
		}
	}

	private static List<String> phrases(List<String> in, int max) {
		return in == null ? List.of() : in.stream().filter(s -> s != null && !s.isBlank() && !suspicious(s)).map(s -> DraftService.plain(s, 40)).limit(max).toList();
	}

	/** 리뷰에 섞인 광고(주소·연락처)가 요약으로 옮겨 오면 버림 */
	private static boolean suspicious(String s) {
		return s.matches("(?is).*(https?:|www\\.|\\.com|\\.kr|@|\\d{4,}).*");
	}
}
