package com.fashionmall.community.dto;

import java.util.ArrayList;
import java.util.List;

import com.fashionmall.community.domain.ProductReview;
import com.fashionmall.community.domain.ProductReviewReply;

/** 리뷰 한 개를 화면에 그릴 값 */
public class ReviewView {

	private ProductReview review;
	private String writer; // 작성자 표시(아이디 앞 3자 + ***)
	private String optionLabel; // 구매 옵션(브랜드 색상 이름 / 사이즈)
	private String sizeFitLabel; // 사이즈 평가: 작아요/정사이즈/커요
	private String widthFitLabel; // 발볼 평가(신발): 좁아요/보통이에요/넓어요
	private boolean similar; // 보는 회원과 비슷한 체형
	private List<String> imageUrls = new ArrayList<>();
	private ProductReviewReply reply;
	private String reviewKey; // 도움돼요를 누를 때 리뷰를 가리키는 값 (주문 번호를 보내지 않으려고 서버 비밀 키 HMAC)
	private boolean mine; // 보는 회원이 쓴 리뷰 (도움돼요를 누를 수 없음)
	private boolean helpfulByMe; // 보는 회원이 도움돼요를 누름

	public String getReviewKey() {
		return reviewKey;
	}

	public void setReviewKey(String reviewKey) {
		this.reviewKey = reviewKey;
	}

	public boolean isMine() {
		return mine;
	}

	public void setMine(boolean mine) {
		this.mine = mine;
	}

	public boolean isHelpfulByMe() {
		return helpfulByMe;
	}

	public void setHelpfulByMe(boolean helpfulByMe) {
		this.helpfulByMe = helpfulByMe;
	}

	public ProductReview getReview() {
		return review;
	}

	public void setReview(ProductReview review) {
		this.review = review;
	}

	public String getWriter() {
		return writer;
	}

	public void setWriter(String writer) {
		this.writer = writer;
	}

	public String getOptionLabel() {
		return optionLabel;
	}

	public void setOptionLabel(String optionLabel) {
		this.optionLabel = optionLabel;
	}

	public String getSizeFitLabel() {
		return sizeFitLabel;
	}

	public void setSizeFitLabel(String sizeFitLabel) {
		this.sizeFitLabel = sizeFitLabel;
	}

	public String getWidthFitLabel() {
		return widthFitLabel;
	}

	public void setWidthFitLabel(String widthFitLabel) {
		this.widthFitLabel = widthFitLabel;
	}

	public boolean isSimilar() {
		return similar;
	}

	public void setSimilar(boolean similar) {
		this.similar = similar;
	}

	public List<String> getImageUrls() {
		return imageUrls;
	}

	public void setImageUrls(List<String> imageUrls) {
		this.imageUrls = imageUrls;
	}

	public ProductReviewReply getReply() {
		return reply;
	}

	public void setReply(ProductReviewReply reply) {
		this.reply = reply;
	}
}
