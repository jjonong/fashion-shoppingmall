package com.fashionmall.visit;

import java.time.Clock;
import java.time.LocalDate;
import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.fashionmall.common.web.Channels;
import com.fashionmall.common.web.VisitorKeys;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 방문 세기: 쇼핑몰 화면을 열거나 옮길 때마다 화면(frontend/src/App.jsx)이 한 번 부름.
 * 운영자 대시보드의 방문자·페이지뷰가 이 값. 누구인지(회원 아이디·IP)는 남기지 않음. 검색 로봇은 세지 않음.
 * 머문 시간은 화면 유형·상품마다 하루 합계에만 더함 (방문자 키와 이어지지 않음).
 */
@RestController
public class VisitApiController {

	private static final Pattern BOT = Pattern.compile("bot|crawl|spider|slurp|headless|preview", Pattern.CASE_INSENSITIVE);

	private final VisitMapper mapper;
	private final StayService stays;
	private final Clock clock;

	public VisitApiController(VisitMapper mapper, StayService stays, Clock clock) {
		this.stays = stays;
		this.mapper = mapper;
		this.clock = clock;
	}

	@PostMapping("/api/visits")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void visit(HttpServletRequest request, HttpServletResponse response) {
		if (bot(request)) {
			return;
		}
		mapper.count(LocalDate.now(clock), VisitorKeys.of(request, response, true), Channels.of(request));
	}

	/** @param pageType 화면 유형 (주소는 받지 않음)  @param productCode 상품 상세일 때만  @param first 이 화면을 열고 처음 보내는 것 */
	public record StayBody(String pageType, String productCode, int seconds, boolean first) {
	}

	/** 화면을 떠나거나 탭을 옮길 때 그동안 머문 시간 */
	@PostMapping("/api/visits/stay")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void stay(HttpServletRequest request, @RequestBody StayBody body) {
		if (!bot(request)) {
			stays.add(body.pageType(), body.productCode(), body.seconds(), body.first());
		}
	}

	private static boolean bot(HttpServletRequest request) {
		String ua = request.getHeader("User-Agent");
		return ua != null && BOT.matcher(ua).find();
	}

}
