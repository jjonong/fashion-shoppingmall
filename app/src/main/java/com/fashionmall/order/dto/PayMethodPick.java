package com.fashionmall.order.dto;

/** 결제위젯에서 고른 결제 수단 (위젯 값 그대로: method CARD/TRANSFER/VIRTUAL_ACCOUNT/MOBILE_PHONE, 간편결제는 easyPay) */
public record PayMethodPick(String method, String easyPay) {
}
