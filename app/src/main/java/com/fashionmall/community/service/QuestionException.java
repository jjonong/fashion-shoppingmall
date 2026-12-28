package com.fashionmall.community.service;

/** 문의를 쓰거나 고칠 수 없음 (화면에 그대로 보여 줄 문장) */
public class QuestionException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public QuestionException(String message) {
		super(message);
	}

	/** 보이지 않는 상품이거나 없는·남의 문의 */
	public static class NotFound extends QuestionException {

		private static final long serialVersionUID = 1L;

		public NotFound(String message) {
			super(message);
		}
	}
}
