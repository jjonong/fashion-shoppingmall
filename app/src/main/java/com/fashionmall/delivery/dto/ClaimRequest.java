package com.fashionmall.delivery.dto;

import com.fashionmall.order.dto.PayMethodPick;

/**
 * 반품·교환 신청.
 *
 * @param claimType        RETURN/EXCHANGE
 * @param reasonType       CHANGE_MIND/SIZE/COLOR/DEFECT/DAMAGED/WRONG_ITEM/DELAY/ETC
 * @param exchangeOptionNo 교환이면 받을 옵션
 * @param pickupMethod     PICKUP(택배 회수 요청)/SELF_SEND(직접 보내기)
 * @param pickup           회수지 (null이면 주문 배송지 그대로). 연락처를 비우면 주문 배송지 연락처
 * @param carrierCode      직접 보냈으면 택배사 (송장은 나중에 넣어도 됨)
 * @param refundAccount    계좌 환불이 필요하고 등록된 계좌가 없거나 바꿀 때
 * @param payMethod        교환 배송비를 결제할 때 결제위젯에서 고른 수단
 */
public record ClaimRequest(String orderNo, Integer itemNo, String claimType, Integer quantity, String reasonType, String reason,
		Integer exchangeOptionNo, String pickupMethod, Pickup pickup, String carrierCode, String invoiceNo, Account refundAccount,
		PayMethodPick payMethod) {

	public record Pickup(String name, String phone, String zipcode, String address1, String address2) {
	}

	public record Account(String bankCode, String accountNo, String holder) {
	}
}
