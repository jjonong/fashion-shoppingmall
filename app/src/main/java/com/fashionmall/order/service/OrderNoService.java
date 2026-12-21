package com.fashionmall.order.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.order.mapper.OrderMapper;
import com.fashionmall.order.mapper.OrderMapper.OrderNoHolder;

/**
 * 주문 번호 채번: 주문일자 8자리 + 일련번호 6자리 (예: 20261221000001).
 * 주문 트랜잭션과 따로 바로 커밋(REQUIRES_NEW): 채번 행 잠금을 주문이 끝날 때까지 들고 있지 않게. 주문이 실패하면 번호는 건너뜀.
 */
@Service
public class OrderNoService {

	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");

	private final OrderMapper orderMapper;

	public OrderNoService(OrderMapper orderMapper) {
		this.orderMapper = orderMapper;
	}

	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public String next(LocalDate date) {
		OrderNoHolder h = new OrderNoHolder(date);
		orderMapper.nextSerial(h);
		if (h.getSerial() > 999_999) {
			throw new OrderException("오늘 받을 수 있는 주문 수를 넘었습니다.");
		}
		return date.format(DAY) + String.format("%06d", h.getSerial());
	}
}
