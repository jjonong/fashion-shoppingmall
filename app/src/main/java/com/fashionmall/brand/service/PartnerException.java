package com.fashionmall.brand.service;

/** 브랜드 관리자 센터에서 처리할 수 없는 요청 (화면에 그대로 보여 줄 문장) */
public class PartnerException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public PartnerException(String message) {
		super(message);
	}

	/** 이 권한으로 볼 수 없는 화면 */
	public static class Forbidden extends PartnerException {

		private static final long serialVersionUID = 1L;

		public Forbidden(String message) {
			super(message);
		}
	}

	/** 맡지 않은 브랜드이거나 없는 주문·출고 (있는지조차 알려 주지 않음) */
	public static class NotFound extends PartnerException {

		private static final long serialVersionUID = 1L;

		public NotFound() {
			super("찾을 수 없습니다.");
		}
	}
}
