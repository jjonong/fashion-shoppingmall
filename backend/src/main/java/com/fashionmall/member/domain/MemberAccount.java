package com.fashionmall.member.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** [회원] member_account 테이블 한 행 */
public class MemberAccount {

	private String memberId; // 회원 아이디
	private String passwordHash; // 비밀번호(해시)
	private String memberName; // 회원 이름
	private String nickname; // 회원 닉네임
	private String email; // 이메일
	private String phoneEnc; // 회원 휴대폰 번호(암호화)
	private String phoneHash; // 회원 휴대폰 번호 검색값
	private LocalDate birthDate; // 회원 생년월일
	private String gender; // 회원 성별
	private String profileImageUrl; // 회원 프로필 사진 경로
	private String profileIntro; // 회원 소개글
	private String ciHash; // 회원 중복 가입 확인값(CI)
	private String joinChannel; // 회원 가입 경로
	private LocalDateTime verifiedAt; // 회원 본인인증일시
	private LocalDateTime emailVerifiedAt; // 이메일 인증일시
	private String gradeCode = "GREEN"; // 회원 등급 코드 (DB 기본값)
	private String status = "ACTIVE"; // 상태 (DB 기본값)
	private LocalDateTime suspendedUntil; // 정지 종료일시
	private LocalDateTime nicknameChangedAt; // 회원 닉네임 변경일시
	private LocalDateTime withdrawnAt; // 회원 탈퇴일시
	private String createdBy; // 등록자
	private String updatedBy; // 수정자
	private LocalDateTime createdAt; // 등록일시
	private LocalDateTime updatedAt; // 수정일시

	public String getMemberId() {
		return memberId;
	}

	public void setMemberId(String memberId) {
		this.memberId = memberId;
	}

	public String getPasswordHash() {
		return passwordHash;
	}

	public void setPasswordHash(String passwordHash) {
		this.passwordHash = passwordHash;
	}

	public String getMemberName() {
		return memberName;
	}

	public void setMemberName(String memberName) {
		this.memberName = memberName;
	}

	public String getNickname() {
		return nickname;
	}

	public void setNickname(String nickname) {
		this.nickname = nickname;
	}

	public String getEmail() {
		return email;
	}

	public void setEmail(String email) {
		this.email = email;
	}

	public String getPhoneEnc() {
		return phoneEnc;
	}

	public void setPhoneEnc(String phoneEnc) {
		this.phoneEnc = phoneEnc;
	}

	public String getPhoneHash() {
		return phoneHash;
	}

	public void setPhoneHash(String phoneHash) {
		this.phoneHash = phoneHash;
	}

	public LocalDate getBirthDate() {
		return birthDate;
	}

	public void setBirthDate(LocalDate birthDate) {
		this.birthDate = birthDate;
	}

	public String getGender() {
		return gender;
	}

	public void setGender(String gender) {
		this.gender = gender;
	}

	public String getProfileImageUrl() {
		return profileImageUrl;
	}

	public void setProfileImageUrl(String profileImageUrl) {
		this.profileImageUrl = profileImageUrl;
	}

	public String getProfileIntro() {
		return profileIntro;
	}

	public void setProfileIntro(String profileIntro) {
		this.profileIntro = profileIntro;
	}

	public String getCiHash() {
		return ciHash;
	}

	public void setCiHash(String ciHash) {
		this.ciHash = ciHash;
	}

	public String getJoinChannel() {
		return joinChannel;
	}

	public void setJoinChannel(String joinChannel) {
		this.joinChannel = joinChannel;
	}

	public LocalDateTime getVerifiedAt() {
		return verifiedAt;
	}

	public void setVerifiedAt(LocalDateTime verifiedAt) {
		this.verifiedAt = verifiedAt;
	}

	public LocalDateTime getEmailVerifiedAt() {
		return emailVerifiedAt;
	}

	public void setEmailVerifiedAt(LocalDateTime emailVerifiedAt) {
		this.emailVerifiedAt = emailVerifiedAt;
	}

	public String getGradeCode() {
		return gradeCode;
	}

	public void setGradeCode(String gradeCode) {
		this.gradeCode = gradeCode;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
	}

	public LocalDateTime getSuspendedUntil() {
		return suspendedUntil;
	}

	public void setSuspendedUntil(LocalDateTime suspendedUntil) {
		this.suspendedUntil = suspendedUntil;
	}

	public LocalDateTime getNicknameChangedAt() {
		return nicknameChangedAt;
	}

	public void setNicknameChangedAt(LocalDateTime nicknameChangedAt) {
		this.nicknameChangedAt = nicknameChangedAt;
	}

	public LocalDateTime getWithdrawnAt() {
		return withdrawnAt;
	}

	public void setWithdrawnAt(LocalDateTime withdrawnAt) {
		this.withdrawnAt = withdrawnAt;
	}

	public String getCreatedBy() {
		return createdBy;
	}

	public void setCreatedBy(String createdBy) {
		this.createdBy = createdBy;
	}

	public String getUpdatedBy() {
		return updatedBy;
	}

	public void setUpdatedBy(String updatedBy) {
		this.updatedBy = updatedBy;
	}

	public LocalDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(LocalDateTime createdAt) {
		this.createdAt = createdAt;
	}

	public LocalDateTime getUpdatedAt() {
		return updatedAt;
	}

	public void setUpdatedAt(LocalDateTime updatedAt) {
		this.updatedAt = updatedAt;
	}

}
