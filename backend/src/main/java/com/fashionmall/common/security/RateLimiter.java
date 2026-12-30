package com.fashionmall.common.security;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 요청 횟수 제한 (보안 기준서 5.5 API Rate Limiting, 3.2 로그인 공격 방어).
 * 정책마다 "키(IP·아이디·주문 번호)별로 창 안에서 N번"을 슬라이딩 창으로 센다.
 * <p>
 * 서버 메모리에 두므로 서버 1대 기준이다(여러 대로 늘리면 Redis 같은 공유 저장소로 옮겨야 함). 서버를 다시 켜면 처음부터 센다.
 * 정책 값은 {@code fashionmall.rate.{정책}=횟수/분}으로 바꿀 수 있고, {@code fashionmall.rate.enabled=false}면 모두 통과(테스트).
 */
@Component
public class RateLimiter {

	/** 정책 이름 → 기본값 (횟수/분) */
	private static final Map<String, String> DEFAULTS = Map.ofEntries(
			Map.entry("login", "30/10"), // 로그인·소셜 로그인, IP
			Map.entry("guest-order", "20/10"), // 비회원 주문 조회, IP
			Map.entry("guest-order-fail", "10/10"), // 비회원 주문 조회 실패, 주문 번호
			Map.entry("reset", "10/10"), // 비밀번호 재설정 요청, IP
			Map.entry("reset-member", "3/10"), // 비밀번호 재설정 요청, 아이디
			Map.entry("verify-send", "10/10"), // 본인인증·이메일 인증번호 보내기, IP
			Map.entry("lookup", "30/10"), // 아이디 찾기·중복 확인, IP
			Map.entry("coupon", "30/1"), // 쿠폰 받기·쿠폰 번호 등록, 회원(없으면 IP)
			Map.entry("search", "120/1"), // 검색, IP
			Map.entry("guest-cart", "120/1"), // 비회원 장바구니 계산, IP
			Map.entry("chat", "20/10"), // 쇼핑 도우미 질문, 회원(없으면 IP)
			Map.entry("chat-day", "50/1440"), // 쇼핑 도우미 하루, 회원(없으면 IP)
			Map.entry("chat-total", "500/1440"), // 쇼핑 도우미 하루, 쇼핑몰 전체 (AI 요금 상한)
			Map.entry("recent", "120/1"), // 최근 본 상품·추천, IP
			Map.entry("recent-day", "50/1440"), // AI가 고르는 추천 하루, 회원(없으면 IP). 넘으면 규칙으로 고름
			Map.entry("recent-total", "500/1440"), // AI가 고르는 추천 하루, 쇼핑몰 전체 (AI 요금 상한)
			Map.entry("related-total", "300/1440"), // AI가 새로 고르는 연관 상품 하루, 쇼핑몰 전체 (상품마다 하루 한 번)
			Map.entry("taste", "30/10"), // 취향 추천, 회원(없으면 IP)
			Map.entry("taste-day", "30/1440"), // AI가 고르는 취향 추천 하루, 회원(없으면 IP). 넘으면 많이 찾은 순
			Map.entry("taste-total", "300/1440"), // AI가 고르는 취향 추천 하루, 쇼핑몰 전체 (AI 요금 상한)
			Map.entry("partner-ai", "20/10"), // AI 초안(답변·답글·상품 설명), 브랜드 관리자
			Map.entry("partner-ai-day", "100/1440"), // AI 초안 하루, 브랜드 관리자
			Map.entry("partner-ai-total", "300/1440"), // AI 초안 하루, 쇼핑몰 전체 (AI 요금 상한)
			Map.entry("admin-ai", "20/10"), // 운영 비서 질문, 운영자
			Map.entry("admin-ai-day", "100/1440"), // 운영 비서 하루, 운영자
			Map.entry("admin-ai-total", "300/1440"), // 운영 비서 하루, 전체 (AI 요금 상한)
			Map.entry("inspect-ai", "60/10"), // 상품 검수의 AI 확인, 운영자
			Map.entry("inspect-ai-day", "200/1440"), // AI 확인 하루, 운영자 (이미 본 상품은 세지 않음)
			Map.entry("inspect-ai-total", "300/1440"), // AI 확인 하루, 전체 (AI 요금 상한)
			Map.entry("summary-total", "200/1440"), // AI가 새로 만드는 리뷰 요약 하루, 쇼핑몰 전체 (AI 요금 상한)
			Map.entry("order", "10/10"), // 결제하기(주문 생성, 재고 차감), 회원
			Map.entry("payment", "30/10"), // 다시 결제·결제 승인, 회원
			Map.entry("claim", "20/10"), // 반품·교환·취소 신청, 회원
			Map.entry("review-upload", "20/10"), // 리뷰 쓰기·고치기(사진), 회원
			Map.entry("question", "20/10"), // 상품 문의 쓰기·고치기, 회원
			Map.entry("partner-upload", "200/10"), // 상품 사진 올리기, 브랜드 관리자
			Map.entry("admin-upload", "60/10"), // 브랜드 로고 올리기, 운영자
			Map.entry("admin-unmask", "30/10"), // 회원 개인정보 가림 해제, 운영자
			Map.entry("password", "10/10")); // 비밀번호 변경·탈퇴 때 지금 비밀번호 확인, 회원

	public record Policy(String name, int limit, Duration window) {
	}

	private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();
	private final Map<String, Policy> policies = new ConcurrentHashMap<>();
	private final Environment env;
	private final Clock clock;
	private final boolean enabled;

	public RateLimiter(Environment env, Clock clock, @Value("${fashionmall.rate.enabled:true}") boolean enabled) {
		this.env = env;
		this.clock = clock;
		this.enabled = enabled;
	}

	public Policy policy(String name) {
		return policies.computeIfAbsent(name, n -> {
			String v = env.getProperty("fashionmall.rate." + n, DEFAULTS.get(n));
			if (v == null) {
				throw new IllegalArgumentException("없는 요청 제한 정책: " + n);
			}
			String[] p = v.split("/");
			return new Policy(n, Integer.parseInt(p[0].trim()), Duration.ofMinutes(Long.parseLong(p[1].trim())));
		});
	}

	/** 한 번 세고, 허용이면 0 · 넘었으면 다시 시도할 수 있을 때까지 남은 초(이번 요청은 세지 않음) */
	public long acquire(String policyName, String key) {
		return check(policy(policyName), key, true);
	}

	/** 세지 않고 지금 막혀 있는지만: 막혔으면 남은 초, 아니면 0 (실패만 세는 정책용) */
	public long blockedFor(String policyName, String key) {
		return check(policy(policyName), key, false);
	}

	/** 실패 한 번 기록 (실패만 세는 정책) */
	public void record(String policyName, String key) {
		if (!enabled) {
			return;
		}
		Deque<Long> q = hits.computeIfAbsent(policyName + "|" + key, k -> new ArrayDeque<>());
		synchronized (q) {
			q.addLast(clock.millis());
		}
	}

	private long check(Policy p, String key, boolean count) {
		if (!enabled) {
			return 0;
		}
		long now = clock.millis();
		long windowMs = p.window().toMillis();
		Deque<Long> q = hits.computeIfAbsent(p.name() + "|" + key, k -> new ArrayDeque<>());
		synchronized (q) {
			while (!q.isEmpty() && q.peekFirst() <= now - windowMs) {
				q.pollFirst();
			}
			if (q.size() >= p.limit()) {
				return Math.max(1, (q.peekFirst() + windowMs - now + 999) / 1000);
			}
			if (count) {
				q.addLast(now);
			}
			return 0;
		}
	}

	/** 화면에 보일 문장 */
	public static String message(long retryAfterSeconds) {
		String wait = retryAfterSeconds < 60 ? retryAfterSeconds + "초" : ((retryAfterSeconds + 59) / 60) + "분";
		return "요청이 너무 많습니다. " + wait + " 뒤에 다시 시도해 주세요.";
	}

	/** 창이 지난 기록 정리 (가장 긴 창 기준) */
	@Scheduled(fixedDelay = 60_000)
	void cleanup() {
		long now = clock.millis();
		hits.entrySet().removeIf(e -> {
			Deque<Long> q = e.getValue();
			synchronized (q) {
				String name = e.getKey().substring(0, e.getKey().indexOf('|'));
				long windowMs = policy(name).window().toMillis();
				while (!q.isEmpty() && q.peekFirst() <= now - windowMs) {
					q.pollFirst();
				}
				return q.isEmpty();
			}
		});
	}

}
