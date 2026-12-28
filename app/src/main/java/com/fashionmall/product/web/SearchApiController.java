package com.fashionmall.product.web;

import java.time.Duration;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.SessionAttribute;

import com.fashionmall.common.web.Channels;
import com.fashionmall.common.web.PageData;
import com.fashionmall.member.web.LoginCookies;
import com.fashionmall.member.web.LoginMember;
import com.fashionmall.product.dto.ProductSearch;
import com.fashionmall.product.service.SearchService;
import com.fashionmall.product.service.SearchService.Who;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 검색 API (화면 frontend/src/pages/Search.jsx, 머리말 검색창).
 * 방문자 키: 브라우저 쿠키 VISITOR_KEY(UUID, 1년, HttpOnly). 로그인해도 그대로 두고 검색 기록에 회원 아이디를 함께 남김.
 */
@RestController
public class SearchApiController {

	static final String VISITOR_KEY = "VISITOR_KEY";
	private static final Pattern UUID_PATTERN = Pattern.compile("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$");

	private final SearchService searchService;

	public SearchApiController(SearchService searchService) {
		this.searchService = searchService;
	}

	@InitBinder("cond")
	void allowedFields(WebDataBinder binder) {
		binder.setAllowedFields("q", "category", "gender", "color", "material", "price", "sort", "page");
	}

	/**
	 * 검색 결과: /api/search?q=울&category=CLOTHING&color=BLACK&sort=low&page=2 (거르기는 상품 목록과 같은 이름). in(TYPED/RELATED/POPULAR)은 새로 검색했을 때만 보내고, 그때만 검색 기록을 남김.
	 */
	@GetMapping("/api/search")
	public PageData<SearchService.Result> search(@ModelAttribute("cond") ProductSearch cond, BindingResult ignored,
			@RequestParam(name = "in", required = false) String in,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login,
			HttpServletRequest request, HttpServletResponse response) {
		Who who = new Who(memberId(login), visitorKey(request, response, in != null), Channels.of(request));
		return PageData.of(searchService.search(cond, who, in));
	}

	/** 검색창 아래 최근 검색어·인기 검색어 */
	@GetMapping("/api/search/suggest")
	public SearchService.Suggest suggest(@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login,
			HttpServletRequest request, HttpServletResponse response) {
		return searchService.suggest(memberId(login), visitorKey(request, response, false));
	}

	public record DeleteBody(String keyword) {
	}

	/** 최근 검색어 지우기: {keyword} 하나, keyword가 없으면 모두 */
	@PostMapping("/api/search/recent/delete")
	public SearchService.Suggest deleteRecent(@RequestBody DeleteBody body,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login,
			HttpServletRequest request, HttpServletResponse response) {
		return searchService.deleteRecent(memberId(login), visitorKey(request, response, false), body.keyword());
	}

	private static String memberId(LoginMember login) {
		return login == null ? null : login.getMemberId();
	}

	/** 쿠키의 방문자 키 (없고 create면 새로 발급) */
	private static String visitorKey(HttpServletRequest request, HttpServletResponse response, boolean create) {
		String v = LoginCookies.read(request, VISITOR_KEY);
		if (v != null && UUID_PATTERN.matcher(v).matches()) {
			return v;
		}
		if (!create) {
			return null;
		}
		String key = UUID.randomUUID().toString();
		ResponseCookie c = ResponseCookie.from(VISITOR_KEY, key).path("/").httpOnly(true).sameSite("Lax").secure(request.isSecure())
				.maxAge(Duration.ofDays(365)).build();
		response.addHeader(HttpHeaders.SET_COOKIE, c.toString());
		return key;
	}

}
