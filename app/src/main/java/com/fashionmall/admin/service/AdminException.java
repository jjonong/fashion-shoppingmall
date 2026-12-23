package com.fashionmall.admin.service;

/** 운영자 페이지에서 처리할 수 없는 요청 (화면에 그대로 보여 줄 문장) */
public class AdminException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public AdminException(String message) {
		super(message);
	}

	public static class NotFound extends AdminException {

		private static final long serialVersionUID = 1L;

		public NotFound() {
			super("찾을 수 없습니다.");
		}
	}
}
