package com.fashionmall.chat.web;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.fashionmall.admin.web.AdminAllow;
import com.fashionmall.admin.web.AdminInterceptor;
import com.fashionmall.admin.web.AdminPrincipal;
import com.fashionmall.chat.service.ChatAiException;
import com.fashionmall.chat.service.DeskAssistant;
import com.fashionmall.common.security.RateLimiter;
import com.fashionmall.common.web.ApiError;

import jakarta.servlet.http.HttpSession;

/** 운영 비서 API. 대화는 세션에만 두고, 볼 수 있는 자료는 조회할 때마다 그 운영자의 권한으로 정함({@link DeskAssistant}) */
@RestController
public class AssistantApiController {

	static final String SESSION_KEY = "deskTurns";
	static final int MAX_LENGTH = 300;
	private static final int KEEP = 10;

	private final DeskAssistant assistant;
	private final RateLimiter limiter;
	private final Set<String> answering = ConcurrentHashMap.newKeySet();

	public AssistantApiController(DeskAssistant assistant, RateLimiter limiter) {
		this.assistant = assistant;
		this.limiter = limiter;
	}

	public record View(boolean enabled, boolean demo, int maxLength, List<DeskAssistant.Turn> turns) {
	}

	/** 대화를 시작한 운영자의 것만 보이게 아이디와 함께 둠 */
	private record Talk(String adminId, List<DeskAssistant.Turn> turns) implements java.io.Serializable {
	}

	public record AskBody(String question) {
	}

	@AdminAllow(AdminAllow.ANY)
	@GetMapping("/api/admin/assistant")
	public View view(@RequestAttribute(AdminInterceptor.USER_ATTR) AdminPrincipal me, HttpSession session) {
		return new View(assistant.enabled(), assistant.demo(), MAX_LENGTH, turns(session, me));
	}

	@AdminAllow(AdminAllow.ANY)
	@PostMapping("/api/admin/assistant")
	public ResponseEntity<Object> ask(@RequestAttribute(AdminInterceptor.USER_ATTR) AdminPrincipal me, @RequestBody AskBody body, HttpSession session) {
		if (!assistant.enabled()) {
			return error(HttpStatus.SERVICE_UNAVAILABLE, "운영 비서가 꺼져 있습니다.");
		}
		String q = body.question() == null ? "" : body.question().strip();
		if (q.isEmpty() || q.length() > MAX_LENGTH) {
			return error(HttpStatus.BAD_REQUEST, "질문을 " + MAX_LENGTH + "자 안으로 적어 주세요.");
		}
		String key = session.getId();
		if (!answering.add(key)) {
			return error(HttpStatus.CONFLICT, "앞 질문에 답하고 있습니다. 답이 나온 뒤에 물어봐 주세요.");
		}
		try {
			if (limiter.acquire("admin-ai-day", "a:" + me.adminId()) > 0 || limiter.acquire("admin-ai-total", "all") > 0) {
				return error(HttpStatus.TOO_MANY_REQUESTS, "오늘 물어볼 수 있는 횟수를 모두 썼습니다.");
			}
			List<DeskAssistant.Turn> before = turns(session, me);
			DeskAssistant.Turn t = assistant.ask(me, before, q);
			List<DeskAssistant.Turn> next = new ArrayList<>(before);
			next.add(t);
			try {
				session.setAttribute(SESSION_KEY, new Talk(me.adminId(), new ArrayList<>(next.subList(Math.max(0, next.size() - KEEP), next.size()))));
			} catch (IllegalStateException e) { // 답을 기다리는 동안 로그아웃
				return error(HttpStatus.CONFLICT, "로그아웃되어 대화를 이어 갈 수 없습니다.");
			}
			return ResponseEntity.ok(t);
		} catch (ChatAiException e) {
			return error(HttpStatus.SERVICE_UNAVAILABLE, "지금은 답하지 못했습니다. 잠시 뒤 다시 물어봐 주세요.");
		} finally {
			answering.remove(key);
		}
	}

	@AdminAllow(AdminAllow.ANY)
	@PostMapping("/api/admin/assistant/clear")
	public void clear(HttpSession session) {
		session.removeAttribute(SESSION_KEY);
	}

	private static List<DeskAssistant.Turn> turns(HttpSession session, AdminPrincipal me) {
		return session.getAttribute(SESSION_KEY) instanceof Talk t && t.adminId().equals(me.adminId()) ? t.turns() : List.of();
	}

	private static ResponseEntity<Object> error(HttpStatus status, String message) {
		return ResponseEntity.status(status).body(ApiError.of(message));
	}
}
