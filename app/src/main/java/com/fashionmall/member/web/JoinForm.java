package com.fashionmall.member.web;

import java.util.ArrayList;
import java.util.List;

/** 회원가입 화면 2~4단계 입력값 (오류가 나면 이 값으로 화면을 다시 채움, 비밀번호는 다시 채우지 않음) */
public class JoinForm {

	private List<String> terms = new ArrayList<>(); // 동의한 약관 유형
	private boolean smsMarketing;
	private boolean emailMarketing;
	private boolean pushMarketing;
	private boolean nightPushMarketing;
	private String memberId;
	private String password;
	private String passwordConfirm;
	private String email;
	private String nickname;
	private List<String> styles = new ArrayList<>(); // 고른 스타일 코드

	public List<String> getTerms() {
		return terms;
	}

	public void setTerms(List<String> terms) {
		this.terms = terms == null ? new ArrayList<>() : terms;
	}

	public boolean isSmsMarketing() {
		return smsMarketing;
	}

	public void setSmsMarketing(boolean smsMarketing) {
		this.smsMarketing = smsMarketing;
	}

	public boolean isEmailMarketing() {
		return emailMarketing;
	}

	public void setEmailMarketing(boolean emailMarketing) {
		this.emailMarketing = emailMarketing;
	}

	public boolean isPushMarketing() {
		return pushMarketing;
	}

	public void setPushMarketing(boolean pushMarketing) {
		this.pushMarketing = pushMarketing;
	}

	public boolean isNightPushMarketing() {
		return nightPushMarketing;
	}

	public void setNightPushMarketing(boolean nightPushMarketing) {
		this.nightPushMarketing = nightPushMarketing;
	}

	public String getMemberId() {
		return memberId;
	}

	public void setMemberId(String memberId) {
		this.memberId = memberId;
	}

	public String getPassword() {
		return password;
	}

	public void setPassword(String password) {
		this.password = password;
	}

	public String getPasswordConfirm() {
		return passwordConfirm;
	}

	public void setPasswordConfirm(String passwordConfirm) {
		this.passwordConfirm = passwordConfirm;
	}

	public String getEmail() {
		return email;
	}

	public void setEmail(String email) {
		this.email = email;
	}

	public String getNickname() {
		return nickname;
	}

	public void setNickname(String nickname) {
		this.nickname = nickname;
	}

	public List<String> getStyles() {
		return styles;
	}

	public void setStyles(List<String> styles) {
		this.styles = styles == null ? new ArrayList<>() : styles;
	}

}
