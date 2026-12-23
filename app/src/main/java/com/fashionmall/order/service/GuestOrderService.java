package com.fashionmall.order.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.common.security.DecoyPassword;
import com.fashionmall.order.domain.Orders;
import com.fashionmall.order.mapper.OrderMapper;

/**
 * 비회원 주문 조회: 주문 번호 + 주문할 때 정한 비밀번호(bcrypt). 회원 주문은 이 방법으로 볼 수 없음.
 * 틀린 주문 번호와 틀린 비밀번호는 같은 결과(어느 쪽이 틀렸는지 알려 주지 않음).
 */
@Service
public class GuestOrderService {

	private final OrderMapper orderMapper;
	private final PasswordEncoder passwordEncoder;
	private final DecoyPassword decoy;

	public GuestOrderService(OrderMapper orderMapper, PasswordEncoder passwordEncoder, DecoyPassword decoy) {
		this.orderMapper = orderMapper;
		this.passwordEncoder = passwordEncoder;
		this.decoy = decoy;
	}

	@Transactional(readOnly = true)
	public boolean matches(String orderNo, String password) {
		String no = orderNo == null ? "" : orderNo.replaceAll("[\\s-]", "");
		if (!no.matches("^[0-9]{14}$") || password == null || password.isEmpty()) {
			return false;
		}
		Orders o = orderMapper.findOrder(no);
		if (o == null || o.getMemberId() != null || o.getGuestPasswordHash() == null) {
			decoy.compare(password); // 없는 주문·회원 주문도 같은 시간이 걸리게
			return false;
		}
		return passwordEncoder.matches(password, o.getGuestPasswordHash());
	}

}
