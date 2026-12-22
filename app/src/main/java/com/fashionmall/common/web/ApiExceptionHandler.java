package com.fashionmall.common.web;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

/**
 * API 오류를 {@link ApiError} JSON으로 (보안 기준서 5.1·0.3 안전한 실패: 오류 원문·스택·SQL을 화면에 보내지 않음).
 * 처리하지 못한 예외는 일반 문장 + 오류 번호만 보내고, 같은 번호로 서버 로그에 스택을 남겨 찾아볼 수 있게.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

	@ExceptionHandler(ResponseStatusException.class)
	public ResponseEntity<ApiError> status(ResponseStatusException e) {
		return ResponseEntity.status(e.getStatusCode()).body(ApiError.of(e.getReason()));
	}

	/** JSON이 깨졌거나 칸 형식이 틀림 (숫자 칸에 글자 등) */
	@ExceptionHandler({ HttpMessageNotReadableException.class, TypeMismatchException.class })
	public ResponseEntity<ApiError> unreadable(Exception e) {
		return ResponseEntity.badRequest().body(ApiError.of("요청 형식이 올바르지 않습니다."));
	}

	/** 스프링이 상태를 정해 둔 예외 (없는 주소 404, 허용하지 않는 방식 405, 지원하지 않는 형식 415, 빠진 파라미터 400, 너무 큰 파일 413 등) */
	private static ResponseEntity<ApiError> framework(ErrorResponse e) {
		HttpStatusCode status = e.getStatusCode();
		String message = switch (status.value()) {
		case 404 -> "찾는 주소가 없습니다.";
		case 405 -> "허용하지 않는 요청 방식입니다.";
		case 413 -> "파일이 너무 큽니다.";
		case 415 -> "지원하지 않는 요청 형식입니다.";
		default -> status.is4xxClientError() ? "요청이 올바르지 않습니다." : "요청을 처리하지 못했습니다. 잠시 후 다시 시도해 주세요.";
		};
		return ResponseEntity.status(status).body(ApiError.of(message));
	}

	@ExceptionHandler(Exception.class)
	public ResponseEntity<ApiError> unexpected(Exception e) {
		if (e instanceof ErrorResponse er) {
			return framework(er);
		}
		String errorId = UUID.randomUUID().toString().substring(0, 8);
		log.error("처리하지 못한 오류 [{}]", errorId, e);
		return ResponseEntity.internalServerError()
				.body(ApiError.of("요청을 처리하지 못했습니다. 잠시 후 다시 시도해 주세요. (오류 번호 " + errorId + ")"));
	}
}
