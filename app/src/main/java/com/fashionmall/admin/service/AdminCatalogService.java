package com.fashionmall.admin.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.admin.dto.AdminCatalogView;
import com.fashionmall.admin.dto.AdminCatalogView.Category;
import com.fashionmall.admin.mapper.AdminCatalogMapper;
import com.fashionmall.admin.web.AdminPrincipal;
import com.fashionmall.common.photo.DemoPhotos;

/** 운영자 상품 관리: 모든 브랜드의 상품 목록·재고·재입고 신청 조회와 카테고리 관리. 상품과 재고를 고치는 것은 브랜드의 몫 */
@Service
public class AdminCatalogService {

	private static final int PAGE_SIZE = 20;
	/** 이 수량 이하면 '적은 재고' (운영 비서의 기본값과 같게) */
	static final int LOW_STOCK = 5;

	private final AdminCatalogMapper mapper;
	private final DemoPhotos photos;

	public AdminCatalogService(AdminCatalogMapper mapper, DemoPhotos photos) {
		this.mapper = mapper;
		this.photos = photos;
	}

	private record Paging(String state, int total, int page, int pages) {
		int offset() {
			return (page - 1) * PAGE_SIZE;
		}
	}

	/** 찾은 상태별 개수 + 전체(ALL). 없는 상태는 0, states에 없는 상태는 전체에만 들어감 */
	static Map<String, Integer> counts(List<AdminCatalogMapper.StateCount> found, String... states) {
		Map<String, Integer> counts = new LinkedHashMap<>();
		counts.put("ALL", found.stream().mapToInt(AdminCatalogMapper.StateCount::count).sum());
		for (String s : states) {
			counts.put(s, 0);
		}
		found.forEach(c -> counts.computeIfPresent(c.state(), (k, v) -> c.count()));
		return counts;
	}

	private static Paging paging(Map<String, Integer> counts, String state, int page) {
		String st = state != null && !"ALL".equals(state) && counts.containsKey(state) ? state : null;
		int total = counts.get(st == null ? "ALL" : st);
		int pages = Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
		return new Paging(st, total, Math.min(Math.max(page, 1), pages), pages);
	}

	private static String text(String s) {
		return s == null || s.isBlank() ? null : s.strip();
	}

	private String photo(String productCode) {
		return photos.product(productCode, 0, 120, 160);
	}

	@Transactional(readOnly = true)
	public AdminCatalogView.GoodsPage goods(String state, String q, String brand, String category, int page) {
		Map<String, Integer> counts = counts(mapper.countGoods(text(q), text(brand), text(category)), "ON_SALE", "SOLD_OUT", "PAUSED", "ENDED", "INSPECT");
		Paging p = paging(counts, state, page);
		return new AdminCatalogView.GoodsPage(mapper.findGoods(text(q), text(brand), text(category), p.state(), PAGE_SIZE, p.offset()).stream()
				.map(g -> new AdminCatalogView.GoodsItem(g, photo(g.productCode()))).toList(), counts, p.total(), p.page(), p.pages(),
				mapper.findBrands(), mapper.findCategories().stream().filter(c -> c.depth() == 1)
						.map(c -> new AdminCatalogView.Code(c.categoryCode(), c.categoryName())).toList());
	}

	@Transactional(readOnly = true)
	public AdminCatalogView.StockPage stocks(String state, String q, String brand, int page) {
		Map<String, Integer> counts = counts(mapper.countStocks(text(q), text(brand), LOW_STOCK), "SOLD_OUT", "LOW");
		Paging p = paging(counts, state, page);
		return new AdminCatalogView.StockPage(mapper.findStocks(text(q), text(brand), p.state(), LOW_STOCK, PAGE_SIZE, p.offset()).stream()
				.map(s -> new AdminCatalogView.StockItem(s, photo(s.productCode()))).toList(), counts, p.total(), p.page(), p.pages(), LOW_STOCK,
				mapper.findBrands());
	}

	/** 주문을 볼 권한이 없으면 주문 번호는 뺌 */
	@Transactional(readOnly = true)
	public List<AdminCatalogView.StockHistory> stockHistories(AdminPrincipal me, String productCode, int optionNo) {
		return mapper.findStockHistories(productCode, optionNo, 20).stream().map(h -> me.can("ORDER_MANAGE") ? h
				: new AdminCatalogView.StockHistory(h.at(), h.changeName(), h.changeQty(), h.afterQty(), null, h.reason(), h.actorName())).toList();
	}

	@Transactional(readOnly = true)
	public AdminCatalogView.RestockPage restocks(String state, String q, int page) {
		Map<String, Integer> counts = counts(mapper.countRestocks(text(q)), "WAITING", "NOTIFIED");
		Paging p = paging(counts, state, page);
		return new AdminCatalogView.RestockPage(mapper.findRestocks(text(q), p.state(), PAGE_SIZE, p.offset()).stream()
				.map(r -> new AdminCatalogView.RestockItem(r, photo(r.productCode()))).toList(), counts, p.total(), p.page(), p.pages());
	}

	// ---------------------------------------------------------------- 카테고리

	@Transactional(readOnly = true)
	public AdminCatalogView.CategoryPage categories() {
		return new AdminCatalogView.CategoryPage(mapper.findCategories(), mapper.findCodes("NOTICE_TYPE"), mapper.findCodes("ITEM_TYPE"));
	}

	/** 하위 카테고리 추가 (대분류는 품목 유형과 묶여 있어 추가하지 않음) */
	@Transactional
	public String addCategory(AdminPrincipal me, AdminCatalogView.CategoryBody b) {
		String code = b.categoryCode() == null ? "" : b.categoryCode().strip().toUpperCase();
		if (!code.matches("[A-Z][A-Z0-9_]{1,29}")) {
			throw new AdminException("카테고리 코드는 영문 대문자로 시작해 영문·숫자·밑줄 2~30자로 적어 주세요.");
		}
		mapper.lockCategories();
		List<Category> all = mapper.findCategories();
		Category parent = one(all, b.parentCode());
		if (parent.depth() >= 3) {
			throw new AdminException("카테고리는 3단계까지 만들 수 있습니다.");
		}
		if (!parent.active()) {
			throw new AdminException("숨긴 카테고리에는 하위 카테고리를 만들 수 없습니다.");
		}
		if (parent.products() > 0) {
			throw new AdminException("상품이 바로 등록된 카테고리에는 하위 카테고리를 만들 수 없습니다.");
		}
		if (all.stream().anyMatch(c -> c.categoryCode().equals(code))) {
			throw new AdminException("이미 있는 카테고리 코드입니다.");
		}
		int next = all.stream().filter(child(parent)).mapToInt(Category::sortOrder).max().orElse(0) + 1;
		Category c = new Category(code, parent.categoryCode(), name(b), parent.depth() + 1, b.sortOrder() == null ? next : order(b), parent.itemType(),
				b.noticeType() == null ? parent.noticeType() : notice(b), true, 0, 0, null, null);
		try {
			mapper.insertCategory(c, me.actor());
		} catch (DuplicateKeyException e) {
			throw new AdminException("같은 상위 카테고리에 같은 이름이 있습니다.");
		}
		return "카테고리를 추가했습니다.";
	}

	/** 이름·정렬·고시 유형 기본값·사용 여부. 코드와 상위 카테고리는 바꾸지 않음 */
	@Transactional
	public String editCategory(AdminPrincipal me, String code, AdminCatalogView.CategoryBody b) {
		mapper.lockCategories();
		List<Category> all = mapper.findCategories();
		Category c = one(all, code);
		boolean active = b.active() == null ? c.active() : b.active();
		if (c.active() && !active) {
			// 숨긴 카테고리의 상품은 고객 메뉴와 상품 등록 폼에서 갈 곳이 없어짐
			if (all.stream().filter(child(c)).anyMatch(Category::active)) {
				throw new AdminException("사용 중인 하위 카테고리를 먼저 숨겨 주세요.");
			}
			if (c.products() > 0) {
				throw new AdminException("상품 " + c.products() + "개가 등록된 카테고리는 숨길 수 없습니다.");
			}
		}
		if (!c.active() && active && c.parentCode() != null && !one(all, c.parentCode()).active()) {
			throw new AdminException("상위 카테고리를 먼저 사용으로 바꿔 주세요.");
		}
		try {
			mapper.updateCategory(new Category(c.categoryCode(), c.parentCode(), name(b), c.depth(), order(b), c.itemType(), notice(b), active, 0, 0,
					null, null), me.actor());
		} catch (DuplicateKeyException e) {
			throw new AdminException("같은 상위 카테고리에 같은 이름이 있습니다.");
		}
		return "카테고리를 저장했습니다.";
	}

	private static Predicate<Category> child(Category parent) {
		return c -> parent.categoryCode().equals(c.parentCode());
	}

	private static Category one(List<Category> all, String code) {
		return all.stream().filter(c -> c.categoryCode().equals(code)).findFirst().orElseThrow(AdminException.NotFound::new);
	}

	private static String name(AdminCatalogView.CategoryBody b) {
		return AdminAccountService.text(b.categoryName(), 50, "카테고리 이름");
	}

	private static int order(AdminCatalogView.CategoryBody b) {
		if (b.sortOrder() == null || b.sortOrder() < 0 || b.sortOrder() > 999) {
			throw new AdminException("정렬 순서는 0~999로 적어 주세요.");
		}
		return b.sortOrder();
	}

	private String notice(AdminCatalogView.CategoryBody b) {
		if (mapper.findCodes("NOTICE_TYPE").stream().noneMatch(n -> n.code().equals(b.noticeType()))) {
			throw new AdminException("고시 유형을 골라 주세요.");
		}
		return b.noticeType();
	}
}
