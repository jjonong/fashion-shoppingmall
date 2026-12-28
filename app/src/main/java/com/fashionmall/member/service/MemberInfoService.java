package com.fashionmall.member.service;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.common.crypto.PersonalDataCrypto;
import com.fashionmall.common.practice.PracticeAccount;
import com.fashionmall.member.domain.MemberAccount;
import com.fashionmall.member.domain.MemberAddress;
import com.fashionmall.member.domain.MemberBody;
import com.fashionmall.member.domain.MemberStyle;
import com.fashionmall.member.domain.MemberGrade;
import com.fashionmall.member.domain.MemberGradeBenefit;
import com.fashionmall.member.domain.MemberNotificationSetting;
import com.fashionmall.member.domain.MemberSession;
import com.fashionmall.member.domain.MemberSocialAccount;
import com.fashionmall.member.domain.MemberTermsAgreement;
import com.fashionmall.member.domain.MemberWithdrawal;
import com.fashionmall.member.domain.Terms;
import com.fashionmall.member.dto.MyInfoView;
import com.fashionmall.member.dto.VerifiedIdentity;
import com.fashionmall.member.mapper.MemberAddressMapper;
import com.fashionmall.member.mapper.MemberInfoMapper;
import com.fashionmall.member.mapper.MemberLoginMapper;
import com.fashionmall.member.mapper.MemberMapper;
import com.fashionmall.member.mapper.TermsMapper;
import com.fashionmall.order.service.MyOrderService;
import com.fashionmall.order.service.OrderException;
import com.fashionmall.order.service.OrderSheetService;

/**
 * 마이페이지 회원 정보: 닉네임·비밀번호·이메일·휴대폰 변경, 배송지·환불 계좌·체형·알림 설정, 로그인 기기, 소셜 연동(연습용), 등급, 탈퇴.
 * <ul>
 * <li>닉네임: 바꾼 뒤 30일은 다시 바꿀 수 없음</li>
 * <li>비밀번호: 지금 비밀번호 확인, 지금 비밀번호와 직전 3개는 다시 쓸 수 없음, 바꾸면 이 기기를 뺀 자동 로그인을 모두 끊음</li>
 * <li>이메일·휴대폰: 화면이 인증(연습용 인증번호·본인인증)을 마친 값만 받음. 휴대폰은 가입한 본인(이름·생년월일·성별)이어야 함</li>
 * <li>알림 설정: 광고 수신을 처음 켜면 마케팅 약관 동의, 모두 끄면 동의 철회를 회원 약관 동의에 쌓음</li>
 * <li>소셜 연동: 실제 제공자 연동은 개발자 등록·키가 필요해 <b>연습용</b>(화면의 연습용 로그인 창에 적은 계정으로 제공자 회원 식별값을 만듦)</li>
 * <li>탈퇴: 끝나지 않은 주문이 없을 때만. 개인정보는 바로 파기·마스킹하고 법정 보관 기록(주문·결제·로그인 기록·상태 이력)만 남김</li>
 * </ul>
 */
@Service
public class MemberInfoService {

	public static final int NICKNAME_CHANGE_DAYS = 30;
	/** 지금 비밀번호와 함께 다시 쓸 수 없는 직전 비밀번호 수 (비밀번호 이력에 남기는 수) */
	public static final int PASSWORD_HISTORY_KEEP = 3;

	public static final Map<String, String> PROVIDERS = providers();
	public static final Map<String, String> WITHDRAW_REASONS = withdrawReasons();

	/** 탈퇴 때 행을 지우는 표 (설계서 탈퇴 규칙). 순서: 자식 → 부모 */
	static final List<String> WITHDRAW_DELETE_TABLES = List.of("product_like", "brand_like", "product_review_helpful", "product_restock_alert",
			"search_log", "cart_item", "member_session", "member_token", "member_password_history", "member_style", "member_terms_agreement",
			"member_notification_setting", "member_body", "member_address", "member_refund_account", "member_point", "member_social_account",
			"member_login");

	private static final SecureRandom RANDOM = new SecureRandom();

	private final MemberInfoMapper infoMapper;
	private final MemberMapper memberMapper;
	private final MemberAddressMapper addressMapper;
	private final MemberLoginMapper loginMapper;
	private final TermsMapper termsMapper;
	private final RefundAccountService refundAccounts;
	private final MyOrderService myOrderService;
	private final PersonalDataCrypto crypto;
	private final PasswordEncoder passwordEncoder;
	private final Clock clock;
	private final MemberGradeService gradeService;

	private final PracticeAccount practice;

	public MemberInfoService(MemberInfoMapper infoMapper, MemberMapper memberMapper, MemberAddressMapper addressMapper,
			MemberLoginMapper loginMapper, TermsMapper termsMapper, RefundAccountService refundAccounts, MyOrderService myOrderService,
			PersonalDataCrypto crypto, PasswordEncoder passwordEncoder, Clock clock, MemberGradeService gradeService, PracticeAccount practice) {
		this.practice = practice;
		this.infoMapper = infoMapper;
		this.memberMapper = memberMapper;
		this.addressMapper = addressMapper;
		this.loginMapper = loginMapper;
		this.termsMapper = termsMapper;
		this.refundAccounts = refundAccounts;
		this.myOrderService = myOrderService;
		this.crypto = crypto;
		this.passwordEncoder = passwordEncoder;
		this.clock = clock;
		this.gradeService = gradeService;
	}

	private static Map<String, String> providers() {
		Map<String, String> m = new LinkedHashMap<>();
		m.put("KAKAO", "카카오");
		m.put("NAVER", "네이버");
		m.put("GOOGLE", "Google");
		m.put("APPLE", "Apple");
		m.put("FACEBOOK", "Facebook");
		m.put("INSTAGRAM", "Instagram");
		return m;
	}

	private static Map<String, String> withdrawReasons() {
		Map<String, String> m = new LinkedHashMap<>();
		m.put("LOW_USAGE", "이용 빈도 낮음");
		m.put("NO_PRODUCT", "원하는 상품 없음");
		m.put("PRICE", "가격 불만");
		m.put("DELIVERY", "배송 불만");
		m.put("SERVICE", "서비스 불만");
		m.put("PRIVACY", "개인정보 우려");
		m.put("REJOIN", "재가입 예정");
		m.put("ETC", "기타");
		return m;
	}

	// ================================================================ 보기

	/**
	 * @param currentToken 이 기기의 자동 로그인 토큰 (로그인 기기 목록에서 "이 기기" 표시, 없으면 null)
	 */
	@Transactional(readOnly = true)
	public MyInfoView.Info info(String memberId, String currentToken) {
		MemberAccount a = active(memberId);
		LocalDateTime now = now();
		LocalDate changeable = a.getNicknameChangedAt() == null ? null
				: a.getNicknameChangedAt().toLocalDate().plusDays(NICKNAME_CHANGE_DAYS);
		MyInfoView.Account account = new MyInfoView.Account(a.getMemberId(), a.getMemberName(), maskPhone(decrypt(a.getPhoneEnc())),
				a.getBirthDate(), "F".equals(a.getGender()) ? "여" : "남", date(a.getVerifiedAt()), a.getEmail(), date(a.getEmailVerifiedAt()),
				a.getNickname(), changeable != null && changeable.isAfter(now.toLocalDate()) ? changeable : null, date(a.getCreatedAt()));

		List<MyInfoView.Address> addresses = addressMapper.findByMember(memberId).stream().map(this::address).toList();

		MemberBody b = memberMapper.findBody(memberId);
		MyInfoView.Body body = b == null ? null
				: new MyInfoView.Body(b.getHeightCm(), b.getWeightKg(), b.getTopSize(), b.getBottomSize(), b.getShoeSizeMm(),
						"Y".equals(b.getIsReviewPublic()));

		MemberNotificationSetting n = infoMapper.findNotification(memberId);
		MyInfoView.Notification notification = n == null ? null
				: new MyInfoView.Notification(y(n.getIsSmsMarketing()), y(n.getIsEmailMarketing()), y(n.getIsPushMarketing()),
						y(n.getIsNightPushMarketing()), y(n.getIsLikeAlert()), date(n.getMarketingAgreedAt()));

		String currentHash = currentToken == null || currentToken.isBlank() ? null : MemberLoginService.sha256(currentToken);
		List<MyInfoView.Device> devices = infoMapper.findActiveSessions(memberId, now).stream()
				.map(s -> new MyInfoView.Device(s.getSessionNo(), s.getDeviceName() == null ? "알 수 없는 기기" : s.getDeviceName(),
						"MOBILE_WEB".equals(s.getLoginChannel()) ? "모바일 웹" : "PC 웹", s.getIpAddress(), s.getLastUsedAt(), s.getCreatedAt(),
						s.getRefreshTokenHash().equals(currentHash)))
				.toList();

		Map<String, MemberSocialAccount> linked = infoMapper.findSocials(memberId).stream()
				.collect(Collectors.toMap(MemberSocialAccount::getProvider, x -> x));
		List<MyInfoView.Social> socials = PROVIDERS.entrySet().stream().map(e -> {
			MemberSocialAccount s = linked.get(e.getKey());
			return new MyInfoView.Social(e.getKey(), e.getValue(), s != null, s == null ? null : s.getProviderEmail(),
					s == null ? null : date(s.getCreatedAt()));
		}).toList();

		Map<String, List<String>> benefits = new LinkedHashMap<>();
		for (MemberGradeBenefit gb : infoMapper.findGradeBenefits()) {
			benefits.computeIfAbsent(gb.getGradeCode(), k -> new ArrayList<>()).add(gb.getTitle());
		}
		List<MyInfoView.Grade> grades = memberMapper.findActiveGrades().stream()
				.map(g -> grade(g, a.getGradeCode(), benefits.getOrDefault(g.getGradeCode(), List.of()))).toList();

		var summary = myOrderService.summary(memberId);
		return new MyInfoView.Info(summary, account, addresses, OrderSheetService.MAX_ADDRESSES,
				refundAccounts.view(memberId), RefundAccountService.banks(), body, notification, devices, socials, grades, gradeService.status(memberId),
				WITHDRAW_REASONS.entrySet().stream().map(e -> new MyInfoView.Code(e.getKey(), e.getValue())).toList(),
				infoMapper.countOpenOrders(memberId), summary.pointBalance());
	}

	private static MyInfoView.Grade grade(MemberGrade g, String current, List<String> benefits) {
		return new MyInfoView.Grade(g.getGradeCode(), g.getGradeName(), g.getMinScore(), g.getPointRate().stripTrailingZeros().toPlainString(),
				g.getSlogan(), g.getGradeCode().equals(current), benefits);
	}

	private MyInfoView.Address address(MemberAddress a) {
		String phone = decrypt(a.getRecipientPhoneEnc());
		return new MyInfoView.Address(a.getAddressNo(), a.getAddressName(), a.getRecipientName(), phone, maskPhone(phone), a.getZipcode(),
				a.getAddress1(), a.getAddress2(), "Y".equals(a.getIsDefault()), a.getDeliveryRequest());
	}

	// ================================================================ 닉네임 · 비밀번호

	@Transactional
	public void changeNickname(String memberId, String nickname) {
		MemberAccount a = lockActive(memberId);
		String n = nickname == null ? "" : nickname.strip();
		LocalDateTime now = now();
		if (n.equals(a.getNickname())) {
			throw new MemberInfoException("지금 쓰는 닉네임과 같습니다.");
		}
		if (a.getNicknameChangedAt() != null && a.getNicknameChangedAt().plusDays(NICKNAME_CHANGE_DAYS).isAfter(now)) {
			throw new MemberInfoException("닉네임은 바꾼 뒤 " + NICKNAME_CHANGE_DAYS + "일 동안 다시 바꿀 수 없습니다. ("
					+ a.getNicknameChangedAt().toLocalDate().plusDays(NICKNAME_CHANGE_DAYS) + "부터)");
		}
		if (!MemberRules.NICKNAME.matcher(n).matches()) {
			throw new MemberInfoException("닉네임은 2~12자 한글·영문·숫자·_로 입력해 주세요.");
		}
		if (n.toLowerCase().startsWith(MemberRules.WITHDRAWN_NICKNAME_PREFIX)) {
			throw new MemberInfoException("deleted_로 시작하는 닉네임은 쓸 수 없습니다.");
		}
		// 대소문자만 바꾸는 것은 허용 (UNIQUE는 대소문자를 구분하지 않아 자기 행과 부딪히지 않음)
		if (!n.equalsIgnoreCase(a.getNickname()) && memberMapper.existsNickname(n)) {
			throw new MemberInfoException("이미 사용 중인 닉네임입니다.");
		}
		try {
			infoMapper.updateNickname(memberId, n, now);
		} catch (DuplicateKeyException e) {
			throw new MemberInfoException("이미 사용 중인 닉네임입니다.");
		}
	}

	/**
	 * @param currentToken 이 기기의 자동 로그인 토큰 (이 기기 자동 로그인은 남김, 없으면 null)
	 * @return 끊은 다른 기기 자동 로그인 수
	 */
	@Transactional
	public int changePassword(String memberId, String current, String next, String confirm, String currentToken) {
		notPractice(memberId);
		MemberAccount a = lockActive(memberId);
		if (current == null || a.getPasswordHash() == null || !passwordEncoder.matches(current, a.getPasswordHash())) {
			throw new MemberInfoException("지금 비밀번호가 맞지 않습니다.");
		}
		String problem = MemberRules.passwordProblem(next, memberId);
		if (problem != null) {
			throw new MemberInfoException(problem);
		}
		if (!next.equals(confirm)) {
			throw new MemberInfoException("새 비밀번호가 서로 다릅니다.");
		}
		if (passwordEncoder.matches(next, a.getPasswordHash())) {
			throw new MemberInfoException("지금 비밀번호와 다른 비밀번호를 입력해 주세요.");
		}
		for (String old : infoMapper.findPasswordHistory(memberId)) {
			if (passwordEncoder.matches(next, old)) {
				throw new MemberInfoException("최근에 쓴 비밀번호는 다시 쓸 수 없습니다. (지금 비밀번호와 직전 " + PASSWORD_HISTORY_KEEP + "개)");
			}
		}
		infoMapper.insertPasswordHistory(memberId, a.getPasswordHash());
		infoMapper.deleteOldPasswordHistory(memberId, PASSWORD_HISTORY_KEEP);
		infoMapper.updatePassword(memberId, passwordEncoder.encode(next));
		return infoMapper.revokeSessions(memberId, currentSessionNo(memberId, currentToken), now(), memberId);
	}

	// ================================================================ 이메일 · 휴대폰 (인증을 마친 값)

	/** 이메일 변경 전 확인 (인증번호를 보내기 전): 형식·지금 이메일과 같음·다른 회원 사용 */
	@Transactional(readOnly = true)
	public String checkNewEmail(String memberId, String email) {
		MemberAccount a = active(memberId);
		String e = email == null ? "" : email.strip();
		if (e.length() > MemberRules.EMAIL_MAX || !MemberRules.EMAIL.matcher(e).matches()) {
			throw new MemberInfoException("이메일 주소를 확인해 주세요.");
		}
		if (e.equalsIgnoreCase(a.getEmail())) {
			throw new MemberInfoException("지금 쓰는 이메일과 같습니다.");
		}
		if (memberMapper.existsEmail(e)) {
			throw new MemberInfoException("이미 가입된 이메일입니다.");
		}
		return e;
	}

	@Transactional
	public void changeEmail(String memberId, String verifiedEmail) {
		lockActive(memberId);
		String e = checkNewEmail(memberId, verifiedEmail);
		try {
			infoMapper.updateEmail(memberId, e, now());
		} catch (DuplicateKeyException ex) {
			throw new MemberInfoException("이미 가입된 이메일입니다.");
		}
	}

	/** 휴대폰 변경: 다시 본인인증한 결과가 가입한 본인(이름·생년월일·성별)이어야 함 */
	@Transactional
	public void changePhone(String memberId, VerifiedIdentity identity) {
		MemberAccount a = lockActive(memberId);
		if (identity == null) {
			throw new MemberInfoException("본인인증을 먼저 해 주세요.");
		}
		if (!identity.name().equals(a.getMemberName()) || !identity.birthDate().equals(a.getBirthDate())
				|| !identity.gender().equals(a.getGender())) {
			throw new MemberInfoException("가입한 본인 정보(이름·생년월일·성별)와 다릅니다. 본인 명의 휴대폰으로 인증해 주세요.");
		}
		String phone = identity.phone().replaceAll("\\D", "");
		String phoneHash = crypto.hmac(phone);
		if (phoneHash.equals(a.getPhoneHash())) {
			throw new MemberInfoException("지금 쓰는 휴대폰 번호와 같습니다.");
		}
		// 연습용 CI는 휴대폰 번호로 만들어 번호가 바뀌면 함께 바뀜 (실제 CI는 사람마다 하나)
		String ciHash = crypto.hmac(identity.ci());
		if (infoMapper.existsOtherCi(memberId, ciHash)) {
			throw new MemberInfoException("이 휴대폰 번호로 본인인증한 다른 계정이 있습니다.");
		}
		infoMapper.updatePhone(memberId, crypto.encrypt(phone), phoneHash, ciHash, identity.verifiedAt());
	}

	// ================================================================ 배송지

	public record AddressInput(String addressName, String recipientName, String phone, String zipcode, String address1, String address2,
			String deliveryRequest, Boolean makeDefault) {
	}

	@Transactional
	public void saveAddress(String memberId, Integer addressNo, AddressInput in) {
		active(memberId);
		MemberAddress a;
		boolean adding = addressNo == null;
		if (adding) {
			int count = addressMapper.count(memberId);
			if (count >= OrderSheetService.MAX_ADDRESSES) {
				throw new MemberInfoException("배송지는 " + OrderSheetService.MAX_ADDRESSES + "개까지 저장할 수 있습니다.");
			}
			a = new MemberAddress();
			a.setMemberId(memberId);
			a.setAddressNo(addressMapper.nextNo(memberId));
			a.setIsDefault(count == 0 ? "Y" : "N");
			a.setCreatedBy(memberId);
		} else {
			a = addressMapper.find(memberId, addressNo);
			if (a == null) {
				throw new MemberInfoException("배송지를 찾을 수 없습니다.");
			}
		}
		String name = trim(in.recipientName());
		String phone = in.phone() == null ? "" : in.phone().replaceAll("\\D", "");
		String zipcode = trim(in.zipcode());
		String address1 = trim(in.address1());
		String address2 = trim(in.address2());
		String addressName = trim(in.addressName());
		String request = trim(in.deliveryRequest());
		if (name == null || name.length() > 50) {
			throw new MemberInfoException("받는 분 이름을 50자 안으로 입력해 주세요.");
		}
		if (!phone.matches("01\\d{8,9}")) {
			throw new MemberInfoException("받는 분 휴대폰 번호를 확인해 주세요.");
		}
		if (zipcode == null || !zipcode.matches("\\d{5}") || address1 == null) {
			throw new MemberInfoException("주소 찾기로 우편번호와 주소를 입력해 주세요.");
		}
		if (address1.length() > 200 || (address2 != null && address2.length() > 200)) {
			throw new MemberInfoException("주소가 너무 깁니다.");
		}
		if (addressName != null && addressName.length() > 20) {
			throw new MemberInfoException("배송지 이름은 20자까지 쓸 수 있습니다.");
		}
		if (request != null && request.length() > 100) {
			throw new MemberInfoException("배송 요청사항은 100자까지 쓸 수 있습니다.");
		}
		if (Boolean.TRUE.equals(in.makeDefault()) && !"Y".equals(a.getIsDefault())) {
			addressMapper.clearDefault(memberId, memberId); // 회원당 기본 배송지 1개 (함수 기반 UNIQUE)
			a.setIsDefault("Y");
		}
		a.setAddressName(addressName);
		a.setRecipientName(name);
		a.setRecipientPhoneEnc(crypto.encrypt(phone));
		a.setZipcode(zipcode);
		a.setAddress1(address1);
		a.setAddress2(address2);
		a.setDeliveryRequest(request);
		a.setUpdatedBy(memberId);
		if (adding) {
			addressMapper.insert(a);
		} else {
			addressMapper.update(a);
		}
	}

	/** 지우면 행 삭제 (지난 주문은 주문 배송지 스냅샷이라 그대로). 기본 배송지를 지우면 가장 최근 배송지가 기본 */
	@Transactional
	public void deleteAddress(String memberId, int addressNo) {
		active(memberId);
		MemberAddress a = addressMapper.find(memberId, addressNo);
		if (a == null) {
			throw new MemberInfoException("배송지를 찾을 수 없습니다.");
		}
		addressMapper.delete(memberId, addressNo);
		if ("Y".equals(a.getIsDefault())) {
			addressMapper.makeLatestDefault(memberId, memberId);
		}
	}

	// ================================================================ 환불 계좌 · 체형 · 알림

	@Transactional
	public void saveRefundAccount(String memberId, String bankCode, String accountNo, String holder) {
		active(memberId);
		try {
			refundAccounts.save(memberId, bankCode, accountNo, holder, now());
		} catch (OrderException e) {
			throw new MemberInfoException(e.getMessage());
		}
	}

	@Transactional
	public void deleteRefundAccount(String memberId) {
		active(memberId);
		infoMapper.deleteRows("member_refund_account", memberId);
	}

	public record BodyInput(Integer heightCm, Integer weightKg, String topSize, String bottomSize, Integer shoeSizeMm, Boolean reviewPublic) {
	}

	/** 모든 칸을 비우면 체형 정보 삭제 */
	@Transactional
	public void saveBody(String memberId, BodyInput in) {
		active(memberId);
		String top = trim(in.topSize());
		String bottom = trim(in.bottomSize());
		if (in.heightCm() == null && in.weightKg() == null && top == null && bottom == null && in.shoeSizeMm() == null) {
			infoMapper.deleteBody(memberId);
			return;
		}
		range(in.heightCm(), 100, 250, "키는 100~250cm로 입력해 주세요.");
		range(in.weightKg(), 20, 250, "몸무게는 20~250kg으로 입력해 주세요.");
		range(in.shoeSizeMm(), 200, 320, "신발 사이즈는 200~320mm로 입력해 주세요.");
		if (in.shoeSizeMm() != null && in.shoeSizeMm() % 5 != 0) {
			throw new MemberInfoException("신발 사이즈는 5mm 단위로 입력해 주세요.");
		}
		if ((top != null && top.length() > 10) || (bottom != null && bottom.length() > 10)) {
			throw new MemberInfoException("평소 사이즈는 10자까지 쓸 수 있습니다.");
		}
		MemberBody b = new MemberBody();
		b.setMemberId(memberId);
		b.setHeightCm(in.heightCm());
		b.setWeightKg(in.weightKg());
		b.setTopSize(top);
		b.setBottomSize(bottom);
		b.setShoeSizeMm(in.shoeSizeMm());
		b.setIsReviewPublic(Boolean.FALSE.equals(in.reviewPublic()) ? "N" : "Y");
		b.setCreatedBy(memberId);
		b.setUpdatedBy(memberId);
		infoMapper.saveBody(b);
	}

	/** 좋아하는 스타일 (최대 3개, 비우면 지움): 지우고 다시 넣음 */
	@Transactional
	public void saveStyles(String memberId, List<String> codes) {
		active(memberId);
		List<String> styles = codes == null ? List.of() : codes.stream().filter(java.util.Objects::nonNull).distinct().toList();
		if (styles.size() > MemberRules.MAX_STYLES) {
			throw new MemberInfoException("스타일은 최대 " + MemberRules.MAX_STYLES + "개까지 고를 수 있습니다.");
		}
		if (!styles.isEmpty() && memberMapper.countActiveStyles(styles) != styles.size()) {
			throw new MemberInfoException("고를 수 없는 스타일이 있습니다.");
		}
		infoMapper.deleteStyles(memberId);
		if (!styles.isEmpty()) {
			memberMapper.insertStyles(styles.stream().map(code -> {
				MemberStyle s = new MemberStyle();
				s.setMemberId(memberId);
				s.setStyleCode(code);
				s.setCreatedBy(memberId);
				s.setUpdatedBy(memberId);
				return s;
			}).toList());
		}
	}

	public record NotificationInput(boolean sms, boolean email, boolean push, boolean nightPush, boolean likeAlert) {
	}

	/**
	 * @param ipAddress 마케팅 동의·철회 기록의 접속 IP
	 */
	@Transactional
	public void saveNotification(String memberId, NotificationInput in, String ipAddress) {
		active(memberId);
		if (in.nightPush() && !in.push()) {
			throw new MemberInfoException("야간 광고 푸시는 앱 푸시 광고 수신을 켜야 고를 수 있습니다.");
		}
		MemberNotificationSetting n = infoMapper.findNotification(memberId);
		if (n == null) {
			throw new IllegalStateException("회원 알림 설정 행이 없음: " + memberId);
		}
		LocalDateTime now = now();
		boolean before = y(n.getIsSmsMarketing()) || y(n.getIsEmailMarketing()) || y(n.getIsPushMarketing());
		boolean after = in.sms() || in.email() || in.push();
		n.setIsSmsMarketing(yn(in.sms()));
		n.setIsEmailMarketing(yn(in.email()));
		n.setIsPushMarketing(yn(in.push()));
		n.setIsNightPushMarketing(yn(in.nightPush()));
		n.setIsLikeAlert(yn(in.likeAlert()));
		if (after != before) {
			// 광고 수신을 처음 켜면 동의, 모두 끄면 철회 (2년 재확인 기준일도 새로)
			n.setMarketingAgreedAt(after ? now : null);
			n.setMarketingNoticeSentAt(null);
			agreeMarketing(memberId, after, ipAddress, now);
		}
		n.setUpdatedBy(memberId);
		infoMapper.updateNotification(n);
	}

	private void agreeMarketing(String memberId, boolean agreed, String ipAddress, LocalDateTime now) {
		Terms marketing = termsMapper.findCurrent("JOIN", now).stream().filter(t -> "MARKETING".equals(t.getTermsType())).findFirst()
				.orElse(null);
		if (marketing == null) {
			return;
		}
		MemberTermsAgreement a = new MemberTermsAgreement();
		a.setMemberId(memberId);
		a.setAgreementNo(termsMapper.nextAgreementNo(memberId));
		a.setTermsType(marketing.getTermsType());
		a.setVersion(marketing.getVersion());
		a.setIsAgreed(yn(agreed));
		a.setIpAddress(ipAddress == null ? "" : ipAddress);
		a.setCreatedBy(memberId);
		a.setUpdatedBy(memberId);
		termsMapper.insertAgreements(List.of(a));
	}

	// ================================================================ 로그인 기기

	/** 다른 기기 자동 로그인 끊기 (sessionNo가 null이면 이 기기를 뺀 전부) */
	@Transactional
	public int revokeDevice(String memberId, Integer sessionNo, String currentToken) {
		active(memberId);
		LocalDateTime now = now();
		if (sessionNo == null) {
			return infoMapper.revokeSessions(memberId, currentSessionNo(memberId, currentToken), now, memberId);
		}
		if (infoMapper.findSessionHash(memberId, sessionNo) == null) {
			throw new MemberInfoException("로그인 기기를 찾을 수 없습니다.");
		}
		return loginMapper.revokeSession(memberId, sessionNo, now, memberId);
	}

	private Integer currentSessionNo(String memberId, String currentToken) {
		if (currentToken == null || currentToken.isBlank() || currentToken.length() > 100) {
			return null;
		}
		MemberSession s = loginMapper.findSessionByToken(MemberLoginService.sha256(currentToken));
		return s != null && s.getMemberId().equals(memberId) ? s.getSessionNo() : null;
	}

	// ================================================================ 소셜 연동 (연습용)

	/** 연습용 제공자 회원 식별값: 연습용 로그인 창에 적은 계정으로 만든 값 (같은 계정 = 같은 값) */
	public String practiceProviderUserId(String provider, String account) {
		return "DEMO-" + crypto.hmac("social|" + provider + "|" + account.strip().toLowerCase()).substring(0, 40);
	}

	/** 연습용 로그인 창 입력 확인: 이메일 형식 계정 */
	public static String practiceAccount(String provider, String account) {
		if (provider == null || !PROVIDERS.containsKey(provider)) {
			throw new MemberInfoException("연동할 수 없는 서비스입니다.");
		}
		String a = account == null ? "" : account.strip();
		if (a.length() > MemberRules.EMAIL_MAX || !MemberRules.EMAIL.matcher(a).matches()) {
			throw new MemberInfoException(PROVIDERS.get(provider) + " 계정(이메일)을 확인해 주세요.");
		}
		return a;
	}

	@Transactional
	public void linkSocial(String memberId, String provider, String account) {
		active(memberId);
		String a = practiceAccount(provider, account);
		String providerUserId = practiceProviderUserId(provider, a);
		MemberSocialAccount owner = infoMapper.findSocialOwner(provider, providerUserId);
		if (owner != null) {
			throw new MemberInfoException(owner.getMemberId().equals(memberId) ? "이미 연동한 계정입니다."
					: "이 " + PROVIDERS.get(provider) + " 계정은 다른 회원과 연동되어 있습니다.");
		}
		if (infoMapper.findSocials(memberId).stream().anyMatch(s -> s.getProvider().equals(provider))) {
			throw new MemberInfoException(PROVIDERS.get(provider) + "는 이미 연동되어 있습니다. 해제한 뒤 다른 계정으로 연동해 주세요.");
		}
		MemberSocialAccount s = new MemberSocialAccount();
		s.setMemberId(memberId);
		s.setProvider(provider);
		s.setProviderUserId(providerUserId);
		s.setProviderEmail(a);
		s.setRefreshTokenEnc(crypto.encrypt(practiceRefreshToken())); // 연동 해제 API에 쓸 토큰 (연습용 값)
		s.setCreatedBy(memberId);
		s.setUpdatedBy(memberId);
		try {
			infoMapper.insertSocial(s);
		} catch (DuplicateKeyException e) {
			throw new MemberInfoException("이 " + PROVIDERS.get(provider) + " 계정은 다른 회원과 연동되어 있습니다.");
		}
	}

	/** 연동 해제: 실제로는 제공자 해제 API(리프레시 토큰)를 부른 뒤 행 삭제. 모든 회원이 비밀번호가 있어 언제든 해제 가능 */
	@Transactional
	public void unlinkSocial(String memberId, String provider) {
		active(memberId);
		if (infoMapper.deleteSocial(memberId, provider) == 0) {
			throw new MemberInfoException("연동하지 않은 서비스입니다.");
		}
	}

	private static String practiceRefreshToken() {
		byte[] b = new byte[24];
		RANDOM.nextBytes(b);
		return "practice-" + Base64.getUrlEncoder().withoutPadding().encodeToString(b);
	}

	// ================================================================ 탈퇴

	public record WithdrawInput(String password, String reasonType, String freeText) {
	}

	/**
	 * 탈퇴: 비밀번호 확인, 끝나지 않은 주문이 없을 때만. 한 트랜잭션에서
	 * 남은 포인트 소멸 기록 → 찜·브랜드 찜·도움돼요 수 캐시 감소 → 리뷰의 작성 당시 체형 지움 → 주문에 안 쓴 쿠폰 삭제
	 * → 개인정보 표 행 삭제(소셜 연동은 제공자 해제 후) → 회원 마스킹(아이디는 남겨 재사용 막음) → 상태 이력 → 탈퇴 정보(CI는 30일 재가입 제한용).
	 * 주문·결제·리뷰 내용·로그인 기록(3개월)·포인트 내역은 남김.
	 */
	@Transactional
	public void withdraw(String memberId, WithdrawInput in) {
		notPractice(memberId);
		MemberAccount a = lockActive(memberId);
		if (in.password() == null || a.getPasswordHash() == null || !passwordEncoder.matches(in.password(), a.getPasswordHash())) {
			throw new MemberInfoException("비밀번호가 맞지 않습니다.");
		}
		if (in.reasonType() == null || !WITHDRAW_REASONS.containsKey(in.reasonType())) {
			throw new MemberInfoException("탈퇴 사유를 골라 주세요.");
		}
		String text = trim(in.freeText());
		if (text != null && text.length() > 500) {
			throw new MemberInfoException("의견은 500자까지 쓸 수 있습니다.");
		}
		if (infoMapper.countOpenOrders(memberId) > 0) {
			throw new MemberInfoException("진행 중인 주문·취소·반품이 있어 탈퇴할 수 없습니다. 구매 확정하거나 처리가 끝난 뒤 탈퇴해 주세요.");
		}
		LocalDateTime now = now();

		Integer point = infoMapper.findPointBalance(memberId);
		if (point != null && point > 0) {
			infoMapper.insertPointExpire(memberId, point);
		}
		infoMapper.zeroPointRemaining(memberId);
		infoMapper.decreaseProductLikes(memberId);
		infoMapper.decreaseBrandLikes(memberId);
		infoMapper.decreaseHelpful(memberId);
		infoMapper.clearReviewBody(memberId);
		infoMapper.deleteUnusedCoupons(memberId);
		// 소셜 연동: 실제로는 여기서 제공자 연동 해제 API를 부름 (연습용이라 생략)
		for (String table : WITHDRAW_DELETE_TABLES) {
			infoMapper.deleteRows(table, memberId);
		}
		infoMapper.maskAccount(memberId, now);
		infoMapper.insertStatusHistory(memberId, a.getStatus(), "WITHDRAWN", WITHDRAW_REASONS.get(in.reasonType()));
		MemberWithdrawal w = new MemberWithdrawal();
		w.setMemberId(memberId);
		w.setWithdrawReasonType(in.reasonType());
		w.setWithdrawFreeText(text);
		w.setCiHash(a.getCiHash());
		w.setCreatedBy(memberId);
		w.setUpdatedBy(memberId);
		w.setCreatedAt(now);
		infoMapper.insertWithdrawal(w);
	}

	// ================================================================

	private MemberAccount active(String memberId) {
		MemberAccount a = memberMapper.findById(memberId);
		if (a == null || !"ACTIVE".equals(a.getStatus())) {
			throw new MemberInfoException("이용 중인 회원이 아닙니다.");
		}
		return a;
	}

	private void notPractice(String memberId) {
		if (practice.is(memberId)) {
			throw new MemberInfoException(PracticeAccount.BLOCKED);
		}
	}

	private MemberAccount lockActive(String memberId) {
		MemberAccount a = infoMapper.lockAccount(memberId);
		if (a == null || !"ACTIVE".equals(a.getStatus())) {
			throw new MemberInfoException("이용 중인 회원이 아닙니다.");
		}
		return a;
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock).withNano(0);
	}

	private String decrypt(String enc) {
		if (enc == null) {
			return null;
		}
		try {
			return crypto.decrypt(enc);
		} catch (RuntimeException e) {
			return null; // 기초 데이터의 가짜 암호문
		}
	}

	static String maskPhone(String p) {
		if (p == null || p.length() < 10) {
			return "010-****-****";
		}
		return p.substring(0, 3) + "-****-" + p.substring(p.length() - 4);
	}

	private static void range(Integer v, int min, int max, String message) {
		if (v != null && (v < min || v > max)) {
			throw new MemberInfoException(message);
		}
	}

	private static LocalDate date(LocalDateTime t) {
		return t == null ? null : t.toLocalDate();
	}

	private static boolean y(String v) {
		return "Y".equals(v);
	}

	private static String yn(boolean v) {
		return v ? "Y" : "N";
	}

	private static String trim(String s) {
		if (s == null) {
			return null;
		}
		String t = s.strip();
		return t.isEmpty() ? null : t;
	}
}
