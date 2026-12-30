package com.fashionmall.chat.web;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.SessionAttribute;

import com.fashionmall.chat.service.ChatService;
import com.fashionmall.chat.service.RelatedService;
import com.fashionmall.chat.service.TasteFinder;
import com.fashionmall.chat.service.TasteService;
import com.fashionmall.common.web.ApiError;
import com.fashionmall.common.web.PageData;
import com.fashionmall.member.domain.Style;
import com.fashionmall.member.service.MemberInfoException;
import com.fashionmall.member.service.MemberInfoService;
import com.fashionmall.member.service.MemberRules;
import com.fashionmall.member.web.LoginMember;

import jakarta.servlet.http.HttpServletRequest;

/** 취향 추천(화면 /taste)과 상품 상세의 연관 상품. 고르는 데 몇 초 걸릴 수 있어 화면과 따로 부름 */
@RestController
public class TasteApiController {

	private static final int MAX_REQUEST = 100;

	private final TasteService tasteService;
	private final TasteFinder finder;
	private final RelatedService relatedService;
	private final ChatService chatService;
	private final MemberInfoService memberInfoService;

	public TasteApiController(TasteService tasteService, TasteFinder finder, RelatedService relatedService, ChatService chatService,
			MemberInfoService memberInfoService) {
		this.tasteService = tasteService;
		this.finder = finder;
		this.relatedService = relatedService;
		this.chatService = chatService;
		this.memberInfoService = memberInfoService;
	}

	public record StyleView(String code, String name) {
	}

	/** @param mine 저장해 둔 내 취향, ai 바라는 점을 적을 수 있는지 (AI가 켜져 있음) */
	public record TasteForm(List<StyleView> styles, List<String> mine, int max, int maxRequest, boolean ai) {
	}

	public record TasteBody(List<String> styles, String gender, String request) {
	}

	@GetMapping("/api/taste")
	public TasteForm form(@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		return new TasteForm(finder.styles().stream().map(s -> new StyleView(s.getStyleCode(), s.getStyleName())).toList(),
				finder.mine(id(login)).stream().map(Style::getStyleCode).toList(), MemberRules.MAX_STYLES, MAX_REQUEST,
				chatService.enabled() && !chatService.demo());
	}

	@PostMapping("/api/taste")
	public ResponseEntity<?> recommend(@RequestBody TasteBody body, @SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login,
			HttpServletRequest request) {
		List<Style> styles = tasteService.known(body.styles());
		if (styles.isEmpty()) {
			return error(HttpStatus.BAD_REQUEST, "좋아하는 스타일을 하나 이상 골라 주세요.");
		}
		if (body.request() != null && body.request().strip().length() > MAX_REQUEST) {
			return error(HttpStatus.BAD_REQUEST, "바라는 점은 " + MAX_REQUEST + "자 안으로 적어 주세요.");
		}
		String gender = "WOMEN".equals(body.gender()) || "MEN".equals(body.gender()) ? body.gender() : null;
		String who = login == null ? "ip:" + request.getRemoteAddr() : "m:" + login.getMemberId();
		return ResponseEntity.ok(PageData.of(tasteService.recommend(styles, gender, body.request(), id(login), who)));
	}

	/** 내 취향 저장 (비우면 지움) */
	@PostMapping("/api/my/styles")
	public ResponseEntity<?> save(@RequestBody TasteBody body, @SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		if (login == null) {
			return error(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다.");
		}
		try {
			memberInfoService.saveStyles(login.getMemberId(), body.styles());
			return ResponseEntity.ok(java.util.Map.of("mine", finder.mine(login.getMemberId()).stream().map(Style::getStyleCode).toList()));
		} catch (MemberInfoException e) {
			return error(HttpStatus.BAD_REQUEST, e.getMessage());
		}
	}

	@GetMapping("/api/products/{productCode}/related")
	public PageData<RelatedService.Related> related(@PathVariable String productCode,
			@SessionAttribute(name = LoginMember.SESSION_KEY, required = false) LoginMember login) {
		return PageData.of(relatedService.related(productCode, id(login)));
	}

	private static String id(LoginMember login) {
		return login == null ? null : login.getMemberId();
	}

	private static ResponseEntity<ApiError> error(HttpStatus status, String message) {
		return ResponseEntity.status(status).body(new ApiError(null, message, null));
	}
}
