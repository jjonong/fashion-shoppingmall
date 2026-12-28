package com.fashionmall.visit;

import java.time.Clock;
import java.time.LocalDate;
import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.fashionmall.common.web.Channels;
import com.fashionmall.common.web.VisitorKeys;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 방문 세기: 쇼핑몰 화면을 열거나 옮길 때마다 화면(frontend/src/App.jsx)이 한 번 부름.
 * 운영자 대시보드의 방문자·페이지뷰가 이 값. 어떤 화면인지·누구인지(회원 아이디·IP)는 남기지 않음. 검색 로봇은 세지 않음.
 */
@RestController
public class VisitApiController {

	private static final Pattern BOT = Pattern.compile("bot|crawl|spider|slurp|headless|preview", Pattern.CASE_INSENSITIVE);

	private final VisitMapper mapper;
	private final Clock clock;

	public VisitApiController(VisitMapper mapper, Clock clock) {
		this.mapper = mapper;
		this.clock = clock;
	}

	@PostMapping("/api/visits")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void visit(HttpServletRequest request, HttpServletResponse response) {
		String ua = request.getHeader("User-Agent");
		if (ua != null && BOT.matcher(ua).find()) {
			return;
		}
		mapper.count(LocalDate.now(clock), VisitorKeys.of(request, response, true), Channels.of(request));
	}

}
