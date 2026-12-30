package com.fashionmall.brand.service;

import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.brand.dto.PartnerClaimView;
import com.fashionmall.brand.dto.PartnerQuestionView;
import com.fashionmall.brand.mapper.PartnerQuestionMapper;
import com.fashionmall.brand.web.PartnerUser;
import com.fashionmall.community.service.QuestionService;
import com.fashionmall.community.service.ReviewService;

/** 브랜드 관리자 센터: 맡은 브랜드 상품의 문의 보기(비밀글 포함)와 답변(문의마다 1개). 문의 숨김은 운영자 몫 */
@Service
public class PartnerQuestionService {

	public static final int PAGE_SIZE = 20;
	public static final int MAX_ANSWER = 1000;

	private final PartnerQuestionMapper mapper;
	private final PartnerLoginService loginService;

	public PartnerQuestionService(PartnerQuestionMapper mapper, PartnerLoginService loginService) {
		this.mapper = mapper;
		this.loginService = loginService;
	}

	@Transactional(readOnly = true)
	public PartnerQuestionView.Page questions(PartnerUser user, String brandId, String reply, String type, String q, int page) {
		Set<String> scope = user.scope(brandId);
		String rp = "Y".equals(reply) || "N".equals(reply) ? reply : null;
		String t = type != null && QuestionService.TYPES.containsKey(type) ? type : null;
		String word = q == null || q.isBlank() ? null : q.strip();
		int total = mapper.count(scope, rp, t, word);
		int pages = Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
		int p = Math.min(Math.max(page, 1), pages);
		List<PartnerQuestionView.Question> rows = mapper.find(scope, rp, t, word, (p - 1) * PAGE_SIZE, PAGE_SIZE).stream()
				.map(r -> new PartnerQuestionView.Question(r.productCode(), r.questionNo(), r.brandNameEn(), r.productName(),
						ReviewService.maskWriter(r.memberId()), QuestionService.TYPES.get(r.questionType()), "Y".equals(r.isSecret()), r.questionContent(),
						r.createdAt(),
						r.answerContent() == null ? null
								: new PartnerQuestionView.Answer(r.answerContent(), r.answeredBy(), r.answeredAt(),
										r.answerUpdatedAt().isAfter(r.answeredAt()))))
				.toList();
		return new PartnerQuestionView.Page(mapper.summary(scope), QuestionService.types(), p, pages, total, rows);
	}

	/** 답변 쓰기·고치기 */
	@Transactional
	public PartnerClaimView.Done saveAnswer(PartnerUser user, String productCode, int questionNo, String content) {
		String text = content == null ? "" : content.strip();
		if (text.isEmpty()) {
			throw new PartnerException("답변을 입력해 주십시오.");
		}
		if (text.length() > MAX_ANSWER) {
			throw new PartnerException("답변은 " + String.format("%,d", MAX_ANSWER) + "자까지 입력할 수 있습니다.");
		}
		lock(user, productCode, questionNo);
		loginService.logUpdate(user, null, "상품 문의 답변 저장(상품 " + productCode + ", 문의 " + questionNo + ")");
		if (mapper.updateAnswer(productCode, questionNo, text, user.actor()) > 0) {
			return new PartnerClaimView.Done("답변을 수정했습니다.");
		}
		mapper.insertAnswer(productCode, questionNo, text, user.actor());
		return new PartnerClaimView.Done("답변을 등록했습니다. 상품 상세 페이지의 Q&A에 표시됩니다.");
	}

	@Transactional
	public PartnerClaimView.Done deleteAnswer(PartnerUser user, String productCode, int questionNo) {
		lock(user, productCode, questionNo);
		loginService.logUpdate(user, null, "상품 문의 답변 지우기(상품 " + productCode + ", 문의 " + questionNo + ")");
		if (mapper.deleteAnswer(productCode, questionNo) == 0) {
			throw new PartnerException("이미 삭제된 답변입니다.");
		}
		return new PartnerClaimView.Done("답변을 삭제했습니다.");
	}

	private void lock(PartnerUser user, String productCode, int questionNo) {
		String brandId = mapper.lockActiveBrand(productCode, questionNo);
		if (brandId == null || !user.brandIds().contains(brandId)) {
			throw new PartnerException.NotFound();
		}
	}
}
