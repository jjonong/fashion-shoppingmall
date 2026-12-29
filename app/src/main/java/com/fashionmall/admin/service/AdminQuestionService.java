package com.fashionmall.admin.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.admin.dto.AdminQuestionView;
import com.fashionmall.admin.mapper.AdminQuestionMapper;
import com.fashionmall.admin.web.AdminPrincipal;
import com.fashionmall.community.domain.ProductQuestion;
import com.fashionmall.community.mapper.QuestionMapper;
import com.fashionmall.community.service.QuestionService;

/** 상품 문의 숨김(욕설·광고·개인정보 노출 등)과 다시 게시. 숨기면 상품 상세와 브랜드의 문의 목록에서 빠지고 작성자에게는 사유가 보인다 */
@Service
public class AdminQuestionService {

	private static final int PAGE_SIZE = 20;

	private final AdminQuestionMapper mapper;
	private final QuestionMapper questionMapper;
	private final AdminLoginService loginService;
	private final Clock clock;

	public AdminQuestionService(AdminQuestionMapper mapper, QuestionMapper questionMapper, AdminLoginService loginService, Clock clock) {
		this.mapper = mapper;
		this.questionMapper = questionMapper;
		this.loginService = loginService;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public AdminQuestionView.Page questions(AdminPrincipal me, String status, String type, String q, int page) {
		String st = status != null && Set.of("ACTIVE", "HIDDEN", "WAITING").contains(status) ? status : null;
		String t = type != null && QuestionService.TYPES.containsKey(type) ? type : null;
		String query = q == null || q.isBlank() ? null : q.strip();
		int total = mapper.count(st, t, query);
		int pages = Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
		int p = Math.min(Math.max(page, 1), pages);
		boolean members = me.can("MEMBER_VIEW");
		return new AdminQuestionView.Page(mapper.find(st, t, query, PAGE_SIZE, (p - 1) * PAGE_SIZE).stream().map(r -> item(r, members)).toList(),
				QuestionService.types(), total, p, pages);
	}

	private static AdminQuestionView.Item item(AdminQuestionView.Row r, boolean members) {
		return new AdminQuestionView.Item(r.productCode(), r.questionNo(), members ? r.memberId() : r.memberId().substring(0, 2) + "***",
				members ? r.memberId() : null, r.productName(), r.brandNameEn(), QuestionService.TYPES.get(r.questionType()), r.questionContent(),
				"Y".equals(r.isSecret()), r.status(), r.hideReason(), r.hiddenAt(), "HIDDEN".equals(r.status()) ? r.updatedBy() : null, r.createdAt(),
				r.answer());
	}

	/** @param reason 작성자에게 보임 */
	@Transactional
	public String hide(AdminPrincipal me, String productCode, int questionNo, String reason) {
		String why = AdminAccountService.text(reason, 200, "숨김 사유");
		ProductQuestion q = lock(productCode, questionNo);
		if (mapper.hide(productCode, questionNo, why, LocalDateTime.now(clock).withNano(0), me.actor()) == 0) {
			throw new AdminException("이미 숨긴 문의입니다.");
		}
		loginService.logAccess(me, "UPDATE", q.getMemberId(), null, "상품 문의 숨김(상품 " + productCode + ", 문의 " + questionNo + "). 사유: " + why);
		return "문의를 숨겼습니다.";
	}

	@Transactional
	public String show(AdminPrincipal me, String productCode, int questionNo, String reason) {
		String why = AdminAccountService.text(reason, 200, "다시 게시하는 사유");
		ProductQuestion q = lock(productCode, questionNo);
		if (mapper.show(productCode, questionNo, me.actor()) == 0) {
			throw new AdminException("이미 게시 중인 문의입니다.");
		}
		loginService.logAccess(me, "UPDATE", q.getMemberId(), null, "상품 문의 다시 게시(상품 " + productCode + ", 문의 " + questionNo + "). 사유: " + why);
		return "문의를 다시 게시했습니다.";
	}

	private ProductQuestion lock(String productCode, int questionNo) {
		ProductQuestion q = questionMapper.lock(productCode, questionNo);
		if (q == null || "DELETED".equals(q.getStatus())) {
			throw new AdminException.NotFound();
		}
		return q;
	}
}
