package com.fashionmall.admin.web;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.fashionmall.admin.dto.AdminView;
import com.fashionmall.admin.service.AdminAccountService;
import com.fashionmall.admin.service.AdminDeskService;
import com.fashionmall.admin.service.AdminException;
import com.fashionmall.brand.service.PartnerException;
import com.fashionmall.common.desk.SalesGoalService;
import com.fashionmall.common.desk.SalesGoalView;
import com.fashionmall.common.security.DeviceLogin;
import com.fashionmall.common.web.ApiError;

/** 운영자 페이지 API. 주소마다 {@link AdminAllow}로 필요한 권한을 적는다 (없으면 {@link AdminInterceptor}가 막음) */
@RestController
public class AdminApiController {

	private final AdminDeskService desk;
	private final AdminAccountService accounts;
	private final SalesGoalService goals;

	public AdminApiController(AdminDeskService desk, AdminAccountService accounts, SalesGoalService goals) {
		this.goals = goals;
		this.desk = desk;
		this.accounts = accounts;
	}

	public record InspectBody(Boolean approve, String reason) {
	}

	public record AccountBody(String adminId, String name, String email, String roleCode, String status, String reason) {
	}

	public record PermissionBody(List<String> permissions, String reason) {
	}

	@AdminAllow(AdminAllow.ANY)
	@GetMapping("/api/admin/dashboard")
	public AdminView.Dashboard dashboard(@RequestAttribute(AdminInterceptor.USER_ATTR) AdminPrincipal me) {
		return desk.dashboard(me);
	}

	/** @param month 2026-12  @param amount 없으면 목표를 없앰 */
	public record GoalBody(String month, Long amount) {
	}

	/** 쇼핑몰 매출 목표를 정하는 칸 (최고관리자만) */
	@AdminAllow("ADMIN_MANAGE")
	@GetMapping("/api/admin/sales-goals")
	public SalesGoalView.Form goalForm() {
		return goals.mallForm();
	}

	@AdminAllow("ADMIN_MANAGE")
	@PostMapping("/api/admin/sales-goals")
	public SalesGoalView saveGoal(@RequestAttribute(AdminInterceptor.USER_ATTR) AdminPrincipal me, @RequestBody GoalBody b) {
		goals.saveMall(me, b.month(), b.amount());
		return goals.mall(me);
	}

	@AdminAllow("ADMIN_MANAGE")
	@GetMapping("/api/admin/terms")
	public List<AdminView.Terms> terms() {
		return desk.terms();
	}

	public record PointBody(String type, String memberId, Integer days, Integer page) {
	}

	/** 회원 아이디가 주소에 남지 않게 POST */
	@AdminAllow("BENEFIT_MANAGE")
	@PostMapping("/api/admin/points/search")
	public AdminView.PointPage points(@RequestAttribute(AdminInterceptor.USER_ATTR) AdminPrincipal me, @RequestBody PointBody b) {
		return desk.points(me, b.type(), b.memberId(), b.days() == null ? 30 : b.days(), b.page() == null ? 1 : b.page());
	}

	// ===== 상품 검수 =====

	@AdminAllow("PRODUCT_INSPECT")
	@GetMapping("/api/admin/products")
	public AdminView.InspectPage inspects(@RequestParam(required = false) String status, @RequestParam(required = false) String q,
			@RequestParam(defaultValue = "1") String page) {
		return desk.inspects(status, q, toInt(page));
	}

	@AdminAllow("PRODUCT_INSPECT")
	@GetMapping("/api/admin/products/{productCode}")
	public AdminView.InspectDetail inspect(@PathVariable String productCode) {
		return desk.inspect(productCode);
	}

	@AdminAllow("PRODUCT_INSPECT")
	@PostMapping("/api/admin/products/{productCode}/inspect")
	public ResponseEntity<Void> decide(@RequestAttribute(AdminInterceptor.USER_ATTR) AdminPrincipal me, @PathVariable String productCode,
			@RequestBody InspectBody body) {
		desk.decide(me, productCode, body.approve(), body.reason());
		return ResponseEntity.noContent().build();
	}

	// ===== 운영자 계정·권한·접속 기록 =====

	@AdminAllow("ADMIN_MANAGE")
	@GetMapping("/api/admin/accounts")
	public AdminView.AccountPage accounts() {
		return accounts.accounts();
	}

	@AdminAllow("ADMIN_MANAGE")
	@PostMapping("/api/admin/accounts")
	public AdminView.Issued create(@RequestAttribute(AdminInterceptor.USER_ATTR) AdminPrincipal me, @RequestBody AccountBody b) {
		return accounts.create(me, b.adminId(), b.name(), b.email(), b.roleCode(), b.reason());
	}

	@AdminAllow("ADMIN_MANAGE")
	@PostMapping("/api/admin/accounts/{adminId}")
	public ResponseEntity<Void> edit(@RequestAttribute(AdminInterceptor.USER_ATTR) AdminPrincipal me, @PathVariable String adminId,
			@RequestBody AccountBody b) {
		accounts.edit(me, adminId, b.name(), b.email());
		return ResponseEntity.noContent().build();
	}

	@AdminAllow("ADMIN_MANAGE")
	@PostMapping("/api/admin/accounts/{adminId}/role")
	public ResponseEntity<Void> role(@RequestAttribute(AdminInterceptor.USER_ATTR) AdminPrincipal me, @PathVariable String adminId,
			@RequestBody AccountBody b) {
		accounts.changeRole(me, adminId, b.roleCode(), b.reason());
		return ResponseEntity.noContent().build();
	}

	@AdminAllow("ADMIN_MANAGE")
	@PostMapping("/api/admin/accounts/{adminId}/status")
	public ResponseEntity<Void> status(@RequestAttribute(AdminInterceptor.USER_ATTR) AdminPrincipal me, @PathVariable String adminId,
			@RequestBody AccountBody b) {
		accounts.changeStatus(me, adminId, b.status(), b.reason());
		return ResponseEntity.noContent().build();
	}

	@AdminAllow("ADMIN_MANAGE")
	@PostMapping("/api/admin/accounts/{adminId}/unlock")
	public ResponseEntity<Void> unlock(@RequestAttribute(AdminInterceptor.USER_ATTR) AdminPrincipal me, @PathVariable String adminId) {
		accounts.unlock(me, adminId);
		return ResponseEntity.noContent().build();
	}

	@AdminAllow("ADMIN_MANAGE")
	@PostMapping("/api/admin/accounts/{adminId}/reset")
	public AdminView.Issued reset(@RequestAttribute(AdminInterceptor.USER_ATTR) AdminPrincipal me, @PathVariable String adminId) {
		return accounts.reset(me, adminId);
	}

	@AdminAllow("ADMIN_MANAGE")
	@GetMapping("/api/admin/accounts/{adminId}/devices")
	public List<DeviceLogin.Row> devices(@PathVariable String adminId) {
		return accounts.devices(adminId);
	}

	@AdminAllow("ADMIN_MANAGE")
	@PostMapping("/api/admin/accounts/{adminId}/devices/{sessionNo}/revoke")
	public ResponseEntity<Void> revokeDevice(@RequestAttribute(AdminInterceptor.USER_ATTR) AdminPrincipal me, @PathVariable String adminId,
			@PathVariable int sessionNo) {
		accounts.revokeDevice(me, adminId, sessionNo);
		return ResponseEntity.noContent().build();
	}

	@AdminAllow("ADMIN_MANAGE")
	@PostMapping("/api/admin/roles/{roleCode}/permissions")
	public ResponseEntity<Void> permissions(@RequestAttribute(AdminInterceptor.USER_ATTR) AdminPrincipal me, @PathVariable String roleCode,
			@RequestBody PermissionBody b) {
		accounts.changePermissions(me, roleCode, b.permissions(), b.reason());
		return ResponseEntity.noContent().build();
	}

	@AdminAllow("ADMIN_MANAGE")
	@GetMapping("/api/admin/access-logs")
	public AdminView.LogPage logs(@RequestParam(required = false) String adminId, @RequestParam(required = false) String type,
			@RequestParam(defaultValue = "1") String page) {
		return accounts.logs(adminId, type, toInt(page));
	}

	@ExceptionHandler({ AdminException.NotFound.class, PartnerException.NotFound.class })
	public ResponseEntity<ApiError> notFound(RuntimeException e) {
		return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiError.of(e.getMessage()));
	}

	@ExceptionHandler({ AdminException.class, PartnerException.class })
	public ResponseEntity<ApiError> badRequest(RuntimeException e) {
		return ResponseEntity.badRequest().body(ApiError.of(e.getMessage()));
	}

	private static int toInt(String s) {
		try {
			return Integer.parseInt(s);
		} catch (NumberFormatException e) {
			return 1;
		}
	}
}
