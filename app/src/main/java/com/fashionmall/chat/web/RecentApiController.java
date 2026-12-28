package com.fashionmall.chat.web;

import java.util.List;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.fashionmall.chat.service.ChatService;
import com.fashionmall.chat.service.RecentPickService;
import com.fashionmall.common.web.PageData;
import com.fashionmall.member.web.LoginMember;
import com.fashionmall.product.dto.ProductCard;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/** 최근 본 상품과 추천 (목록 화면 오른쪽 리모컨). 본 상품 코드는 브라우저에만 있고 서버는 저장하지 않음 */
@RestController
public class RecentApiController {

	static final int MAX = 12;

	private final ChatService chatService;
	private final RecentPickService pickService;

	public RecentApiController(ChatService chatService, RecentPickService pickService) {
		this.chatService = chatService;
		this.pickService = pickService;
	}

	public record Body(List<String> codes) {

		List<String> clean() {
			return codes == null ? List.of() : codes.stream().filter(c -> c != null && c.matches("\\d{1,20}")).distinct().limit(MAX).toList();
		}
	}

	/** 본 순서대로, 지금 판매 중인 상품만 */
	@PostMapping("/api/recent")
	public PageData<List<ProductCard>> recent(@RequestBody Body body) {
		return PageData.of(chatService.cards(body.clean(), null));
	}

	@PostMapping("/api/recent/picks")
	public PageData<RecentPickService.Picks> picks(@RequestBody Body body, HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		String who = session != null && session.getAttribute(LoginMember.SESSION_KEY) instanceof LoginMember m ? "m:" + m.getMemberId()
				: "ip:" + request.getRemoteAddr();
		return PageData.of(pickService.picks(body.clean(), who));
	}
}
