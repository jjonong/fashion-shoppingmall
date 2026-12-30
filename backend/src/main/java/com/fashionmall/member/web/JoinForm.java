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
	private String emailLocal;
	private String emailDomain;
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

	/** 화면은 이메일을 아이디 칸·도메인 칸으로 나눠 받는다. 두 칸 중 하나라도 오면 합쳐서 쓴다 (하나가 비면 빈 값 → 형식 오류) */
	public String getEmail() {
		if (emailLocal == null && emailDomain == null) {
			return email;
		}
		String local = emailLocal == null ? "" : emailLocal.strip();
		String domain = emailDomain == null ? "" : emailDomain.strip();
		return local.isEmpty() || domain.isEmpty() ? "" : local + "@" + domain;
	}

	public void setEmail(String email) {
		this.email = email;
	}

	/** 이메일 @ 앞 */
	public String getEmailLocal() {
		if (emailLocal == null && email != null && email.contains("@")) {
			return email.substring(0, email.lastIndexOf('@'));
		}
		return emailLocal;
	}

	public void setEmailLocal(String emailLocal) {
		this.emailLocal = emailLocal;
	}

	/** 이메일 @ 뒤 (도메인) */
	public String getEmailDomain() {
		if (emailDomain == null && email != null && email.contains("@")) {
			return email.substring(email.lastIndexOf('@') + 1);
		}
		return emailDomain;
	}

	public void setEmailDomain(String emailDomain) {
		this.emailDomain = emailDomain;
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
