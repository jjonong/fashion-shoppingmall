package com.fashionmall.community.dto;

import java.util.ArrayList;
import java.util.List;

import com.fashionmall.member.domain.MemberBody;

/** 상품 상세의 리뷰 영역: 거른 리뷰 목록 + 조건별 개수 */
public class ReviewSection {

	private List<ReviewView> reviews = new ArrayList<>();
	private boolean photo; // 포토 리뷰만
	private boolean similar; // 나와 비슷한 체형만
	private int total; // 전체 리뷰 수
	private int photoCount; // 포토 리뷰 수
	private int similarCount; // 나와 비슷한 체형 수
	private int bothCount; // 포토 리뷰이면서 비슷한 체형 수
	private MemberBody me; // 보는 회원의 체형(로그인·체형 입력 회원만)
	private int range; // 비슷한 체형 범위: 키 ±cm · 몸무게 ±kg

	/** 지금 조건에 맞는 리뷰 수 */
	public int getShownCount() {
		return reviews.size();
	}

	public String getFilterLabel() {
		if (photo && similar) {
			return "포토 리뷰 · 나와 비슷한 체형";
		}
		return photo ? "포토 리뷰" : similar ? "나와 비슷한 체형" : "전체";
	}

	public List<ReviewView> getReviews() {
		return reviews;
	}

	public void setReviews(List<ReviewView> reviews) {
		this.reviews = reviews;
	}

	public boolean isPhoto() {
		return photo;
	}

	public void setPhoto(boolean photo) {
		this.photo = photo;
	}

	public boolean isSimilar() {
		return similar;
	}

	public void setSimilar(boolean similar) {
		this.similar = similar;
	}

	public int getTotal() {
		return total;
	}

	public void setTotal(int total) {
		this.total = total;
	}

	public int getPhotoCount() {
		return photoCount;
	}

	public void setPhotoCount(int photoCount) {
		this.photoCount = photoCount;
	}

	public int getSimilarCount() {
		return similarCount;
	}

	public void setSimilarCount(int similarCount) {
		this.similarCount = similarCount;
	}

	public int getBothCount() {
		return bothCount;
	}

	public void setBothCount(int bothCount) {
		this.bothCount = bothCount;
	}

	public MemberBody getMe() {
		return me;
	}

	public void setMe(MemberBody me) {
		this.me = me;
	}

	public int getRange() {
		return range;
	}

	public void setRange(int range) {
		this.range = range;
	}
}
