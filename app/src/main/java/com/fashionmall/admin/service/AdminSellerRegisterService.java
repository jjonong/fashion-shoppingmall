package com.fashionmall.admin.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.Set;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import com.fashionmall.admin.dto.AdminSellerView;
import com.fashionmall.admin.dto.AdminView;
import com.fashionmall.admin.mapper.AdminSellerMapper;
import com.fashionmall.admin.web.AdminPrincipal;
import com.fashionmall.brand.domain.Brand;
import com.fashionmall.brand.domain.BrandShippingPolicy;
import com.fashionmall.brand.domain.BrandUser;
import com.fashionmall.brand.domain.Seller;
import com.fashionmall.brand.mapper.PartnerMapper;
import com.fashionmall.brand.mapper.SettlementMapper;
import com.fashionmall.common.crypto.PersonalDataCrypto;
import com.fashionmall.common.security.DeviceLogin;
import com.fashionmall.common.security.DeviceLogin.Desk;
import com.fashionmall.common.practice.PracticeAccount;
import com.fashionmall.common.security.TempPassword;
import com.fashionmall.common.upload.BrandLogoStore;

/**
 * 신규 입점 등록과 입점사·브랜드 정보 수정, 대표 관리자 계정 발급.
 * <ul>
 * <li>입점 등록은 한 트랜잭션: 입점사 + 상태 이력 + 첫 수수료율(계약 시작일부터) + 첫 브랜드 + 배송 정책 + 대표 관리자(임시 비밀번호)</li>
 * <li>새 브랜드는 일시 중지로 시작해 상품을 준비하는 동안 고객에게 보이지 않고, 운영자가 운영 재개로 연다</li>
 * <li>아이디·사업자등록번호·브랜드 유형은 등록한 뒤 바꾸지 않음 (사업자가 바뀌면 새로 입점)</li>
 * </ul>
 */
@Service
public class AdminSellerRegisterService {

	private static final String ID = "[a-z0-9][a-z0-9-]{2,28}[a-z0-9]"; // 4자 이상이라 화면 주소의 new와 겹치지 않음
	private static final long MAX_FEE = 100_000;
	private static final long MAX_FREE = 10_000_000;

	public record SellerInput(String sellerId, String sellerName, String ceoName, String bizRegNo, String mailOrderNo, String taxType,
			String bizZipcode, String bizAddress1, String bizAddress2, String csPhone, String csEmail, LocalDate contractStartDate) {
	}

	/**
	 * @param freeShippingMinAmount 비우면 무료 배송 기준 없음
	 * @param logoUrl               {@link #uploadLogo}가 준 주소 또는 지금 값. 비우면 로고 없음(화면은 영문명 첫 글자로)
	 */
	public record BrandInput(String brandId, String brandNameKo, String brandNameEn, String brandType, String description, String asManagerName,
			String asPhone, String qualityWarranty, Long baseShippingFee, Long freeShippingMinAmount, Long jejuExtraFee, Long remoteExtraFee,
			Long returnShippingFee, Long exchangeShippingFee, String returnZipcode, String returnAddress1, String returnAddress2,
			String logoUrl) {
	}

	public record UserInput(String brandUserId, String name, String email, String phone) {
	}

	private final AdminSellerMapper mapper;
	private final SettlementMapper settlementMapper;
	private final PartnerMapper partnerMapper;
	private final AdminLoginService loginService;
	private final PasswordEncoder passwordEncoder;
	private final PersonalDataCrypto crypto;
	private final Clock clock;

	private final PracticeAccount practice;

	private final DeviceLogin device;
	private final BrandLogoStore logos;

	public AdminSellerRegisterService(AdminSellerMapper mapper, SettlementMapper settlementMapper, PartnerMapper partnerMapper,
			AdminLoginService loginService, PasswordEncoder passwordEncoder, PersonalDataCrypto crypto, Clock clock, PracticeAccount practice, DeviceLogin device,
			BrandLogoStore logos) {
		this.device = device;
		this.logos = logos;
		this.practice = practice;
		this.mapper = mapper;
		this.settlementMapper = settlementMapper;
		this.partnerMapper = partnerMapper;
		this.loginService = loginService;
		this.passwordEncoder = passwordEncoder;
		this.crypto = crypto;
		this.clock = clock;
	}

	@Transactional
	public AdminView.Issued register(AdminPrincipal me, SellerInput in, BigDecimal rate, BrandInput brand, UserInput master) {
		Seller s = seller(new Seller(), in);
		s.setSellerId(id(in.sellerId(), "입점사 아이디"));
		String biz = in.bizRegNo() == null ? "" : in.bizRegNo().replaceAll("[\\s-]", "");
		if (!biz.matches("\\d{10}")) {
			throw new AdminException("사업자등록번호는 숫자 10자리로 입력해 주십시오.");
		}
		s.setBizRegNo(biz);
		LocalDate today = LocalDate.now(clock);
		LocalDate start = in.contractStartDate();
		if (start == null || start.isBefore(today.minusYears(1)) || start.isAfter(today.plusYears(1))) {
			throw new AdminException("계약 시작일은 오늘을 기준으로 전후 1년 이내로 지정해 주십시오.");
		}
		s.setContractStartDate(start);
		AdminSellerService.checkRate(rate);
		s.setCreatedBy(me.actor());
		s.setUpdatedBy(me.actor());
		unique(() -> mapper.insertSeller(s));
		mapper.insertSellerHistory(s.getSellerId(), null, "ACTIVE", "입점 계약 체결", me.actor());
		mapper.saveCommission(s.getSellerId(), start, rate, "입점 계약", me.actor());
		insertBrand(me, s.getSellerId(), brand);
		String temp = insertMaster(me, s.getSellerId(), master);
		loginService.logAccess(me, "UPDATE", null, null, "입점 등록 " + s.getSellerId());
		return new AdminView.Issued(AdminLoginService.normalize(master.brandUserId()), temp, "입점사를 등록했습니다.");
	}

	@Transactional
	public void editSeller(AdminPrincipal me, String sellerId, SellerInput in) {
		String id = lock(sellerId);
		Seller s = seller(new Seller(), in);
		s.setSellerId(id);
		s.setUpdatedBy(me.actor());
		mapper.updateSeller(s);
		loginService.logAccess(me, "UPDATE", null, null, "입점사 정보 수정 " + id);
	}

	/** 브랜드 수정 화면의 지금 값 */
	@Transactional(readOnly = true)
	public BrandInput brand(String sellerId, String brandId) {
		Brand b = mapper.findBrand(sellerId, brandId);
		if (b == null) {
			throw new AdminException.NotFound();
		}
		BrandShippingPolicy p = mapper.findPolicy(b.getBrandId());
		if (p == null) {
			p = new BrandShippingPolicy();
		}
		return new BrandInput(b.getBrandId(), b.getBrandNameKo(), b.getBrandNameEn(), b.getBrandType(), b.getDescription(), b.getAsManagerName(),
				b.getAsPhone(), b.getQualityWarranty(), p.getBaseShippingFee(), p.getFreeShippingMinAmount(), p.getJejuExtraFee(),
				p.getRemoteExtraFee(), p.getReturnShippingFee(), p.getExchangeShippingFee(), p.getReturnZipcode(), p.getReturnAddress1(),
				p.getReturnAddress2(), b.getLogoUrl());
	}

	/** 로고 파일을 저장하고 주소를 돌려줌. 브랜드에는 등록·수정할 때 함께 저장됨 */
	public String uploadLogo(MultipartFile file) {
		return logos.save(file, YearMonth.now(clock));
	}

	@Transactional
	public void addBrand(AdminPrincipal me, String sellerId, BrandInput in) {
		String id = lock(sellerId);
		insertBrand(me, id, in);
		loginService.logAccess(me, "UPDATE", null, null, "브랜드 등록 " + in.brandId().strip());
	}

	@Transactional
	public void editBrand(AdminPrincipal me, String sellerId, String brandId, BrandInput in) {
		String id = lock(sellerId);
		Brand b = mapper.findBrand(id, brandId);
		if (b == null) {
			throw new AdminException.NotFound();
		}
		if ("CLOSED".equals(b.getStatus())) {
			throw new AdminException("퇴점한 브랜드는 고칠 수 없습니다.");
		}
		fill(b, in);
		String old = b.getLogoUrl();
		b.setLogoUrl(logo(in.logoUrl(), old));
		b.setUpdatedBy(me.actor());
		BrandShippingPolicy p = policy(b.getBrandId(), in, me.actor());
		unique(() -> mapper.updateBrand(b));
		mapper.savePolicy(p);
		if (old != null && !old.equals(b.getLogoUrl())) {
			afterCommit(() -> logos.delete(old));
		}
		loginService.logAccess(me, "UPDATE", null, null, "브랜드 정보 수정 " + b.getBrandId());
	}

	/** 대표 관리자 추가 발급 (담당이 바뀔 때: 새 대표 관리자를 만든 뒤 이전 계정을 퇴사 처리) */
	@Transactional
	public AdminView.Issued addMaster(AdminPrincipal me, String sellerId, UserInput in) {
		String id = lock(sellerId);
		String temp = insertMaster(me, id, in);
		String userId = AdminLoginService.normalize(in.brandUserId());
		loginService.logAccess(me, "UPDATE", null, null, "대표 관리자 발급 " + userId);
		return new AdminView.Issued(userId, temp, "대표 관리자 계정을 발급했습니다.");
	}

	/** 임시 비밀번호 다시 발급 + 잠금 풀기, 로그인해 있던 브라우저는 끊김 */
	@Transactional
	public AdminView.Issued resetUser(AdminPrincipal me, String sellerId, String brandUserId) {
		String id = lock(sellerId);
		BrandUser u = user(id, brandUserId);
		notPractice(u);
		String temp = TempPassword.create();
		partnerMapper.lockLogin(u.getBrandUserId());
		mapper.unlockUser(u.getBrandUserId(), me.actor());
		partnerMapper.updatePassword(u.getBrandUserId(), passwordEncoder.encode(temp), now(), me.actor());
		device.revokeAll(Desk.PARTNER, u.getBrandUserId(), null, me.actor());
		loginService.logAccess(me, "UPDATE", null, null, "브랜드 관리자 비밀번호 초기화 " + u.getBrandUserId());
		return new AdminView.Issued(u.getBrandUserId(), temp, "비밀번호를 초기화했습니다.");
	}

	@Transactional
	public void retireUser(AdminPrincipal me, String sellerId, String brandUserId, String reason) {
		String why = AdminAccountService.text(reason, 200, "사유");
		String id = lock(sellerId);
		BrandUser u = user(id, brandUserId);
		notPractice(u);
		if ("MASTER".equals(u.getRoleType()) && mapper.countOtherMasters(id, u.getBrandUserId()) == 0) {
			throw new AdminException("마지막 대표 관리자입니다. 새 대표 관리자를 먼저 발급해 주십시오.");
		}
		mapper.retireUser(u.getBrandUserId(), now(), me.actor());
		device.revokeAll(Desk.PARTNER, u.getBrandUserId(), null, me.actor());
		loginService.logAccess(me, "UPDATE", null, null, "브랜드 관리자 퇴사 " + u.getBrandUserId() + " " + why);
	}

	// ---------------------------------------------------------------- 입력 검사

	private static Seller seller(Seller s, SellerInput in) {
		s.setSellerName(AdminAccountService.text(in.sellerName(), 100, "입점사 이름"));
		s.setCeoName(AdminAccountService.text(in.ceoName(), 50, "대표자 이름"));
		s.setMailOrderNo(optional(in.mailOrderNo(), 30, "통신판매업 신고번호"));
		if (in.taxType() == null || !Set.of("GENERAL", "SIMPLE", "EXEMPT").contains(in.taxType())) {
			throw new AdminException("과세 유형을 선택해 주십시오.");
		}
		s.setTaxType(in.taxType());
		s.setBizZipcode(zipcode(in.bizZipcode(), "사업장 주소"));
		s.setBizAddress1(AdminAccountService.text(in.bizAddress1(), 200, "사업장 주소"));
		s.setBizAddress2(optional(in.bizAddress2(), 200, "사업장 상세 주소"));
		s.setCsPhone(phone(in.csPhone(), "고객센터 전화번호"));
		s.setCsEmail(AdminAccountService.email(in.csEmail()));
		return s;
	}

	private void insertBrand(AdminPrincipal me, String sellerId, BrandInput in) {
		if (in == null) {
			throw new AdminException("브랜드 정보를 입력해 주십시오.");
		}
		Brand b = new Brand();
		b.setBrandId(id(in.brandId(), "브랜드 아이디"));
		b.setSellerId(sellerId);
		if (in.brandType() == null || !Set.of("DESIGNER", "IMPORT").contains(in.brandType())) {
			throw new AdminException("브랜드 유형을 선택해 주십시오.");
		}
		b.setBrandType(in.brandType());
		fill(b, in);
		b.setLogoUrl(logo(in.logoUrl(), null));
		b.setStatus("PAUSED");
		b.setCreatedBy(me.actor());
		b.setUpdatedBy(me.actor());
		BrandShippingPolicy p = policy(b.getBrandId(), in, me.actor());
		unique(() -> mapper.insertBrand(b));
		mapper.insertBrandHistory(b.getBrandId(), null, "PAUSED", "ADMIN", "브랜드 입점 (오픈 준비)", me.actor());
		mapper.savePolicy(p);
	}

	private static void fill(Brand b, BrandInput in) {
		b.setBrandNameKo(AdminAccountService.text(in.brandNameKo(), 100, "브랜드 한글명"));
		b.setBrandNameEn(AdminAccountService.text(in.brandNameEn(), 100, "브랜드 영문명"));
		if (!b.getBrandNameEn().matches("[\\x20-\\x7E]*[A-Za-z0-9][\\x20-\\x7E]*")) {
			throw new AdminException("브랜드 영문명은 영문·숫자로 입력해 주십시오.");
		}
		b.setDescription(optional(in.description(), 1000, "소개"));
		b.setAsManagerName(AdminAccountService.text(in.asManagerName(), 100, "A/S 책임자 이름"));
		b.setAsPhone(phone(in.asPhone(), "A/S 전화번호"));
		b.setQualityWarranty(AdminAccountService.text(in.qualityWarranty(), 500, "품질보증기준"));
	}

	/** 올린 파일이거나 지금 쓰는 로고만 (다른 사이트 주소는 받지 않음) */
	private String logo(String url, String old) {
		if (url == null || url.isBlank()) {
			return null;
		}
		if (!url.equals(old) && !logos.exists(url)) {
			throw new AdminException("로고 이미지를 다시 등록해 주십시오.");
		}
		return url;
	}

	/** 이전 로고 파일은 저장이 확정된 뒤에 지움 (되돌려지면 그대로 써야 하므로) */
	private static void afterCommit(Runnable r) {
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCommit() {
				r.run();
			}
		});
	}

	private static BrandShippingPolicy policy(String brandId, BrandInput in, String actor) {
		BrandShippingPolicy p = new BrandShippingPolicy();
		p.setBrandId(brandId);
		p.setBaseShippingFee(fee(in.baseShippingFee(), "기본 배송비"));
		Long free = in.freeShippingMinAmount();
		if (free != null && (free <= 0 || free > MAX_FREE)) {
			throw new AdminException("무료 배송 기준 금액은 1원~" + String.format("%,d", MAX_FREE) + "원으로 입력하거나 공란으로 두십시오.");
		}
		p.setFreeShippingMinAmount(free);
		p.setJejuExtraFee(fee(in.jejuExtraFee(), "제주 추가 배송비"));
		p.setRemoteExtraFee(fee(in.remoteExtraFee(), "도서산간 추가 배송비"));
		p.setReturnShippingFee(fee(in.returnShippingFee(), "반품 배송비"));
		p.setExchangeShippingFee(fee(in.exchangeShippingFee(), "교환 배송비"));
		p.setReturnZipcode(zipcode(in.returnZipcode(), "반품 주소"));
		p.setReturnAddress1(AdminAccountService.text(in.returnAddress1(), 200, "반품 주소"));
		p.setReturnAddress2(optional(in.returnAddress2(), 200, "반품 상세 주소"));
		p.setCreatedBy(actor);
		p.setUpdatedBy(actor);
		return p;
	}

	private String insertMaster(AdminPrincipal me, String sellerId, UserInput in) {
		if (in == null) {
			throw new AdminException("대표 관리자 정보를 입력해 주십시오.");
		}
		BrandUser u = new BrandUser();
		u.setBrandUserId(AdminLoginService.normalize(in.brandUserId()));
		if (!u.getBrandUserId().matches("[a-z][a-z0-9_]{3,19}")) {
			throw new AdminException("대표 관리자 아이디는 영문 소문자로 시작하는 영문 소문자·숫자·밑줄 4~20자로 입력해 주십시오.");
		}
		String digits = in.phone() == null ? "" : in.phone().replaceAll("\\D", "");
		if (!digits.matches("01[016789]\\d{7,8}")) {
			throw new AdminException("대표 관리자 휴대폰 번호를 확인해 주십시오. 로그인 인증번호가 해당 번호로 발송됩니다.");
		}
		String temp = TempPassword.create();
		u.setSellerId(sellerId);
		u.setBrandUserName(AdminAccountService.text(in.name(), 50, "대표 관리자 이름"));
		u.setEmail(AdminAccountService.email(in.email()));
		u.setBrandUserPhoneEnc(crypto.encrypt(digits));
		u.setBrandUserPhoneHash(crypto.hmac(digits));
		u.setRoleType("MASTER");
		u.setPasswordHash(passwordEncoder.encode(temp));
		u.setPasswordChangedAt(now());
		u.setCreatedBy(me.actor());
		u.setUpdatedBy(me.actor());
		unique(() -> mapper.insertUser(u));
		mapper.insertUserLogin(u.getBrandUserId(), me.actor());
		return temp;
	}

	/** 계약 중인 입점사만, 잠근 뒤 처리 */
	private String lock(String sellerId) {
		AdminSellerView.Seller s = mapper.findSeller(sellerId);
		if (s == null) {
			throw new AdminException.NotFound();
		}
		if ("TERMINATED".equals(settlementMapper.lockSeller(s.sellerId()))) {
			throw new AdminException("계약이 끝난 입점사입니다.");
		}
		return s.sellerId();
	}

	private void notPractice(BrandUser u) {
		if (practice.is(u.getBrandUserId())) {
			throw new AdminException(PracticeAccount.BLOCKED);
		}
	}

	private BrandUser user(String sellerId, String brandUserId) {
		BrandUser u = mapper.findUser(sellerId, brandUserId);
		if (u == null) {
			throw new AdminException.NotFound();
		}
		if ("RETIRED".equals(u.getStatus())) {
			throw new AdminException("퇴사한 계정입니다.");
		}
		return u;
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock).withNano(0);
	}

	private static void unique(Runnable save) {
		try {
			save.run();
		} catch (DuplicateKeyException e) {
			String m = String.valueOf(e.getMessage());
			throw new AdminException(m.contains("uk_seller_biz_reg_no") ? "이미 등록된 사업자등록번호입니다."
					: m.contains("uk_brand_name_en") ? "이미 사용 중인 브랜드 영문명입니다."
							: m.contains("uk_brand_user_email") ? "다른 계정에서 이미 사용 중인 대표 관리자 이메일입니다."
									: m.contains("brand_user.PRIMARY") ? "대표 관리자 아이디가 현재 사용 중이거나 이전에 사용한 아이디입니다."
											: m.contains("brand.PRIMARY") ? "현재 사용 중이거나 이전에 사용한 브랜드 아이디입니다." : "현재 사용 중이거나 이전에 사용한 입점사 아이디입니다.");
		}
	}

	private static String id(String s, String label) {
		String v = s == null ? "" : s.strip();
		if (!v.matches(ID)) {
			throw new AdminException(label + "는 영문 소문자·숫자·하이픈 4~30자로 입력해 주십시오.");
		}
		return v;
	}

	private static String optional(String s, int max, String label) {
		return s == null || s.isBlank() ? null : AdminAccountService.text(s, max, label);
	}

	private static String zipcode(String s, String label) {
		if (s == null || !s.matches("\\d{5}")) {
			throw new AdminException(label + "의 우편번호를 검색해 주십시오.");
		}
		return s;
	}

	private static String phone(String s, String label) {
		String v = s == null ? "" : s.strip();
		if (!v.matches("[0-9][0-9-]{6,18}[0-9]")) {
			throw new AdminException(label + "는 숫자와 하이픈으로 입력해 주십시오.");
		}
		return v;
	}

	private static Long fee(Long v, String label) {
		if (v == null || v < 0 || v > MAX_FEE) {
			throw new AdminException(label + "는 0원~" + String.format("%,d", MAX_FEE) + "원으로 입력해 주십시오.");
		}
		return v;
	}
}
