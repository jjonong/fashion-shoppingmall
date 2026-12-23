package com.fashionmall.member.service;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.common.crypto.PersonalDataCrypto;
import com.fashionmall.delivery.dto.ClaimView;
import com.fashionmall.delivery.mapper.ClaimMapper;
import com.fashionmall.member.domain.MemberRefundAccount;
import com.fashionmall.order.service.OrderException;
import com.fashionmall.order.service.OrderOwner;
import com.fashionmall.payment.domain.Payment;
import com.fashionmall.payment.pg.TossCodes;

/**
 * 회원 환불 계좌 (반품·주문 취소가 같이 씀). 계좌번호는 암호화해 저장, 화면에는 끝 4자리만.
 * 예금주 확인은 조회 서비스 계약이 필요해 연습용으로 입력하는 순간 확인 처리.
 */
@Service
public class RefundAccountService {

	private final ClaimMapper claimMapper;
	private final PersonalDataCrypto crypto;

	public RefundAccountService(ClaimMapper claimMapper, PersonalDataCrypto crypto) {
		this.claimMapper = claimMapper;
		this.crypto = crypto;
	}

	/**
	 * 계좌로 환불해야 하는 결제면 그 이유 (아니면 null): 가상계좌(결제사가 돌려줄 카드·계좌가 없음), 결제한 달이 지난 휴대폰 결제(통신사가 취소를 받지 않음)
	 */
	public static String accountReason(Payment pay, LocalDateTime now) {
		if (pay == null) {
			return null;
		}
		if ("VIRTUAL_ACCOUNT".equals(pay.getPayMethod())) {
			return "가상계좌 결제라 계좌로 환불합니다";
		}
		if ("MOBILE".equals(pay.getPayMethod()) && pay.getCompletedAt() != null
				&& !YearMonth.from(pay.getCompletedAt()).equals(YearMonth.from(now))) {
			return "결제한 달이 지난 휴대폰 결제라 계좌로 환불합니다";
		}
		return null;
	}

	@Transactional(readOnly = true)
	public MemberRefundAccount find(String memberId) {
		return OrderOwner.isGuest(memberId) ? null : claimMapper.findRefundAccount(memberId);
	}

	/** 화면용 (은행 이름·끝 4자리) */
	@Transactional(readOnly = true)
	public ClaimView.RefundAccount view(String memberId) {
		return view(find(memberId));
	}

	/** 취소·반품 신청에 넣어 둔 비회원 환불 계좌 (없으면 null) */
	public static MemberRefundAccount of(String bankCode, String accountNoEnc, String holder, LocalDateTime verifiedAt) {
		if (accountNoEnc == null) {
			return null;
		}
		MemberRefundAccount a = new MemberRefundAccount();
		a.setBankCode(bankCode);
		a.setAccountNoEnc(accountNoEnc);
		a.setAccountHolder(holder);
		a.setHolderVerifiedAt(verifiedAt);
		return a;
	}

	public ClaimView.RefundAccount view(MemberRefundAccount a) {
		return a == null ? null
				: new ClaimView.RefundAccount(TossCodes.bankName(a.getBankCode()), maskAccount(decryptOrNull(a.getAccountNoEnc())),
						a.getAccountHolder(), a.getHolderVerifiedAt() == null ? null : a.getHolderVerifiedAt().toLocalDate());
	}

	/** 입력한 계좌를 검사해 저장(있으면 바꿈). 비회원이면 여기서는 저장하지 않고 돌려준 값을 부른 쪽이 신청 또는 결제 취소 행에 씀 */
	@Transactional
	public MemberRefundAccount save(String memberId, String bankCode, String accountNo, String holder, LocalDateTime now) {
		String no = accountNo == null ? "" : accountNo.replaceAll("[\\s-]", "");
		String h = holder == null ? "" : holder.strip();
		if (bankCode == null || TossCodes.BANK_NAMES.get(bankCode) == null) {
			throw new OrderException("환불 받을 은행을 골라 주세요.");
		}
		if (!no.matches("\\d{10,16}")) {
			throw new OrderException("계좌번호는 숫자 10~16자리입니다.");
		}
		if (h.isEmpty() || h.length() > 50) {
			throw new OrderException("예금주를 입력해 주세요.");
		}
		MemberRefundAccount a = new MemberRefundAccount();
		a.setMemberId(memberId);
		a.setBankCode(bankCode);
		a.setAccountNoEnc(crypto.encrypt(no));
		a.setAccountHolder(h);
		a.setHolderVerifiedAt(now); // 연습용: 바로 확인 처리
		a.setCreatedBy(memberId);
		a.setUpdatedBy(memberId);
		if (!OrderOwner.isGuest(memberId)) {
			claimMapper.saveRefundAccount(a);
		}
		return a;
	}

	/** 은행 고르기 목록 */
	public static List<ClaimView.Code> banks() {
		return TossCodes.BANK_NAMES.entrySet().stream().sorted(Map.Entry.comparingByKey())
				.map(e -> new ClaimView.Code(e.getKey(), e.getValue())).toList();
	}

	/** 계좌번호는 끝 4자리만 */
	public static String maskAccount(String no) {
		if (no == null || no.length() < 4) {
			return "****";
		}
		return "*".repeat(no.length() - 4) + no.substring(no.length() - 4);
	}

	private String decryptOrNull(String enc) {
		if (enc == null) {
			return null;
		}
		try {
			return crypto.decrypt(enc);
		} catch (RuntimeException e) {
			return null; // 기초 데이터의 가짜 암호문
		}
	}
}
