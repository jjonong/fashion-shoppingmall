package com.fashionmall.order.web;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.fashionmall.common.web.ApiError;
import com.fashionmall.member.web.JoinApiController;
import com.fashionmall.member.web.JoinSmsCode;
import com.fashionmall.order.dto.GuestOrderer;
import com.fashionmall.order.service.OrderSheetService;

import jakarta.servlet.http.HttpSession;

/**
 * 비회원 주문자 휴대폰 인증 (주문서의 주문자 칸). 연습용: 문자 발송이 유료라 인증번호를 화면에 보여 줌(운영에서는 DemoGate가 막음).
 * 맞으면 주문자 이름·번호를 세션에 두고, 주문은 화면이 보낸 값이 아니라 이 값을 쓴다.
 */
@RestController
public class GuestPhoneApiController {

	static final String SESSION_SMS = "guestSms";
	static final String SESSION_ORDERER = "guestOrderer";

	private final Clock clock;

	public GuestPhoneApiController(Clock clock) {
		this.clock = clock;
	}

	public record PhoneBody(String name, String phone, String smsCode) {
	}

	/** @param phone 가린 휴대폰 번호 */
	public record Verified(String name, String phone) {
	}

	/** @param verified 인증을 마친 주문자 (없으면 null) */
	public record State(Verified verified) {
	}

	private record Checked(String error, String name, String digits) {
		String target() {
			return name + "|" + digits;
		}
	}

	@GetMapping("/api/guest/phone")
	public State state(HttpSession session) {
		return new State(view(orderer(session, now())));
	}

	@PostMapping("/api/guest/phone/send")
	public ResponseEntity<?> send(@RequestBody PhoneBody body, HttpSession session) {
		Checked c = check(body);
		if (c.error() != null) {
			return ResponseEntity.badRequest().body(ApiError.of(c.error()));
		}
		LocalDateTime now = now();
		JoinSmsCode sms = new JoinSmsCode(c.target(), JoinApiController.newSmsCode(), now.plusMinutes(JoinSmsCode.VALID_MINUTES), 0);
		session.setAttribute(SESSION_SMS, sms);
		return ResponseEntity.ok(new JoinApiController.SmsInfo(sms.code(), Duration.between(now, sms.expiresAt()).toSeconds()));
	}

	@PostMapping("/api/guest/phone/verify")
	public ResponseEntity<?> verify(@RequestBody PhoneBody body, HttpSession session) {
		Checked c = check(body);
		if (c.error() != null) {
			return ResponseEntity.badRequest().body(ApiError.of(c.error()));
		}
		LocalDateTime now = now();
		String error = JoinApiController.checkSmsCode(session, SESSION_SMS, c.target(), body.smsCode() == null ? "" : body.smsCode().strip(), now);
		if (error != null) {
			return ResponseEntity.badRequest().body(ApiError.of(error));
		}
		session.removeAttribute(SESSION_SMS);
		GuestOrderer o = new GuestOrderer(c.name(), c.digits(), now);
		session.setAttribute(SESSION_ORDERER, o);
		return ResponseEntity.ok(new State(view(o)));
	}

	/** 인증을 마쳤고 아직 유효한 주문자 (없으면 null) */
	static GuestOrderer orderer(HttpSession session, LocalDateTime now) {
		return session.getAttribute(SESSION_ORDERER) instanceof GuestOrderer o && o.valid(now) ? o : null;
	}

	private static Verified view(GuestOrderer o) {
		return o == null ? null : new Verified(o.name(), OrderSheetService.maskPhone(o.phone()));
	}

	private static Checked check(PhoneBody b) {
		String name = b.name() == null ? "" : b.name().strip();
		String digits = b.phone() == null ? "" : b.phone().replaceAll("\\D", "");
		if (!name.matches("^[가-힣A-Za-z ]{2,20}$")) {
			return new Checked("주문자 이름을 2~20자 한글·영문으로 입력해 주세요.", null, null);
		}
		if (!digits.matches("^01[016789]\\d{7,8}$")) {
			return new Checked("주문자 휴대폰 번호를 확인해 주세요.", null, null);
		}
		return new Checked(null, name, digits);
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock).withNano(0);
	}
}
