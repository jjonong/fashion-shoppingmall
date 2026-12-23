package com.fashionmall.member.web;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.fashionmall.common.web.ApiError;
import com.fashionmall.member.service.MemberInfoException;
import com.fashionmall.member.service.MemberStatusService;

import jakarta.servlet.http.HttpSession;

/** 휴면 해제: 로그인 화면에서 비밀번호를 맞힌 휴면 회원 → 해제 링크 → 해제. 화면 frontend/src/pages/Login.jsx · Dormant.jsx */
@RestController
public class DormantApiController {

	/** 이 브라우저에서 비밀번호(또는 연동한 소셜)를 맞힌 휴면 회원 아이디 */
	static final String SESSION_KEY = "dormantMember";

	private final MemberStatusService service;

	public DormantApiController(MemberStatusService service) {
		this.service = service;
	}

	/** @param demoLink 연습용: 메일 서버가 없어 화면에 보여 주는 링크 (실서비스에서는 메일로만) */
	public record Requested(String message, String demoLink) {
	}

	@PostMapping("/api/dormant/request")
	public ResponseEntity<?> request(HttpSession session) {
		if (!(session.getAttribute(SESSION_KEY) instanceof String memberId)) {
			return bad("로그인 화면에서 아이디와 비밀번호를 다시 입력해 주세요.");
		}
		try {
			MemberStatusService.ReleaseLink link = service.requestRelease(memberId);
			return ResponseEntity.ok(new Requested(maskEmail(link.email()) + "로 휴면 해제 링크를 보냈습니다. " + MemberStatusService.RELEASE_HOURS
					+ "시간 안에 열어 주세요.", "/dormant?token=" + link.token()));
		} catch (MemberInfoException e) {
			return bad(e.getMessage());
		}
	}

	public record Target(String memberId) {
	}

	@GetMapping("/api/dormant")
	public ResponseEntity<?> check(@RequestParam(defaultValue = "") String token) {
		try {
			return ResponseEntity.ok(new Target(service.checkRelease(token)));
		} catch (MemberInfoException e) {
			return bad(e.getMessage());
		}
	}

	public record ReleaseBody(String token) {
	}

	@PostMapping("/api/dormant/release")
	public ResponseEntity<?> release(@RequestBody ReleaseBody body, HttpSession session) {
		try {
			Target t = new Target(service.release(body.token()));
			session.removeAttribute(SESSION_KEY);
			return ResponseEntity.ok(t);
		} catch (MemberInfoException e) {
			return bad(e.getMessage());
		}
	}

	/** 앞 두 글자만 보임: ji*****@example.com */
	static String maskEmail(String email) {
		int at = email.indexOf('@');
		int show = Math.min(2, Math.max(0, at - 1));
		return email.substring(0, show) + "*".repeat(Math.max(0, at - show)) + email.substring(Math.max(0, at));
	}

	private static ResponseEntity<ApiError> bad(String message) {
		return ResponseEntity.badRequest().body(ApiError.of(message));
	}
}
