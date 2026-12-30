package com.fashionmall.product.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.HtmlUtils;
import org.springframework.web.util.UriComponentsBuilder;

import com.fashionmall.brand.domain.Brand;
import com.fashionmall.brand.domain.BrandShippingPolicy;
import com.fashionmall.brand.domain.Seller;
import com.fashionmall.brand.mapper.BrandMapper;
import com.fashionmall.benefit.service.CouponIssueService;
import com.fashionmall.common.photo.DemoPhotos;
import com.fashionmall.common.web.Link;
import com.fashionmall.common.web.Row;
import com.fashionmall.community.service.ReviewService;
import com.fashionmall.member.domain.MemberGrade;
import com.fashionmall.member.mapper.MemberMapper;
import com.fashionmall.product.domain.Product;
import com.fashionmall.product.domain.ProductCategory;
import com.fashionmall.product.domain.ProductColor;
import com.fashionmall.product.domain.ProductMaterial;
import com.fashionmall.product.domain.ProductMeasureItem;
import com.fashionmall.product.domain.ProductNotice;
import com.fashionmall.product.domain.ProductSize;
import com.fashionmall.product.domain.ProductSizeMeasure;
import com.fashionmall.product.domain.ProductStdCare;
import com.fashionmall.product.domain.ProductStdColor;
import com.fashionmall.product.domain.ProductStdMaterial;
import com.fashionmall.product.dto.CategoryNode;
import com.fashionmall.product.dto.OptionCell;
import com.fashionmall.product.dto.PriceBounds;
import com.fashionmall.product.dto.ProductCard;
import com.fashionmall.product.dto.ProductDetailView;
import com.fashionmall.product.dto.ProductListPage;
import com.fashionmall.product.dto.ProductSearch;
import com.fashionmall.product.mapper.ProductLikeMapper;
import com.fashionmall.product.mapper.ProductMapper;

/**
 * 상품: 상품 목록·상품 상세 화면 값 만들기.
 * 노출 조건·거르기·정렬·쪽 나누기는 매퍼 SQL(ProductMapper.xml)이 하고, 여기서는 화면에 맞게 모으고 글자를 붙인다.
 */
@Service
@Transactional(readOnly = true)
public class ProductService {

	/** 한 쪽 상품 수 최대 (주소로 size를 크게 줘도 이 이상은 안 줌) */
	static final int MAX_PAGE_SIZE = 100;

	private static final Map<String, String> PART = Map.of("OUTER", "겉감", "LINING", "안감", "FILLING", "충전재", "UPPER", "갑피", "SOLE", "밑창");
	private static final Map<String, String> CARE_GROUP = new LinkedHashMap<>();
	private static final Map<String, String> NOTICE_TYPE = Map.of("CLOTHING", "의류", "SHOES", "구두/신발", "BAG", "가방",
			"FASHION_ACC", "패션잡화(모자·벨트·액세서리)", "JEWELRY_WATCH", "귀금속/보석/시계류");
	static {
		CARE_GROUP.put("WASH", "물세탁");
		CARE_GROUP.put("BLEACH", "표백");
		CARE_GROUP.put("TUMBLE_DRY", "건조기");
		CARE_GROUP.put("NATURAL_DRY", "자연 건조");
		CARE_GROUP.put("IRON", "다림질");
		CARE_GROUP.put("DRYCLEAN", "드라이클리닝");
		CARE_GROUP.put("WETCLEAN", "웨트클리닝");
	}

	private final ProductMapper productMapper;
	private final ProductLikeMapper likeMapper;
	private final BrandMapper brandMapper;
	private final MemberMapper memberMapper;
	private final ReviewService reviewService;
	private final DemoPhotos photos;
	private final CouponIssueService couponService;
	private final RestockAlertService restockService;
	private final Clock clock;

	public ProductService(ProductMapper productMapper, ProductLikeMapper likeMapper, BrandMapper brandMapper,
			MemberMapper memberMapper, ReviewService reviewService, DemoPhotos photos, CouponIssueService couponService,
			RestockAlertService restockService, Clock clock) {
		this.productMapper = productMapper;
		this.likeMapper = likeMapper;
		this.brandMapper = brandMapper;
		this.memberMapper = memberMapper;
		this.reviewService = reviewService;
		this.photos = photos;
		this.couponService = couponService;
		this.restockService = restockService;
		this.clock = clock;
	}

	public CategoryTree categoryTree() {
		return new CategoryTree(productMapper.findCategories());
	}

	// ---------------------------------------------------------------- 상품 카드

	/** 목록 이미지: 기초 데이터의 주소가 가짜라 상품 코드별 예시 사진으로 */
	/** 조건에 맞는 상품 카드만 (쪽 나누기·거르기 화면 값 없이, 브랜드 목록 미리 보기 등) */
	public List<ProductCard> cards(ProductSearch cond, String memberId) {
		return withLiked(withPhotos(productMapper.searchProducts(cond, LocalDateTime.now(clock))), memberId);
	}

	/** 살 수 있는 옵션이 하나라도 있는지 */
	public boolean inStock(String productCode) {
		return productMapper.findOptionCells(productCode).stream().anyMatch(OptionCell::isOnSale);
	}

	public int count(ProductSearch cond) {
		return productMapper.countProducts(cond, LocalDateTime.now(clock));
	}

	/** 조건에 맞는 상품의 말단 카테고리별 수 */
	public List<com.fashionmall.product.dto.CategoryCount> categoryCounts(ProductSearch cond) {
		return productMapper.categoryCounts(cond, LocalDateTime.now(clock));
	}

	/** 조건에 맞는 상품의 대분류별 수 (상품이 있는 대분류만, 카테고리 정렬 순) */
	public List<com.fashionmall.product.dto.CategoryCount> rootCategoryCounts(ProductSearch cond) {
		CategoryTree tree = categoryTree();
		Map<String, Integer> sum = new java.util.HashMap<>();
		categoryCounts(cond).forEach(c -> sum.merge(tree.rootCode(c.categoryCode()), c.productCount(), Integer::sum));
		return tree.roots().stream().filter(r -> sum.containsKey(r.getCategoryCode()))
				.map(r -> new com.fashionmall.product.dto.CategoryCount(r.getCategoryCode(), r.getCategoryName(), sum.get(r.getCategoryCode()))).toList();
	}

	private List<ProductCard> withPhotos(List<ProductCard> cards) {
		for (ProductCard c : cards) {
			c.setImageUrl(photos.product(c.getProductCode(), 0, 600, 800));
			if (c.getBgColor() == null) {
				c.setBgColor("#eeeeee");
			}
		}
		return cards;
	}

	private static int discountRate(Product p) {
		return p.getListPrice() == 0 ? 0 : (int) Math.round((p.getListPrice() - p.getSalePrice()) * 100.0 / p.getListPrice());
	}

	/** 보는 회원이 찜한 카드 표시 (한 쪽의 상품 코드로 한 번에 조회) */
	private List<ProductCard> withLiked(List<ProductCard> cards, String memberId) {
		if (memberId == null || cards.isEmpty()) {
			return cards;
		}
		java.util.Set<String> liked = new java.util.HashSet<>(
				likeMapper.findLikedCodes(memberId, cards.stream().map(ProductCard::getProductCode).toList()));
		cards.forEach(c -> c.setLiked(liked.contains(c.getProductCode())));
		return cards;
	}

	/** 신상품: 판매 시작일시 최신 순 n개 */
	public List<ProductCard> newArrivals(int n) {
		return newArrivals(n, null);
	}

	/** @param memberId 보는 회원 (찜 표시, 비회원이면 null) */
	public List<ProductCard> newArrivals(int n, String memberId) {
		ProductSearch c = new ProductSearch();
		c.setSize(n);
		return withLiked(withPhotos(productMapper.searchProducts(c, LocalDateTime.now(clock))), memberId);
	}

	// ---------------------------------------------------------------- 상품 목록

	public ProductListPage list(ProductSearch cond) {
		return list(cond, null);
	}

	/** @param memberId 보는 회원 (찜 표시, 비회원이면 null) */
	public ProductListPage list(ProductSearch cond, String memberId) {
		CategoryTree tree = categoryTree();
		ProductCategory selected = tree.get(cond.getCategory());
		if (selected == null) {
			cond.setCategory(null); // 없거나 쓰지 않는 카테고리는 전체로
		}
		if (java.util.Arrays.stream(ProductSearch.SORTS).noneMatch(x -> x[0].equals(cond.getSort()))) {
			cond.setSort("new");
		}
		cond.setSize(Math.min(Math.max(cond.getSize(), 1), MAX_PAGE_SIZE));
		LocalDateTime now = LocalDateTime.now(clock);
		int total = productMapper.countProducts(cond, now);
		int pages = Math.max(1, (total + cond.getSize() - 1) / cond.getSize());
		cond.setPage(Math.min(Math.max(cond.getPage(), 1), pages));

		ProductListPage page = new ProductListPage();
		page.setCond(cond);
		page.setTotal(total);
		page.setItems(withLiked(withPhotos(productMapper.searchProducts(cond, now)), memberId));
		page.setPath(selected == null ? List.of() : tree.path(selected.getCategoryCode()));
		page.setTitle(cond.getQ() != null ? "‘" + cond.getQ() + "’ 검색 결과"
				: selected == null ? ("Y".equals(cond.getExclusive()) ? "단독 상품" : "전체 상품") : selected.getCategoryName());

		// 카테고리 메뉴: 전체 트리를 보내고 화면이 ＋로 펼침 (지금 카테고리의 상위 경로는 처음부터 펼침)
		List<CategoryNode> nav = new ArrayList<>();
		nav.add(new CategoryNode(null, "전체", url(cond, "category", null), selected == null, false, List.of()));
		List<String> onPath = page.getPath().stream().map(ProductCategory::getCategoryCode).toList();
		nav.addAll(navNodes(tree, tree.roots(), onPath, cond));
		page.setCategoryNav(nav);

		page.setGenderLinks(List.of(new Link("전체", url(cond, "gender", null), cond.getGender() == null || cond.getGender().isBlank()),
				new Link("WOMEN", url(cond, "gender", "WOMEN"), "WOMEN".equals(cond.getGender())),
				new Link("MEN", url(cond, "gender", "MEN"), "MEN".equals(cond.getGender()))));
		List<Link> sorts = new ArrayList<>();
		for (String[] s : ProductSearch.SORTS) {
			sorts.add(new Link(s[1], url(cond, "sort", s[0]), s[0].equals(cond.getSort())));
		}
		page.setSortLinks(sorts);
		List<Link> pageLinks = new ArrayList<>();
		for (int i = 1; pages > 1 && i <= pages; i++) {
			pageLinks.add(new Link(String.valueOf(i), UriComponentsBuilder.fromUriString(url(cond, "page", null)).replaceQueryParam("page", i).toUriString(), i == cond.getPage()));
		}
		page.setPageLinks(pageLinks);
		page.setColors(productMapper.findStdColors());
		page.setMaterials(productMapper.findStdMaterials());
		page.setPrices(ProductSearch.PRICES);
		PriceBounds bounds = productMapper.priceBounds(cond.withoutPrice(), now);
		page.setPriceBounds(bounds == null || bounds.min() == null ? new PriceBounds(null, null)
				: new PriceBounds(bounds.min() / 10000 * 10000, (bounds.max() + 9999) / 10000 * 10000));
		page.setResetUrl(url(cond, "page", null, false));
		return page;
	}

	private List<CategoryNode> navNodes(CategoryTree tree, List<ProductCategory> cats, List<String> onPath, ProductSearch cond) {
		List<CategoryNode> nodes = new ArrayList<>();
		String current = onPath.isEmpty() ? null : onPath.get(onPath.size() - 1);
		for (ProductCategory c : cats) {
			String code = c.getCategoryCode();
			List<CategoryNode> children = navNodes(tree, tree.children(code), onPath, cond);
			nodes.add(new CategoryNode(code, c.getCategoryName(), url(cond, "category", code), code.equals(current),
					onPath.contains(code) && !children.isEmpty(), children));
		}
		return nodes;
	}

	/** 지금 조건에서 한 값만 바꾼 상품 목록 주소 (쪽 번호는 처음으로) */
	private static String url(ProductSearch c, String name, String value) {
		return url(c, name, value, true);
	}

	/** @param keepFilters 색상·가격·소재 거르기도 유지 */
	private static String url(ProductSearch c, String name, String value, boolean keepFilters) {
		UriComponentsBuilder b = UriComponentsBuilder.fromPath(c.getQ() != null ? "/search" : c.getBrand() != null ? "/brands/" + c.getBrand() : "/products");
		Map<String, Object> single = new LinkedHashMap<>();
		single.put("q", c.getQ());
		single.put("category", c.getCategory());
		single.put("gender", c.getGender());
		single.put("exclusive", c.getExclusive());
		single.put("sort", "new".equals(c.getSort()) ? null : c.getSort());
		single.put(name, value);
		single.forEach((k, v) -> {
			if (v != null && !v.toString().isBlank() && !(k.equals("sort") && v.equals("new"))) {
				b.queryParam(k, v);
			}
		});
		if (keepFilters) {
			c.getColor().forEach(v -> b.queryParam("color", v));
			c.getMaterial().forEach(v -> b.queryParam("material", v));
			if (c.getPriceRange() != null) {
				b.queryParam("price", c.getPrice());
			}
		}
		return b.encode().toUriString();
	}

	// ---------------------------------------------------------------- 상품 상세

	/**
	 * @param memberId 로그인 회원(비회원이면 null): 적립 예정 포인트·나와 비슷한 체형 리뷰
	 * @return 고객에게 보이지 않는 상품(검수 전·판매 중지·판매 시작 전)은 빈 값
	 */
	public Optional<ProductDetailView> detail(String productCode, boolean photo, boolean similar, String memberId) {
		Product p = productMapper.findVisibleProduct(productCode, LocalDateTime.now(clock));
		if (p == null) {
			return Optional.empty();
		}
		String pc = p.getProductCode();
		Brand brand = brandMapper.findBrand(p.getBrandId());
		Seller seller = brandMapper.findSeller(brand.getSellerId());
		BrandShippingPolicy ship = brandMapper.findShippingPolicy(brand.getBrandId());
		CategoryTree tree = categoryTree();

		ProductDetailView v = new ProductDetailView();
		v.setProduct(p);
		v.setBrand(brand);
		v.setSeller(seller);
		v.setShipping(ship);
		v.setStat(productMapper.findStat(pc));
		v.setLiked(memberId != null && likeMapper.existsLike(memberId, pc));
		v.setPath(tree.path(p.getCategoryCode()));
		v.setDiscountRate(discountRate(p));
		// 이 상품에 쓸 수 있는 내려받기 쿠폰, 신청해 둔 재입고 알림
		List<String> categoryPath = v.getPath().stream().map(com.fashionmall.product.domain.ProductCategory::getCategoryCode).toList();
		v.setCoupons(couponService.offers(memberId, c -> c.appliesTo(p.getBrandId(), pc, categoryPath)));
		v.setAlertedOptions(restockService.alertedOptions(memberId, pc));
		point(v, p, memberId);

		// 갤러리: 상품 갤러리 이미지 순서대로(올린 사진, 기초 데이터는 예시 사진)
		int n = Math.max(productMapper.findImages(pc).size(), 1);
		List<String> thumbs = new ArrayList<>(), larges = new ArrayList<>();
		for (int k = 0; k < n; k++) {
			thumbs.add(photos.gallery(pc, k, 160, 213));
			larges.add(photos.gallery(pc, k, 1000, 1333));
		}
		v.setGalleryThumbs(thumbs);
		v.setGalleryImages(larges);

		// 옵션: 컬러 × 사이즈, 재고는 옵션 재고
		v.setColors(productMapper.findColors(pc));
		v.setColorHex(productMapper.findStdColors().stream().collect(Collectors.toMap(ProductStdColor::getColorCode, ProductStdColor::getHexCode)));
		v.setSizes(productMapper.findSizes(pc));
		List<OptionCell> cells = productMapper.findOptionCells(pc);
		v.setCells(cells);
		v.setSelectedColorNo(v.getColors().isEmpty() ? 0 : v.getColors().get(0).getColorNo());
		v.setSelectedSizeNo(v.getSizes().stream().map(ProductSize::getSizeNo)
				.filter(s -> cells.stream().anyMatch(c -> c.getColorNo() == v.getSelectedColorNo() && c.getSizeNo() == s && c.isOnSale()))
				.findFirst().orElse(0));

		v.setDetailHtml(Optional.ofNullable(productMapper.findDetail(pc)).map(d -> renderDetail(d.getDetailHtml(), pc)).orElse(""));
		sizeTable(v, pc);
		Map<String, String> materialName = productMapper.findStdMaterials().stream().collect(Collectors.toMap(ProductStdMaterial::getMaterialCode, ProductStdMaterial::getMaterialName));
		List<Row> mats = new ArrayList<>();
		for (ProductMaterial m : productMapper.findMaterials(pc)) {
			mats.add(new Row(PART.getOrDefault(m.getPartType(), m.getPartType()), materialName.getOrDefault(m.getMaterialCode(), m.getMaterialCode()),
					m.getRatio() == null ? null : plain(m.getRatio()) + "%"));
		}
		v.setMaterials(mats);
		Map<String, ProductStdCare> care = productMapper.findStdCares().stream().collect(Collectors.toMap(ProductStdCare::getCareCode, Function.identity()));
		v.setCares(productMapper.findCares(pc).stream() // 분류 순서는 SQL
				.map(c -> new Row(CARE_GROUP.get(c.getCareGroupType()), care.containsKey(c.getCareCode()) ? care.get(c.getCareCode()).getCareName() : c.getCareCode())).toList());
		Optional.ofNullable(productMapper.findNotice(pc)).ifPresent(nt -> notice(v, nt));
		sellerAndShipping(v, seller, ship);

		v.setReviews(reviewService.section(pc, photo, similar, memberId));
		return Optional.of(v);
	}

	/** 적립: 로그인 회원은 그 등급 적립률, 비회원은 등급별 적립률 범위 안내 (구매 확정 때 지급) */
	private void point(ProductDetailView v, Product p, String memberId) {
		Optional<MemberGrade> grade = Optional.ofNullable(memberId == null ? null : memberMapper.findGradeOf(memberId));
		if (grade.isPresent()) {
			MemberGrade g = grade.get();
			v.setPointAmount(BigDecimal.valueOf(p.getSalePrice()).multiply(g.getPointRate()).divide(BigDecimal.valueOf(100), 0, RoundingMode.DOWN).longValue());
			v.setPointNote(g.getGradeName() + " 등급 " + plain(g.getPointRate()) + "% · 구매 확정 때");
			return;
		}
		List<MemberGrade> grades = memberMapper.findActiveGrades();
		if (!grades.isEmpty()) {
			v.setPointNote("회원 등급별 " + plain(grades.get(0).getPointRate()) + "~" + plain(grades.get(grades.size() - 1).getPointRate()) + "% · 구매 확정 때 ("
					+ grades.get(0).getGradeName() + "~" + grades.get(grades.size() - 1).getGradeName() + ")");
		}
	}

	/** 사이즈 정보 표: 상품 사이즈(행) × 실측 항목(열), 단위 cm */
	private void sizeTable(ProductDetailView v, String pc) {
		List<ProductSizeMeasure> meas = productMapper.findSizeMeasures(pc);
		List<ProductMeasureItem> items = productMapper.findMeasureItems(pc);
		List<Row> rows = new ArrayList<>();
		for (ProductSize z : v.getSizes()) {
			List<String> cells = new ArrayList<>();
			for (ProductMeasureItem i : items) {
				cells.add(meas.stream().filter(m -> m.getSizeNo().equals(z.getSizeNo()) && m.getMeasureItemCode().equals(i.getMeasureItemCode()))
						.findFirst().map(m -> plain(m.getMeasureValue())).orElse("-"));
			}
			rows.add(new Row(z.getSizeLabel(), cells));
		}
		v.setMeasureItems(items);
		v.setSizeRows(rows);
	}

	/** 상품정보제공 고시: 입력된 항목만, 고시 유형에 맞는 이름으로 */
	private void notice(ProductDetailView v, ProductNotice n) {
		String t = n.getNoticeType();
		v.setNoticeTypeLabel(NOTICE_TYPE.getOrDefault(t, t));
		v.setCareNote(n.getCareText());
		List<Row> rows = new ArrayList<>();
		add(rows, "종류", n.getItemKind());
		add(rows, "JEWELRY_WATCH".equals(t) ? "소재·순도·밴드 재질" : "BAG".equals(t) || "FASHION_ACC".equals(t) ? "소재" : "제품 소재", n.getMaterialText());
		add(rows, "색상", n.getColorText());
		add(rows, "BAG".equals(t) ? "크기" : "치수", n.getSizeText());
		add(rows, "중량", n.getWeightText());
		add(rows, "제조자", n.getManufacturerName());
		add(rows, "수입자", n.getImporterName());
		add(rows, "JEWELRY_WATCH".equals(t) ? "제조국(원산지·가공지)" : "제조국", n.getMadeIn());
		add(rows, "CLOTHING".equals(t) ? "세탁 방법 및 취급 시 주의사항" : "JEWELRY_WATCH".equals(t) ? "착용 시 주의사항" : "취급 시 주의사항", n.getCareText());
		add(rows, "제조연월", n.getManufacturedYm());
		add(rows, "주요 사양", n.getSpecText());
		add(rows, "보증서 제공 여부", n.getIsWarrantyCard() == null ? null : "Y".equals(n.getIsWarrantyCard()) ? "제공" : "제공하지 않음");
		add(rows, "품질보증기준", n.getQualityWarranty());
		add(rows, "A/S 책임자와 전화번호", n.getAsManagerName() + " " + n.getAsPhone());
		v.setNoticeRows(rows);
	}

	private static void add(List<Row> rows, String label, String value) {
		if (value != null && !value.isBlank()) {
			rows.add(new Row(label, value));
		}
	}

	private static void sellerAndShipping(ProductDetailView v, Seller s, BrandShippingPolicy pol) {
		List<Row> seller = new ArrayList<>();
		seller.add(new Row("상호", s.getSellerName()));
		seller.add(new Row("대표자", s.getCeoName()));
		seller.add(new Row("사업자등록번호", s.getBizRegNo().replaceFirst("(\\d{3})(\\d{2})(\\d{5})", "$1-$2-$3")));
		seller.add(new Row("통신판매업 신고번호", s.getMailOrderNo() == null ? "신고 면제" : s.getMailOrderNo()));
		seller.add(new Row("사업장 소재지", s.getBizAddress1() + (s.getBizAddress2() == null ? "" : " " + s.getBizAddress2())));
		seller.add(new Row("고객센터", s.getCsPhone() + " · " + s.getCsEmail()));
		v.setSellerRows(seller);
		List<Row> ship = new ArrayList<>();
		if (pol != null) {
			String base = pol.getBaseShippingFee() == 0 ? "무료" : won(pol.getBaseShippingFee()) + "원"
					+ (pol.getFreeShippingMinAmount() == null ? "" : " (이 브랜드 " + won(pol.getFreeShippingMinAmount()) + "원 이상 무료)");
			ship.add(new Row("배송비", base));
			ship.add(new Row("지역 추가 배송비", "제주 " + won(pol.getJejuExtraFee()) + "원 · 도서산간 " + won(pol.getRemoteExtraFee()) + "원 (무료 배송이어도 부과)"));
			ship.add(new Row("반품 배송비", won(pol.getReturnShippingFee()) + "원 (편도, 고객 사유)"));
			ship.add(new Row("교환 배송비", won(pol.getExchangeShippingFee()) + "원 (왕복, 같은 상품의 다른 옵션만)"));
			ship.add(new Row("반품 주소", "(" + pol.getReturnZipcode() + ") " + pol.getReturnAddress1() + (pol.getReturnAddress2() == null ? "" : " " + pol.getReturnAddress2())));
		}
		v.setShippingRows(ship);
	}

	private static final Pattern IMG = Pattern.compile("<img [^>]*>");
	private static final Pattern IMG_SRC = Pattern.compile("src=\"(/api/files/products/\\d{6}/[0-9a-f]{32}\\.jpg)\"");
	private static final Pattern ALLOWED = Pattern.compile("&lt;(/?)(p|h3|b|strong|br|hr)&gt;");

	/**
	 * 상세 본문 그리기: 저장할 때 허용한 태그(p·h3·b·strong·br·hr·img)만 살리고 나머지는 글자로.
	 * 브랜드 관리자가 올린 이미지는 그대로, 기초 데이터의 가짜 이미지 주소는 그 상품 예시 사진으로 바꿈(첫 장은 갤러리 대표라 두 번째 사진부터).
	 */
	private String renderDetail(String html, String pc) {
		StringBuilder out = new StringBuilder();
		Matcher m = IMG.matcher(html);
		int last = 0, k = 0;
		while (m.find()) {
			out.append(text(html.substring(last, m.start())));
			Matcher src = IMG_SRC.matcher(m.group());
			String url = src.find() ? src.group(1) : photos.detailDemo(pc, 1 + k++, 1100, 1375);
			out.append("<div class=\"im det\" style=\"background:#eee\"><img src=\"").append(url)
					.append("\" alt=\"상세 이미지\" loading=\"lazy\"></div>");
			last = m.end();
		}
		out.append(text(html.substring(last)));
		return out.toString();
	}

	private static String text(String s) {
		// 저장된 글은 이미 이스케이프되어 있어(&amp; 등) 한 번 풀고 다시 이스케이프 (두 번 이스케이프되면 &amp;가 글자로 보임)
		return ALLOWED.matcher(HtmlUtils.htmlEscape(HtmlUtils.htmlUnescape(s), "UTF-8")).replaceAll("<$1$2>");
	}

	private static String plain(BigDecimal n) {
		return n == null ? "" : n.stripTrailingZeros().toPlainString();
	}

	private static String won(Long n) {
		return n == null ? "0" : String.format("%,d", n);
	}
}
