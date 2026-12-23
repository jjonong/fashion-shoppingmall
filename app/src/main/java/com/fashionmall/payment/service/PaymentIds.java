package com.fashionmall.payment.service;

import org.springframework.stereotype.Component;

import com.fashionmall.common.crypto.PersonalDataCrypto;
import com.fashionmall.order.service.OrderOwner;

/**
 * 결제사에 보내는 주문 아이디 = 주문 번호-결제 번호-확인값 (예: 20261221000001-1-3fa9c2d1).
 * 승인 시도(결제 번호)마다 달라서 실패 뒤 다시 결제해도 겹치지 않고, 확인값(서버 비밀 키 HMAC 앞 8자리)이 있어
 * 공용 테스트 키를 쓰는 다른 사람의 주문 아이디와도 겹치지 않으며, 화면이 다른 주문 아이디를 꾸며 보내면 맞지 않는다.
 */
@Component
public class PaymentIds {

	private final PersonalDataCrypto crypto;

	public PaymentIds(PersonalDataCrypto crypto) {
		this.crypto = crypto;
	}

	public record Parsed(String orderNo, int paymentNo) {
	}

	public String orderId(String orderNo, int paymentNo) {
		return orderNo + "-" + paymentNo + "-" + check(orderNo, paymentNo);
	}

	/** @return 확인값이 맞지 않거나 형식이 틀리면 null */
	public Parsed parse(String orderId) {
		if (orderId == null) {
			return null;
		}
		String[] p = orderId.split("-");
		if (p.length != 3 || !p[0].matches("\\d{14}") || !p[1].matches("\\d{1,4}")) {
			return null;
		}
		int paymentNo = Integer.parseInt(p[1]);
		return check(p[0], paymentNo).equals(p[2]) ? new Parsed(p[0], paymentNo) : null;
	}

	/** 결제사의 구매자 키 (회원마다 같고 회원 아이디를 짐작할 수 없는 값, 22자 이상) */
	public String customerKey(String memberId) {
		return "m_" + crypto.hmac("toss-customer:" + memberId).substring(0, 40);
	}

	/** 주문한 사람의 구매자 키: 비회원이면 주문서마다 다른 값 */
	public String customerKey(String owner, String orderSheetKey) {
		return OrderOwner.isGuest(owner) ? "g_" + crypto.hmac("toss-guest:" + orderSheetKey).substring(0, 40) : customerKey(owner);
	}

	private String check(String orderNo, int paymentNo) {
		return crypto.hmac("toss-order:" + orderNo + "-" + paymentNo).substring(0, 8);
	}
}
