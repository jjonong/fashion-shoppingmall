package com.fashionmall.community.web;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.SessionAttribute;

import com.fashionmall.common.web.ApiError;
import com.fashionmall.common.web.PageData;
import com.fashionmall.community.dto.QuestionView;
import com.fashionmall.community.service.QuestionException;
import com.fashionmall.community.service.QuestionService;
import com.fashionmall.member.web.LoginMember;

/** 상품 문의 API: 목록은 누구나(비밀글 내용은 작성자에게만), 쓰기·고치기·지우기는 로그인 회원 본인 */
@RestController
public class QuestionApiController {

	private final QuestionService service;

	public QuestionApiController(QuestionService service) {
		this.service = service;
	}

	@GetMapping("/api/products/{productCode}/questions")
	public QuestionView.Page questions(@PathVariable String productCode, @RequestParam(required = false) String type,
			@RequestParam(defaultValue = "1") String page, @SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		return service.questions(productCode, type, number(page), login == null ? null : login.getMemberId());
	}

	@PostMapping("/api/products/{productCode}/questions")
	public ResponseEntity<?> write(@PathVariable String productCode, @RequestBody QuestionView.Input body,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		return login == null ? needLogin() : ResponseEntity.ok(Map.of("questionNo", service.write(login.getMemberId(), productCode, body)));
	}

	@GetMapping("/api/my/questions")
	public ResponseEntity<?> mine(@RequestParam(defaultValue = "1") String page,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		return login == null ? needLogin() : ResponseEntity.ok(PageData.of(service.mine(login.getMemberId(), number(page))));
	}

	@PostMapping("/api/my/questions/{productCode}/{questionNo}")
	public ResponseEntity<?> edit(@PathVariable String productCode, @PathVariable int questionNo, @RequestBody QuestionView.Input body,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		if (login == null) {
			return needLogin();
		}
		service.edit(login.getMemberId(), productCode, questionNo, body);
		return ResponseEntity.ok(Map.of("ok", true));
	}

	@PostMapping("/api/my/questions/{productCode}/{questionNo}/delete")
	public ResponseEntity<?> delete(@PathVariable String productCode, @PathVariable int questionNo,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		if (login == null) {
			return needLogin();
		}
		service.delete(login.getMemberId(), productCode, questionNo);
		return ResponseEntity.ok(Map.of("ok", true));
	}

	@ExceptionHandler(QuestionException.class)
	public ResponseEntity<ApiError> failed(QuestionException e) {
		return ResponseEntity.status(e instanceof QuestionException.NotFound ? HttpStatus.NOT_FOUND : HttpStatus.BAD_REQUEST)
				.body(ApiError.of(e.getMessage()));
	}

	private static int number(String s) {
		return s.matches("\\d{1,6}") ? Integer.parseInt(s) : 1;
	}

	private static ResponseEntity<ApiError> needLogin() {
		return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiError.of("로그인이 필요합니다."));
	}
}
