package com.fashionmall.payment.pg;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import tools.jackson.databind.JsonNode;

/**
 * 토스페이먼츠 결제 API (결제위젯 시크릿 키). 결제 승인·조회·취소.
 * 인증은 Basic base64(시크릿 키 + ":"). 실패하면 토스가 주는 {code, message}를 그대로 돌려준다.
 */
@Component
public class TossPaymentsClient {

	private final RestClient client;
	private final String clientKey;

	public TossPaymentsClient(@Value("${toss.api-url}") String apiUrl,
			@Value("${toss.client-key}") String clientKey, @Value("${toss.secret-key}") String secretKey) {
		String auth = Base64.getEncoder().encodeToString((secretKey + ":").getBytes(StandardCharsets.UTF_8));
		this.client = RestClient.builder().baseUrl(apiUrl).defaultHeader("Authorization", "Basic " + auth).build();
		this.clientKey = clientKey;
	}

	/** 화면의 결제위젯이 쓰는 클라이언트 키 (공개해도 되는 값) */
	public String clientKey() {
		return clientKey;
	}

	/** 토스 응답: 성공이면 payment(결제 객체), 실패면 code·message */
	public record Result(boolean ok, JsonNode payment, String code, String message) {
		static Result fail(String code, String message) {
			return new Result(false, null, code, message);
		}
	}

	/** 결제 승인 (같은 주문 아이디로 다시 보내면 토스가 같은 결과를 줌: 멱등 키) */
	public Result confirm(String paymentKey, String orderId, long amount) {
		return call(() -> client.post().uri("/v1/payments/confirm").contentType(MediaType.APPLICATION_JSON)
				.header("Idempotency-Key", orderId)
				.body(Map.of("paymentKey", paymentKey, "orderId", orderId, "amount", amount)));
	}

	/** 결제 조회 (가상계좌 입금 알림을 받으면 토스에서 다시 확인) */
	public Result get(String paymentKey) {
		return call(() -> client.get().uri("/v1/payments/{key}", paymentKey));
	}

	/**
	 * 결제 취소 (금액을 주면 부분 취소). 같은 멱등 키로 다시 보내면 토스가 같은 결과를 줌.
	 * 응답의 cancels 마지막 항목이 이번 취소(transactionKey·canceledAt).
	 */
	public Result cancel(String paymentKey, String reason, long amount, String idempotencyKey) {
		return call(() -> client.post().uri("/v1/payments/{key}/cancel", paymentKey).contentType(MediaType.APPLICATION_JSON)
				.header("Idempotency-Key", idempotencyKey)
				.body(Map.of("cancelReason", reason, "cancelAmount", amount)));
	}

	private interface Spec {
		RestClient.RequestHeadersSpec<?> build();
	}

	private Result call(Spec spec) {
		try {
			return spec.build().exchange((req, res) -> {
				JsonNode body = res.bodyTo(JsonNode.class);
				if (res.getStatusCode().is2xxSuccessful()) {
					return new Result(true, body, null, null);
				}
				return Result.fail(text(body, "code", "UNKNOWN"), text(body, "message", "결제사 응답을 받지 못했습니다."));
			});
		} catch (RestClientException e) {
			return Result.fail("NETWORK_ERROR", "결제사와 연결하지 못했습니다. 잠시 후 다시 시도해 주세요.");
		}
	}

	private static String text(JsonNode n, String field, String fallback) {
		return n != null && n.hasNonNull(field) ? n.get(field).asString() : fallback;
	}
}
