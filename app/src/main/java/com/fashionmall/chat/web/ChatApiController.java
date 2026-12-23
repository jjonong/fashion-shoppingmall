package com.fashionmall.chat.web;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.fashionmall.chat.dto.ChatTurn;
import com.fashionmall.chat.service.ChatAiException;
import com.fashionmall.chat.service.ChatService;
import com.fashionmall.common.security.RateLimiter;
import com.fashionmall.common.web.ApiError;
import com.fashionmall.member.web.LoginMember;
import com.fashionmall.product.dto.ProductCard;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * 쇼핑 도우미 API (화면 frontend/src/components/ChatWidget.jsx). 대화는 세션에만 두어 로그아웃하면 사라진다.
 * 질문마다 AI 요금이 들어 짧은 시간(요청 제한 필터)·한 사람의 하루·쇼핑몰 전체의 하루로 횟수를 막는다.
 */
@RestController
public class ChatApiController {

	static final String SESSION_KEY = "chatTurns";
	static final int MAX_LENGTH = 300;
	private static final int KEEP = 20;

	private final ChatService chatService;
	private final RateLimiter limiter;
	private final Set<String> answering = ConcurrentHashMap.newKeySet(); // 답을 기다리는 세션 아이디

	public ChatApiController(ChatService chatService, RateLimiter limiter) {
		this.chatService = chatService;
		this.limiter = limiter;
	}

	public record TurnView(String question, String answer, List<ProductCard> products) {
	}

	public record ChatView(boolean enabled, boolean demo, int maxLength, List<TurnView> turns) {
	}

	public record AskBody(String question, String productCode) {
	}

	@GetMapping("/api/chat")
	public ChatView chat(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		List<TurnView> turns = chatService.enabled() ? turns(session).stream().map(t -> view(t, memberId(session))).toList() : List.of();
		return new ChatView(chatService.enabled(), chatService.demo(), MAX_LENGTH, turns);
	}

	/** @return {question, answer, products} */
	@PostMapping("/api/chat")
	public ResponseEntity<Object> ask(@RequestBody AskBody body, HttpServletRequest request) {
		if (!chatService.enabled()) {
			return error(HttpStatus.SERVICE_UNAVAILABLE, "쇼핑 도우미를 지금은 이용할 수 없습니다.");
		}
		String q = body.question() == null ? "" : body.question().strip();
		if (q.isEmpty() || q.length() > MAX_LENGTH) {
			return error(HttpStatus.BAD_REQUEST, "질문을 " + MAX_LENGTH + "자 안으로 적어 주세요.");
		}
		String page = body.productCode() != null && body.productCode().matches("\\d{1,20}") ? body.productCode() : null;
		HttpSession session = request.getSession();
		String memberId = memberId(session);
		String waitingKey = session.getId(); // 답을 기다리는 동안 로그인하면 세션 아이디가 바뀜
		if (!answering.add(waitingKey)) {
			return error(HttpStatus.CONFLICT, "앞 질문에 답하고 있습니다. 답이 나온 뒤에 물어봐 주세요.");
		}
		try {
			if (limiter.acquire("chat-day", memberId == null ? "ip:" + request.getRemoteAddr() : "m:" + memberId) > 0) {
				return error(HttpStatus.TOO_MANY_REQUESTS, "하루에 물어볼 수 있는 횟수를 모두 썼습니다. 내일 다시 이용해 주세요.");
			}
			if (limiter.acquire("chat-total", "all") > 0) {
				return error(HttpStatus.TOO_MANY_REQUESTS, "오늘은 쇼핑 도우미 이용이 많아 더 답할 수 없습니다. 검색을 이용해 주세요.");
			}
			ChatTurn t = chatService.ask(memberId, turns(session), q, page);
			keep(session, t);
			return ResponseEntity.ok(view(t, memberId));
		} catch (ChatAiException e) {
			return error(HttpStatus.SERVICE_UNAVAILABLE, "지금은 답하지 못했습니다. 잠시 뒤 다시 물어봐 주세요.");
		} catch (SessionEnded e) {
			return error(HttpStatus.CONFLICT, "로그아웃되어 대화를 이어 갈 수 없습니다. 다시 물어봐 주세요.");
		} finally {
			answering.remove(waitingKey);
		}
	}

	/** 대화 지우기 */
	@PostMapping("/api/chat/clear")
	public void clear(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		if (session != null) {
			session.removeAttribute(SESSION_KEY);
		}
	}

	/** 답을 기다리는 동안 로그아웃해 세션이 없어짐 */
	private static class SessionEnded extends RuntimeException {
		private static final long serialVersionUID = 1L;
	}

	private static void keep(HttpSession session, ChatTurn t) {
		try {
			List<ChatTurn> next = new ArrayList<>(turns(session));
			next.add(t);
			session.setAttribute(SESSION_KEY, new ArrayList<>(next.subList(Math.max(0, next.size() - KEEP), next.size())));
		} catch (IllegalStateException e) {
			throw new SessionEnded();
		}
	}

	private TurnView view(ChatTurn t, String memberId) {
		return new TurnView(t.question(), t.answer(), chatService.cards(t.shown().stream().map(ChatTurn.Shown::productCode).toList(), memberId));
	}

	@SuppressWarnings("unchecked")
	private static List<ChatTurn> turns(HttpSession session) {
		return session != null && session.getAttribute(SESSION_KEY) instanceof List<?> l ? (List<ChatTurn>) l : List.of();
	}

	private static String memberId(HttpSession session) {
		return session != null && session.getAttribute(LoginMember.SESSION_KEY) instanceof LoginMember m ? m.getMemberId() : null;
	}

	private static ResponseEntity<Object> error(HttpStatus status, String message) {
		return ResponseEntity.status(status).body(ApiError.of(message));
	}
}
