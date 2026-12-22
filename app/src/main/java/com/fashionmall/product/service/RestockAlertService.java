package com.fashionmall.product.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.benefit.mapper.BenefitMapper;
import com.fashionmall.benefit.service.BenefitException;
import com.fashionmall.product.domain.Product;
import com.fashionmall.product.domain.ProductRestockAlert;
import com.fashionmall.product.dto.OptionCell;
import com.fashionmall.product.mapper.ProductMapper;

/**
 * 재입고 알림: 판매 중인 상품의 품절 옵션(판매 중이고 재고 0)에만 신청, 재고가 다시 생기면 배치가 한 번 보냄.
 * 보낸 신청은 다시 신청할 수 있고(발송일시를 비움), 보낸 지 90일 뒤 지움. 실제 문자·푸시는 연습용이라 보내지 않고 발송일시만 남김.
 */
@Service
public class RestockAlertService {

	public static final int KEEP_DAYS = 90;

	private final ProductMapper productMapper;
	private final BenefitMapper benefitMapper;
	private final Clock clock;

	public RestockAlertService(ProductMapper productMapper, BenefitMapper benefitMapper, Clock clock) {
		this.productMapper = productMapper;
		this.benefitMapper = benefitMapper;
		this.clock = clock;
	}

	/**
	 * @param on true = 신청(이미 보낸 신청이면 다시 신청), false = 취소
	 * @return 신청 상태 (true = 대기 중)
	 */
	@Transactional
	public boolean set(String memberId, String productCode, int optionNo, boolean on) {
		if (!on) {
			benefitMapper.deleteRestockAlert(memberId, productCode, optionNo);
			return false;
		}
		LocalDateTime now = LocalDateTime.now(clock);
		Product p = productCode == null ? null : productMapper.findVisibleProduct(productCode, now);
		OptionCell o = p == null ? null : benefitMapper.findOptionStock(p.getProductCode(), optionNo);
		if (o == null) {
			throw new BenefitException("없는 상품이나 옵션입니다.");
		}
		if (!"ACTIVE".equals(p.getStatus())) {
			throw new BenefitException("판매가 끝난 상품은 재입고 알림을 신청할 수 없습니다.");
		}
		if (!o.isOnSale()) {
			throw new BenefitException("판매를 멈춘 옵션은 재입고 알림을 신청할 수 없습니다.");
		}
		if (o.getStockQty() > 0) {
			throw new BenefitException("재고가 있는 옵션입니다. 바로 주문할 수 있어요.");
		}
		ProductRestockAlert a = benefitMapper.findRestockAlert(memberId, p.getProductCode(), optionNo);
		if (a == null) {
			try {
				benefitMapper.insertRestockAlert(memberId, p.getProductCode(), optionNo);
			} catch (DuplicateKeyException sameTime) {
				// 동시에 두 번: 이미 신청됨
			}
		} else if (a.getNotifiedAt() != null) {
			benefitMapper.reopenRestockAlert(memberId, p.getProductCode(), optionNo, now);
		}
		return true;
	}

	/** 상품 상세: 이 회원이 신청해 둔(대기 중) 옵션 번호 */
	@Transactional(readOnly = true)
	public List<Integer> alertedOptions(String memberId, String productCode) {
		return memberId == null ? List.of() : benefitMapper.findAlertedOptions(memberId, productCode);
	}

	/** 배치: 재고가 생긴 옵션의 대기 중 신청을 보냄 + 오래된 보낸 신청 지움. @return 보낸 수 */
	@Transactional
	public int notifyRestocked() {
		LocalDateTime now = LocalDateTime.now(clock);
		int sent = benefitMapper.markRestocked(now);
		benefitMapper.deleteOldNotified(now.minusDays(KEEP_DAYS));
		return sent;
	}
}
