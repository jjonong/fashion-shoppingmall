package com.fashionmall.admin.web;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.fashionmall.admin.dto.AdminSellerView;
import com.fashionmall.admin.dto.AdminView;
import com.fashionmall.admin.service.AdminException;
import com.fashionmall.admin.service.AdminSellerRegisterService;
import com.fashionmall.admin.service.AdminSellerService;
import com.fashionmall.brand.service.PartnerException;
import com.fashionmall.common.upload.ImageFileStore;
import com.fashionmall.common.web.ApiError;

/** 운영자 입점사 관리(SELLER_MANAGE)와 정산(SETTLEMENT_MANAGE) API */
@RestController
@RequestMapping("/api/admin")
public class AdminSellerApiController {

	private static final String USER = AdminInterceptor.USER_ATTR;

	private final AdminSellerService service;
	private final AdminSellerRegisterService registerService;

	public AdminSellerApiController(AdminSellerService service, AdminSellerRegisterService registerService) {
		this.registerService = registerService;
		this.service = service;
	}

	public record RegisterBody(AdminSellerRegisterService.SellerInput seller, BigDecimal commissionRate, AdminSellerRegisterService.BrandInput brand,
			AdminSellerRegisterService.UserInput master) {
	}

	public record StatusBody(String status, String reason) {
	}

	public record CommissionBody(LocalDate appliedFrom, BigDecimal commissionRate, String reason) {
	}

	public record AccountBody(String bankCode, String accountNo, String holder) {
	}

	/** 정산 처리: 처리마다 필요한 칸만 */
	public record SheetBody(Long amount, String brandId, String reason, String taxInvoiceNo) {
	}

	public record Done(String message) {
	}

	/** @param accountNo 예시 데이터라 풀 수 없으면 null */
	public record AccountNo(String accountNo) {
	}

	@AdminAllow("SELLER_MANAGE")
	@GetMapping("/sellers")
	public List<AdminSellerView.SellerItem> sellers(@RequestParam(required = false) String q, @RequestParam(required = false) String status) {
		return service.sellers(q, status);
	}

	@AdminAllow("SELLER_MANAGE")
	@GetMapping("/sellers/{sellerId}")
	public AdminSellerView.Detail seller(@PathVariable String sellerId) {
		return service.seller(sellerId);
	}

	@AdminAllow("SELLER_MANAGE")
	@PostMapping("/sellers/{sellerId}/status")
	public Done status(@RequestAttribute(USER) AdminPrincipal me, @PathVariable String sellerId, @RequestBody StatusBody b) {
		return new Done(service.changeStatus(me, sellerId, b.status(), b.reason()));
	}

	@AdminAllow("SELLER_MANAGE")
	@PostMapping("/sellers/{sellerId}/brands/{brandId}/status")
	public Done brandStatus(@RequestAttribute(USER) AdminPrincipal me, @PathVariable String sellerId, @PathVariable String brandId,
			@RequestBody StatusBody b) {
		return new Done(service.changeBrandStatus(me, sellerId, brandId, b.status(), b.reason()));
	}

	@AdminAllow("SELLER_MANAGE")
	@PostMapping("/sellers/{sellerId}/commission")
	public Done commission(@RequestAttribute(USER) AdminPrincipal me, @PathVariable String sellerId, @RequestBody CommissionBody b) {
		service.saveCommission(me, sellerId, b.appliedFrom(), b.commissionRate(), b.reason());
		return new Done("수수료율을 저장했습니다. 적용 시작일부터 들어온 주문에 적용됩니다.");
	}

	@AdminAllow("SELLER_MANAGE")
	@PostMapping("/sellers/{sellerId}/account")
	public Done account(@RequestAttribute(USER) AdminPrincipal me, @PathVariable String sellerId, @RequestBody AccountBody b) {
		service.saveAccount(me, sellerId, b.bankCode(), b.accountNo(), b.holder());
		return new Done("정산 계좌를 저장했습니다. 예금주를 확인해야 지급할 수 있습니다.");
	}

	/** 신규 입점 등록 (입점사 + 첫 브랜드·배송 정책 + 대표 관리자) */
	@AdminAllow("SELLER_MANAGE")
	@PostMapping("/sellers")
	public AdminView.Issued register(@RequestAttribute(USER) AdminPrincipal me, @RequestBody RegisterBody b) {
		if (b.seller() == null) {
			throw new AdminException("입점사 정보를 입력해 주십시오.");
		}
		return registerService.register(me, b.seller(), b.commissionRate(), b.brand(), b.master());
	}

	@AdminAllow("SELLER_MANAGE")
	@PostMapping("/sellers/{sellerId}")
	public Done editSeller(@RequestAttribute(USER) AdminPrincipal me, @PathVariable String sellerId,
			@RequestBody AdminSellerRegisterService.SellerInput b) {
		registerService.editSeller(me, sellerId, b);
		return new Done("입점사 정보를 저장했습니다.");
	}

	@AdminAllow("SELLER_MANAGE")
	@GetMapping("/sellers/{sellerId}/brands/{brandId}")
	public AdminSellerRegisterService.BrandInput brand(@PathVariable String sellerId, @PathVariable String brandId) {
		return registerService.brand(sellerId, brandId);
	}

	/** 로고 파일 올리기 (주소를 받아 브랜드 등록·수정에 넣음) */
	@AdminAllow("SELLER_MANAGE")
	@PostMapping("/brand-logos")
	public ResponseEntity<?> uploadLogo(@RequestHeader(name = "X-Requested-With", required = false) String requestedWith,
			@RequestPart(name = "file", required = false) MultipartFile file) {
		if (!"fetch".equals(requestedWith)) {
			return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiError.of("허용하지 않은 요청입니다."));
		}
		try {
			return ResponseEntity.ok(Map.of("url", registerService.uploadLogo(file)));
		} catch (ImageFileStore.PhotoException e) {
			return ResponseEntity.badRequest().body(ApiError.of(e.getMessage()));
		}
	}

	@AdminAllow("SELLER_MANAGE")
	@PostMapping("/sellers/{sellerId}/brands")
	public Done addBrand(@RequestAttribute(USER) AdminPrincipal me, @PathVariable String sellerId,
			@RequestBody AdminSellerRegisterService.BrandInput b) {
		registerService.addBrand(me, sellerId, b);
		return new Done("브랜드를 등록했습니다. 상품을 준비한 뒤 운영을 시작해 주십시오.");
	}

	@AdminAllow("SELLER_MANAGE")
	@PostMapping("/sellers/{sellerId}/brands/{brandId}")
	public Done editBrand(@RequestAttribute(USER) AdminPrincipal me, @PathVariable String sellerId, @PathVariable String brandId,
			@RequestBody AdminSellerRegisterService.BrandInput b) {
		registerService.editBrand(me, sellerId, brandId, b);
		return new Done("브랜드 정보를 저장했습니다. 변경된 배송비는 이후 접수되는 주문부터 적용됩니다.");
	}

	@AdminAllow("SELLER_MANAGE")
	@PostMapping("/sellers/{sellerId}/users")
	public AdminView.Issued addMaster(@RequestAttribute(USER) AdminPrincipal me, @PathVariable String sellerId,
			@RequestBody AdminSellerRegisterService.UserInput b) {
		return registerService.addMaster(me, sellerId, b);
	}

	@AdminAllow("SELLER_MANAGE")
	@PostMapping("/sellers/{sellerId}/users/{brandUserId}/reset")
	public AdminView.Issued resetUser(@RequestAttribute(USER) AdminPrincipal me, @PathVariable String sellerId, @PathVariable String brandUserId) {
		return registerService.resetUser(me, sellerId, brandUserId);
	}

	@AdminAllow("SELLER_MANAGE")
	@PostMapping("/sellers/{sellerId}/users/{brandUserId}/retire")
	public Done retireUser(@RequestAttribute(USER) AdminPrincipal me, @PathVariable String sellerId, @PathVariable String brandUserId,
			@RequestBody StatusBody b) {
		registerService.retireUser(me, sellerId, brandUserId, b.reason());
		return new Done("퇴사 처리했습니다.");
	}

	@AdminAllow("SETTLEMENT_MANAGE")
	@GetMapping("/settlements")
	public AdminSellerView.SettlementPage settlements(@RequestParam(required = false) String ym, @RequestParam(required = false) String status,
			@RequestParam(defaultValue = "1") String page) {
		return service.settlements(ym, status, page.matches("\\d{1,6}") ? Integer.parseInt(page) : 1);
	}

	@AdminAllow("SETTLEMENT_MANAGE")
	@GetMapping("/settlements/{sellerId}/{ym}")
	public AdminSellerView.SettlementDetail settlement(@PathVariable String sellerId, @PathVariable String ym) {
		return service.settlement(sellerId, ym);
	}

	@AdminAllow("SETTLEMENT_MANAGE")
	@PostMapping("/settlements/{sellerId}/{ym}/pay")
	public Done pay(@RequestAttribute(USER) AdminPrincipal me, @PathVariable String sellerId, @PathVariable String ym, @RequestBody SheetBody b) {
		return new Done(service.pay(me, sellerId, ym, b.amount()));
	}

	@AdminAllow("SETTLEMENT_MANAGE")
	@PostMapping("/settlements/{sellerId}/{ym}/hold")
	public Done hold(@RequestAttribute(USER) AdminPrincipal me, @PathVariable String sellerId, @PathVariable String ym, @RequestBody SheetBody b) {
		return new Done(service.hold(me, sellerId, ym, b.reason()));
	}

	@AdminAllow("SETTLEMENT_MANAGE")
	@PostMapping("/settlements/{sellerId}/{ym}/release")
	public Done release(@RequestAttribute(USER) AdminPrincipal me, @PathVariable String sellerId, @PathVariable String ym) {
		return new Done(service.release(me, sellerId, ym));
	}

	@AdminAllow("SETTLEMENT_MANAGE")
	@PostMapping("/settlements/{sellerId}/{ym}/adjust")
	public Done adjust(@RequestAttribute(USER) AdminPrincipal me, @PathVariable String sellerId, @PathVariable String ym, @RequestBody SheetBody b) {
		return new Done(service.adjust(me, sellerId, ym, b.brandId(), b.amount(), b.reason()));
	}

	@AdminAllow("SETTLEMENT_MANAGE")
	@PostMapping("/settlements/{sellerId}/{ym}/tax-invoice")
	public Done taxInvoice(@RequestAttribute(USER) AdminPrincipal me, @PathVariable String sellerId, @PathVariable String ym,
			@RequestBody SheetBody b) {
		return new Done(service.taxInvoice(me, sellerId, ym, b.taxInvoiceNo()));
	}

	@AdminAllow("SETTLEMENT_MANAGE")
	@PostMapping("/settlements/{sellerId}/account/view")
	public AccountNo accountNo(@RequestAttribute(USER) AdminPrincipal me, @PathVariable String sellerId) {
		return new AccountNo(service.accountNo(me, sellerId));
	}

	@AdminAllow("SETTLEMENT_MANAGE")
	@PostMapping("/settlements/{sellerId}/account/verify")
	public Done verify(@RequestAttribute(USER) AdminPrincipal me, @PathVariable String sellerId) {
		return new Done(service.verifyAccount(me, sellerId));
	}

	@ExceptionHandler({ AdminException.NotFound.class, PartnerException.NotFound.class })
	public ResponseEntity<ApiError> notFound(RuntimeException e) {
		return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiError.of(e.getMessage()));
	}

	@ExceptionHandler({ AdminException.class, PartnerException.class })
	public ResponseEntity<ApiError> badRequest(RuntimeException e) {
		return ResponseEntity.badRequest().body(ApiError.of(e.getMessage()));
	}
}
