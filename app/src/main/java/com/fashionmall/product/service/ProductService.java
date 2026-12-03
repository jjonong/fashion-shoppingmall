package com.fashionmall.product.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;
import org.springframework.web.util.UriComponentsBuilder;

import com.fashionmall.benefit.service.CouponService;
import com.fashionmall.brand.domain.Brand;
import com.fashionmall.brand.domain.BrandShippingPolicy;
import com.fashionmall.brand.domain.Seller;
import com.fashionmall.brand.repository.BrandRepository;
import com.fashionmall.common.photo.DemoPhotos;
import com.fashionmall.common.web.Link;
import com.fashionmall.common.web.Row;
import com.fashionmall.community.service.ReviewService;
import com.fashionmall.member.domain.MemberGrade;
import com.fashionmall.member.repository.MemberRepository;
import com.fashionmall.product.domain.Product;
import com.fashionmall.product.domain.ProductCategory;
import com.fashionmall.product.domain.ProductColor;
import com.fashionmall.product.domain.ProductMaterial;
import com.fashionmall.product.domain.ProductMeasureItem;
import com.fashionmall.product.domain.ProductNotice;
import com.fashionmall.product.domain.ProductOption;
import com.fashionmall.product.domain.ProductOptionStock;
import com.fashionmall.product.domain.ProductSize;
import com.fashionmall.product.domain.ProductSizeMeasure;
import com.fashionmall.product.domain.ProductStat;
import com.fashionmall.product.domain.ProductStdCare;
import com.fashionmall.product.domain.ProductStdColor;
import com.fashionmall.product.domain.ProductStdMaterial;
import com.fashionmall.product.dto.OptionCell;
import com.fashionmall.product.dto.ProductCard;
import com.fashionmall.product.dto.ProductDetailView;
import com.fashionmall.product.dto.ProductListPage;
import com.fashionmall.product.dto.ProductSearch;
import com.fashionmall.product.repository.ProductMasterRepository;
import com.fashionmall.product.repository.ProductRepository;

/** 상품: 메인·상품 목록·상품 상세 화면 값 만들기 */
@Service
public class ProductService {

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

	private final ProductRepository productRepository;
	private final ProductMasterRepository masterRepository;
	private final BrandRepository brandRepository;
	private final MemberRepository memberRepository;
	private final ReviewService reviewService;
	private final CouponService couponService;
	private final DemoPhotos photos;

	public ProductService(ProductRepository productRepository, ProductMasterRepository masterRepository, BrandRepository brandRepository,
			MemberRepository memberRepository, ReviewService reviewService, CouponService couponService, DemoPhotos photos) {
		this.productRepository = productRepository;
		this.masterRepository = masterRepository;
		this.brandRepository = brandRepository;
		this.memberRepository = memberRepository;
		this.reviewService = reviewService;
		this.couponService = couponService;
		this.photos = photos;
	}

	public CategoryTree categoryTree() {
		return new CategoryTree(masterRepository.findCategories());
	}

	// ---------------------------------------------------------------- 상품 카드

	private List<ProductCard> cards(List<Product> products) {
		CategoryTree tree = categoryTree();
		Map<String, String> hex = masterRepository.findStdColors().stream().collect(Collectors.toMap(ProductStdColor::getColorCode, ProductStdColor::getHexCode));
		Map<String, Brand> brands = new LinkedHashMap<>();
		List<ProductCard> list = new ArrayList<>();
		for (Product p : products) {
			Brand b = brands.computeIfAbsent(p.getBrandId(), id -> brandRepository.findById(id).orElseThrow());
			ProductStat s = productRepository.findStat(p.getProductCode());
			List<ProductColor> colors = productRepository.findColors(p.getProductCode());
			ProductCard c = new ProductCard();
			c.setProductCode(p.getProductCode());
			c.setBrandId(b.getBrandId());
			c.setBrandNameEn(b.getBrandNameEn());
			c.setProductName(p.getProductName());
			c.setListPrice(p.getListPrice());
			c.setSalePrice(p.getSalePrice());
			c.setDiscountRate(discountRate(p));
			c.setExclusive("Y".equals(p.getIsExclusive()));
			c.setImageUrl(photos.product(p.getProductCode(), 0, 600, 800)); // 목록 이미지(없으면 갤러리 대표): 예시 사진
			c.setBgColor(colors.isEmpty() ? "#eeeeee" : hex.getOrDefault(colors.get(0).getColorCode(), "#eeeeee"));
			c.setRatingAvg(s.getRatingAvg());
			c.setReviewCount(s.getReviewCount());
			c.setLikeCount(s.getLikeCount());
			c.setRootCategory(tree.rootCode(p.getCategoryCode()));
			list.add(c);
		}
		return list;
	}

	private static int discountRate(Product p) {
		return p.getListPrice() == 0 ? 0 : (int) Math.round((p.getListPrice() - p.getSalePrice()) * 100.0 / p.getListPrice());
	}

	/** 신상품: 판매 시작일시 최신 순 */
	public List<ProductCard> newArrivals(int n) {
		ProductSearch c = new ProductSearch();
		c.setSize(n);
		return cards(productRepository.search(c, LocalDateTime.now()));
	}

	/** BEST: 찜 수 많은 순 (같으면 판매가 높은 순) */
	public List<ProductCard> best() {
		List<ProductCard> list = new ArrayList<>(cards(productRepository.findVisible(LocalDateTime.now())));
		list.sort(Comparator.comparing(ProductCard::getLikeCount).reversed().thenComparing(Comparator.comparing(ProductCard::getSalePrice).reversed()));
		return list;
	}

	// ---------------------------------------------------------------- 상품 목록

	public ProductListPage list(ProductSearch cond) {
		CategoryTree tree = categoryTree();
		ProductCategory selected = tree.get(cond.getCategory());
		if (selected == null) {
			cond.setCategory(null);
		}
		cond.setCategoryCodes(selected == null ? new ArrayList<>() : tree.selfAndDescendants(selected.getCategoryCode()));
		LocalDateTime now = LocalDateTime.now();
		int total = productRepository.count(cond, now);
		int pages = Math.max(1, (total + cond.getSize() - 1) / cond.getSize());
		cond.setPage(Math.min(Math.max(cond.getPage(), 1), pages));

		ProductListPage page = new ProductListPage();
		page.setCond(cond);
		page.setTotal(total);
		page.setItems(cards(productRepository.search(cond, now)));
		page.setPath(selected == null ? List.of() : tree.path(selected.getCategoryCode()));
		page.setTitle(selected == null ? ("Y".equals(cond.getExclusive()) ? "단독 상품" : "전체 상품") : selected.getCategoryName());

		// 카테고리 메뉴: 최상위 + 선택한 카테고리 경로의 하위만 펼침
		List<Link> nav = new ArrayList<>();
		nav.add(new Link("전체", url(cond, "category", null), selected == null));
		List<String> onPath = page.getPath().stream().map(ProductCategory::getCategoryCode).toList();
		addNav(nav, tree, tree.roots(), onPath, cond, 0);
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
		page.setColors(masterRepository.findStdColors());
		page.setMaterials(masterRepository.findStdMaterials());
		page.setPrices(ProductSearch.PRICES);
		page.setResetUrl(url(cond, "page", null, false));
		return page;
	}

	private void addNav(List<Link> nav, CategoryTree tree, List<ProductCategory> cats, List<String> onPath, ProductSearch cond, int depth) {
		for (ProductCategory c : cats) {
			boolean open = onPath.contains(c.getCategoryCode());
			nav.add(new Link(c.getCategoryName(), url(cond, "category", c.getCategoryCode()), onPath.isEmpty() ? false : onPath.get(onPath.size() - 1).equals(c.getCategoryCode()), depth));
			if (open) {
				addNav(nav, tree, tree.children(c.getCategoryCode()), onPath, cond, depth + 1);
			}
		}
	}

	/** 지금 조건에서 한 값만 바꾼 상품 목록 주소 (쪽 번호는 처음으로) */
	private static String url(ProductSearch c, String name, String value) {
		return url(c, name, value, true);
	}

	/** @param keepFilters 색상·가격·소재 거르기도 유지 */
	private static String url(ProductSearch c, String name, String value, boolean keepFilters) {
		UriComponentsBuilder b = UriComponentsBuilder.fromPath("/products");
		Map<String, Object> single = new LinkedHashMap<>();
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
			c.getPrice().forEach(v -> b.queryParam("price", v));
		}
		return b.encode().toUriString();
	}

	// ---------------------------------------------------------------- 상품 상세

	/**
	 * @param memberId 로그인 회원(비회원이면 null): 적립 예정 포인트·나와 비슷한 체형 리뷰
	 * @return 고객에게 보이지 않는 상품(검수 전·판매 중지·판매 시작 전)은 빈 값
	 */
	public Optional<ProductDetailView> detail(String productCode, boolean photo, boolean similar, String memberId) {
		LocalDateTime now = LocalDateTime.now();
		Optional<Product> found = productRepository.findByCode(productCode).filter(p -> "APPROVED".equals(p.getInspectStatus())
				&& !"PAUSED".equals(p.getStatus()) && !p.getSaleStartedAt().isAfter(now));
		if (found.isEmpty()) {
			return Optional.empty();
		}
		Product p = found.get();
		String pc = p.getProductCode();
		Brand brand = brandRepository.findById(p.getBrandId()).orElseThrow();
		Seller seller = brandRepository.findSeller(brand.getSellerId()).orElseThrow();
		BrandShippingPolicy ship = brandRepository.findShippingPolicy(brand.getBrandId()).orElse(null);
		CategoryTree tree = categoryTree();

		ProductDetailView v = new ProductDetailView();
		v.setProduct(p);
		v.setBrand(brand);
		v.setSeller(seller);
		v.setShipping(ship);
		v.setStat(productRepository.findStat(pc));
		v.setPath(tree.path(p.getCategoryCode()));
		v.setDiscountRate(discountRate(p));
		point(v, p, memberId);

		// 갤러리: 상품 갤러리 이미지 순서대로(예시 사진)
		int n = Math.max(productRepository.findImages(pc).size(), 1);
		List<String> thumbs = new ArrayList<>(), larges = new ArrayList<>();
		for (int k = 0; k < n; k++) {
			thumbs.add(photos.product(pc, k, 160, 213));
			larges.add(photos.product(pc, k, 1000, 1333));
		}
		v.setGalleryThumbs(thumbs);
		v.setGalleryImages(larges);

		// 옵션: 컬러 × 사이즈, 재고는 옵션 재고
		v.setColors(productRepository.findColors(pc));
		v.setColorHex(masterRepository.findStdColors().stream().collect(Collectors.toMap(ProductStdColor::getColorCode, ProductStdColor::getHexCode)));
		v.setSizes(productRepository.findSizes(pc));
		Map<Integer, Integer> stock = productRepository.findStocks(pc).stream().collect(Collectors.toMap(ProductOptionStock::getOptionNo, ProductOptionStock::getStockQty));
		List<OptionCell> cells = new ArrayList<>();
		for (ProductOption o : productRepository.findOptions(pc)) {
			OptionCell c = new OptionCell();
			c.setOptionNo(o.getOptionNo());
			c.setColorNo(o.getColorNo());
			c.setSizeNo(o.getSizeNo());
			c.setStockQty(stock.getOrDefault(o.getOptionNo(), 0));
			c.setOnSale("ACTIVE".equals(o.getStatus()) && c.getStockQty() > 0);
			cells.add(c);
		}
		v.setCells(cells);
		v.setSelectedColorNo(v.getColors().isEmpty() ? 0 : v.getColors().get(0).getColorNo());
		v.setSelectedSizeNo(v.getSizes().stream().map(ProductSize::getSizeNo)
				.filter(s -> cells.stream().anyMatch(c -> c.getColorNo() == v.getSelectedColorNo() && c.getSizeNo() == s && c.isOnSale()))
				.findFirst().orElse(0));

		v.setDetailHtml(productRepository.findDetail(pc).map(d -> renderDetail(d.getDetailHtml(), pc)).orElse(""));
		sizeTable(v, pc);
		Map<String, String> materialName = masterRepository.findStdMaterials().stream().collect(Collectors.toMap(ProductStdMaterial::getMaterialCode, ProductStdMaterial::getMaterialName));
		List<Row> mats = new ArrayList<>();
		for (ProductMaterial m : productRepository.findMaterials(pc)) {
			mats.add(new Row(PART.getOrDefault(m.getPartType(), m.getPartType()), materialName.getOrDefault(m.getMaterialCode(), m.getMaterialCode()),
					m.getRatio() == null ? null : plain(m.getRatio()) + "%"));
		}
		v.setMaterials(mats);
		Map<String, ProductStdCare> care = masterRepository.findStdCares().stream().collect(Collectors.toMap(ProductStdCare::getCareCode, Function.identity()));
		List<String> groupOrder = new ArrayList<>(CARE_GROUP.keySet());
		v.setCares(productRepository.findCares(pc).stream().sorted(Comparator.comparing(c -> groupOrder.indexOf(c.getCareGroupType())))
				.map(c -> new Row(CARE_GROUP.get(c.getCareGroupType()), care.containsKey(c.getCareCode()) ? care.get(c.getCareCode()).getCareName() : c.getCareCode())).toList());
		productRepository.findNotice(pc).ifPresent(nt -> notice(v, nt));
		sellerAndShipping(v, seller, ship);

		List<String> pathCodes = v.getPath().stream().map(ProductCategory::getCategoryCode).toList();
		v.setProductCoupons(couponService.productCoupons(p, pathCodes, now));
		v.setCartCoupons(couponService.downloadableCartCoupons(now));
		v.setReviews(reviewService.section(pc, photo, similar, memberId));
		return Optional.of(v);
	}

	/** 적립: 로그인 회원은 그 등급 적립률, 비회원은 등급별 적립률 범위 안내 (구매 확정 때 지급) */
	private void point(ProductDetailView v, Product p, String memberId) {
		Optional<MemberGrade> grade = memberId == null ? Optional.empty() : memberRepository.findGradeOf(memberId);
		if (grade.isPresent()) {
			MemberGrade g = grade.get();
			v.setPointAmount(BigDecimal.valueOf(p.getSalePrice()).multiply(g.getPointRate()).divide(BigDecimal.valueOf(100), 0, RoundingMode.DOWN).longValue());
			v.setPointNote(g.getGradeName() + " 등급 " + plain(g.getPointRate()) + "% · 구매 확정 때");
			return;
		}
		List<MemberGrade> grades = memberRepository.findGrades();
		if (!grades.isEmpty()) {
			v.setPointNote("회원 등급별 " + plain(grades.get(0).getPointRate()) + "~" + plain(grades.get(grades.size() - 1).getPointRate()) + "% · 구매 확정 때 ("
					+ grades.get(0).getGradeName() + "~" + grades.get(grades.size() - 1).getGradeName() + ")");
		}
	}

	/** 사이즈 정보 표: 상품 사이즈(행) × 실측 항목(열), 단위 cm */
	private void sizeTable(ProductDetailView v, String pc) {
		List<ProductSizeMeasure> meas = productRepository.findSizeMeasures(pc);
		List<ProductMeasureItem> items = masterRepository.findMeasureItems().stream()
				.filter(i -> meas.stream().anyMatch(m -> m.getMeasureItemCode().equals(i.getMeasureItemCode()))).toList();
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
	private static final Pattern ALLOWED = Pattern.compile("&lt;(/?)(p|h3|b|strong|br)&gt;");

	/**
	 * 상세 본문 그리기: 저장할 때 허용한 태그(p·h3·b·strong·br·img)만 살리고 나머지는 글자로.
	 * 기초 데이터의 이미지 주소는 가짜라 그 상품 예시 사진으로 바꿈(첫 장은 갤러리 대표라 두 번째 사진부터).
	 */
	private String renderDetail(String html, String pc) {
		StringBuilder out = new StringBuilder();
		Matcher m = IMG.matcher(html);
		int last = 0, k = 0;
		while (m.find()) {
			out.append(text(html.substring(last, m.start())));
			out.append("<div class=\"im det\" style=\"background:#eee\"><img src=\"").append(photos.product(pc, 1 + k++, 1100, 1375))
					.append("\" alt=\"상세 이미지\" loading=\"lazy\"></div>");
			last = m.end();
		}
		out.append(text(html.substring(last)));
		return out.toString();
	}

	private static String text(String s) {
		return ALLOWED.matcher(HtmlUtils.htmlEscape(s, "UTF-8")).replaceAll("<$1$2>");
	}

	private static String plain(BigDecimal n) {
		return n == null ? "" : n.stripTrailingZeros().toPlainString();
	}

	private static String won(Long n) {
		return n == null ? "0" : String.format("%,d", n);
	}
}
