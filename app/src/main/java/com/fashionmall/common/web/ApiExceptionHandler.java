package com.fashionmall.common.web;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

/** API에서 던진 상태 예외(404 등)를 {@link ApiError} JSON으로 */
@RestControllerAdvice
public class ApiExceptionHandler {

	@ExceptionHandler(ResponseStatusException.class)
	public ResponseEntity<ApiError> status(ResponseStatusException e) {
		return ResponseEntity.status(e.getStatusCode()).body(ApiError.of(e.getReason()));
	}
}
