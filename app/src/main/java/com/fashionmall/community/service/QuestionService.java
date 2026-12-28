package com.fashionmall.community.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.common.photo.DemoPhotos;
import com.fashionmall.community.domain.ProductQuestion;
import com.fashionmall.community.dto.QuestionView;
import com.fashionmall.community.mapper.QuestionMapper;
import com.fashionmall.order.service.MyOrderService;
import com.fashionmall.product.mapper.ProductMapper;

/**
 * 상품 문의(상품 상세의 Q&A): 회원이 묻고 브랜드가 답한다. 사지 않은 상품에도 물을 수 있다.
 * <ul>
 * <li>비밀글의 내용과 답변은 작성자에게만 보낸다(브랜드 관리자·운영자 화면은 따로). 화면에서 가리는 것이 아니라 응답에 넣지 않음
 * <li>답변이 달린 뒤에는 고칠 수 없다(답변이 다른 질문에 대한 답이 되지 않게). 지우기는 언제든
 * </ul>
 */
@Service
public class QuestionService {

	public static final int PAGE_SIZE = 10;
	public static final int MIN_CONTENT = 10;
	public static final int MAX_CONTENT = 1000;
	public static final Map<String, String> TYPES = new LinkedHashMap<>();
	static {
		TYPES.put("SIZE", "사이즈");
		TYPES.put("RESTOCK", "재입고");
		TYPES.put("DELIVERY", "배송");
		TYPES.put("PRODUCT", "상품 정보");
		TYPES.put("ETC", "기타");
	}

	private final QuestionMapper mapper;
	private final ProductMapper productMapper;
	private final MyOrderService myOrderService;
	private final DemoPhotos photos;
	private final Clock clock;

	public QuestionService(QuestionMapper mapper, ProductMapper productMapper, MyOrderService myOrderService, DemoPhotos photos, Clock clock) {
		this.mapper = mapper;
		this.productMapper = productMapper;
		this.myOrderService = myOrderService;
		this.photos = photos;
		this.clock = clock;
	}

	/** @param memberId 보는 회원 (비회원이면 null) */
	@Transactional(readOnly = true)
	public QuestionView.Page questions(String productCode, String type, int page, String memberId) {
		visible(productCode);
		String t = type != null && TYPES.containsKey(type) ? type : null;
		int count = mapper.count(productCode, null);
		int total = t == null ? count : mapper.count(productCode, t);
		int pages = pages(total);
		int p = Math.min(Math.max(page, 1), pages);
		return new QuestionView.Page(count, total, p, pages, types(),
				mapper.find(productCode, t, PAGE_SIZE, (p - 1) * PAGE_SIZE).stream().map(r -> item(r, memberId)).toList());
	}

	private static QuestionView.Item item(QuestionView.Row r, String memberId) {
		boolean mine = r.memberId().equals(memberId);
		boolean secret = "Y".equals(r.isSecret());
		boolean open = !secret || mine;
		return new QuestionView.Item(r.questionNo(), r.questionType(), TYPES.get(r.questionType()), ReviewService.maskWriter(r.memberId()), secret, mine,
				open ? r.questionContent() : null, r.answerContent() != null, open ? r.answerContent() : null, r.answeredAt(), r.createdAt());
	}

	@Transactional(readOnly = true)
	public QuestionView.MinePage mine(String memberId, int page) {
		int total = mapper.countMine(memberId);
		int pages = pages(total);
		int p = Math.min(Math.max(page, 1), pages);
		return new QuestionView.MinePage(myOrderService.summary(memberId), total, p, pages, types(),
				mapper.findMine(memberId, PAGE_SIZE, (p - 1) * PAGE_SIZE).stream()
						.map(r -> new QuestionView.Mine(r.productCode(), r.questionNo(), r.productName(), r.brandNameEn(),
								photos.product(r.productCode(), 0, 180, 240), r.questionType(), TYPES.get(r.questionType()), r.questionContent(),
								"Y".equals(r.isSecret()), r.status(), r.hideReason(), r.answerContent(), r.answeredAt(), r.createdAt(),
								"ACTIVE".equals(r.status()) && r.answerContent() == null))
						.toList());
	}

	/** @return 문의 번호 */
	@Transactional
	public int write(String memberId, String productCode, QuestionView.Input in) {
		visible(productCode);
		ProductQuestion q = new ProductQuestion();
		fill(q, in);
		mapper.lockProduct(productCode);
		q.setProductCode(productCode);
		q.setQuestionNo(mapper.nextNo(productCode));
		q.setMemberId(memberId);
		q.setCreatedAt(now());
		mapper.insert(q);
		return q.getQuestionNo();
	}

	@Transactional
	public void edit(String memberId, String productCode, int questionNo, QuestionView.Input in) {
		ProductQuestion q = lockMine(memberId, productCode, questionNo);
		if (!"ACTIVE".equals(q.getStatus())) {
			throw new QuestionException("숨김 처리된 문의는 고칠 수 없습니다.");
		}
		if (mapper.hasAnswer(productCode, questionNo)) {
			throw new QuestionException("답변이 등록된 문의는 고칠 수 없습니다. 새로 문의해 주세요.");
		}
		fill(q, in);
		mapper.update(q);
	}

	@Transactional
	public void delete(String memberId, String productCode, int questionNo) {
		lockMine(memberId, productCode, questionNo);
		mapper.markDeleted(productCode, questionNo, memberId, now());
	}

	private ProductQuestion lockMine(String memberId, String productCode, int questionNo) {
		ProductQuestion q = mapper.lock(productCode, questionNo);
		if (q == null || !q.getMemberId().equals(memberId) || "DELETED".equals(q.getStatus())) {
			throw new QuestionException.NotFound("문의를 찾을 수 없습니다.");
		}
		return q;
	}

	private static void fill(ProductQuestion q, QuestionView.Input in) {
		if (in.type() == null || !TYPES.containsKey(in.type())) {
			throw new QuestionException("문의 유형을 골라 주세요.");
		}
		String text = in.content() == null ? "" : in.content().strip();
		if (text.length() < MIN_CONTENT) {
			throw new QuestionException("문의 내용을 " + MIN_CONTENT + "자 이상 적어 주세요.");
		}
		if (text.length() > MAX_CONTENT) {
			throw new QuestionException("문의 내용은 " + String.format("%,d", MAX_CONTENT) + "자까지 쓸 수 있습니다.");
		}
		q.setQuestionType(in.type());
		q.setQuestionContent(text);
		q.setIsSecret(Boolean.TRUE.equals(in.secret()) ? "Y" : "N");
	}

	private void visible(String productCode) {
		if (productMapper.findVisibleProduct(productCode, now()) == null) {
			throw new QuestionException.NotFound("판매하지 않는 상품입니다.");
		}
	}

	public static List<QuestionView.Option> types() {
		return TYPES.entrySet().stream().map(e -> new QuestionView.Option(e.getKey(), e.getValue())).toList();
	}

	private static int pages(int total) {
		return Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
	}

	private LocalDateTime now() {
		return LocalDateTime.now(clock).withNano(0);
	}
}
