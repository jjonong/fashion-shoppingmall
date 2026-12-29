package com.fashionmall.admin.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.fashionmall.admin.dto.AdminMemberView;
import com.fashionmall.admin.service.AdminException;
import com.fashionmall.admin.service.AdminMemberService;
import com.fashionmall.common.web.ApiError;
import com.fashionmall.member.service.MemberInfoException;

/** 운영자 회원 관리 API. 찾기도 POST: 검색어(이름·이메일·휴대폰)가 주소와 서버 접속 로그에 남지 않게 */
@RestController
@RequestMapping("/api/admin/members")
public class AdminMemberApiController {

	private final AdminMemberService service;

	public AdminMemberApiController(AdminMemberService service) {
		this.service = service;
	}

	public record SearchBody(String q, String status, String grade, Integer page) {
	}

	public record ChangeBody(Integer days, String gradeCode, String reason) {
	}

	@AdminAllow("MEMBER_VIEW")
	@PostMapping("/search")
	public AdminMemberView.Page search(@RequestBody SearchBody b) {
		return service.search(b.q(), b.status(), b.grade(), b.page() == null ? 1 : b.page());
	}

	@AdminAllow("MEMBER_VIEW")
	@GetMapping("/withdrawals")
	public AdminMemberView.WithdrawalPage withdrawals(@RequestParam(required = false) String reason, @RequestParam(defaultValue = "1") int page) {
		return service.withdrawals(reason, page);
	}

	@AdminAllow("MEMBER_VIEW")
	@GetMapping("/grades")
	public AdminMemberView.GradePage grades() {
		return service.gradePage();
	}

	public record Done(String message) {
	}

	@AdminAllow("MEMBER_MANAGE")
	@PostMapping("/grades/{gradeCode}")
	public Done editGrade(@RequestAttribute(AdminInterceptor.USER_ATTR) AdminPrincipal me, @PathVariable String gradeCode,
			@RequestBody AdminMemberView.GradeBody b) {
		return new Done(service.editGrade(me, gradeCode, b));
	}

	@AdminAllow("MEMBER_VIEW")
	@PostMapping("/{memberId}/view")
	public AdminMemberView.Detail view(@RequestAttribute(AdminInterceptor.USER_ATTR) AdminPrincipal me, @PathVariable String memberId) {
		return service.view(me, memberId);
	}

	@AdminAllow("PERSONAL_UNMASK")
	@PostMapping("/{memberId}/unmask")
	public AdminMemberView.Unmasked unmask(@RequestAttribute(AdminInterceptor.USER_ATTR) AdminPrincipal me, @PathVariable String memberId,
			@RequestBody ChangeBody b) {
		return service.unmask(me, memberId, b.reason());
	}

	@AdminAllow("MEMBER_MANAGE")
	@PostMapping("/{memberId}/suspend")
	public ResponseEntity<Void> suspend(@RequestAttribute(AdminInterceptor.USER_ATTR) AdminPrincipal me, @PathVariable String memberId,
			@RequestBody ChangeBody b) {
		service.suspend(me, memberId, b.days(), b.reason());
		return ResponseEntity.noContent().build();
	}

	@AdminAllow("MEMBER_MANAGE")
	@PostMapping("/{memberId}/lift")
	public ResponseEntity<Void> lift(@RequestAttribute(AdminInterceptor.USER_ATTR) AdminPrincipal me, @PathVariable String memberId,
			@RequestBody ChangeBody b) {
		service.lift(me, memberId, b.reason());
		return ResponseEntity.noContent().build();
	}

	@AdminAllow("MEMBER_MANAGE")
	@PostMapping("/{memberId}/grade")
	public ResponseEntity<Void> grade(@RequestAttribute(AdminInterceptor.USER_ATTR) AdminPrincipal me, @PathVariable String memberId,
			@RequestBody ChangeBody b) {
		service.changeGrade(me, memberId, b.gradeCode(), b.reason());
		return ResponseEntity.noContent().build();
	}

	@ExceptionHandler(AdminException.NotFound.class)
	public ResponseEntity<ApiError> notFound(AdminException e) {
		return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiError.of(e.getMessage()));
	}

	@ExceptionHandler({ AdminException.class, MemberInfoException.class })
	public ResponseEntity<ApiError> badRequest(RuntimeException e) {
		return ResponseEntity.badRequest().body(ApiError.of(e.getMessage()));
	}
}
