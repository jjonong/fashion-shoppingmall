package com.fashionmall.brand.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.util.HtmlUtils;

import com.fashionmall.brand.dto.PartnerProductForm;
import com.fashionmall.brand.dto.PartnerProductRows.MeasureRef;
import com.fashionmall.brand.dto.PartnerProductRows.OptionRow;
import com.fashionmall.brand.dto.PartnerProductRows.PastRow;
import com.fashionmall.brand.dto.PartnerProductRows.ProductRow;
import com.fashionmall.brand.dto.PartnerProductView;
import com.fashionmall.brand.dto.PartnerProductView.CareGroup;
import com.fashionmall.brand.dto.PartnerProductView.CategoryRef;
import com.fashionmall.brand.dto.PartnerProductView.Code;
import com.fashionmall.brand.dto.PartnerProductView.History;
import com.fashionmall.brand.dto.PartnerProductView.StockCell;
import com.fashionmall.brand.dto.PartnerProductView.StockColor;
import com.fashionmall.brand.mapper.PartnerProductMapper;
import com.fashionmall.brand.web.PartnerUser;
import com.fashionmall.common.photo.DemoPhotos;
import com.fashionmall.common.upload.ProductPhotoStore;
import com.fashionmall.product.domain.Product;
import com.fashionmall.product.domain.ProductCare;
import com.fashionmall.product.domain.ProductCategory;
import com.fashionmall.product.domain.ProductColor;
import com.fashionmall.product.domain.ProductImage;
import com.fashionmall.product.domain.ProductInspectHistory;
import com.fashionmall.product.domain.ProductLabelImage;
import com.fashionmall.product.domain.ProductMaterial;
import com.fashionmall.product.domain.ProductNotice;
import com.fashionmall.product.domain.ProductOption;
import com.fashionmall.product.domain.ProductSize;
import com.fashionmall.product.domain.ProductSizeMeasure;
import com.fashionmall.product.domain.ProductStat;
import com.fashionmall.product.domain.ProductStdCare;
import com.fashionmall.product.domain.ProductStockHistory;
import com.fashionmall.product.mapper.StockMapper;
import com.fashionmall.product.service.DetailHtml;

/**
 * 브랜드 관리자 센터 상품 관리·등록·수정.
 * <ul>
 * <li>등록: 상품·상세·집계·컬러·사이즈·옵션·옵션 재고(입고 이력)·갤러리 이미지·소재·세탁 방법·실측·정보 고시를 한 트랜잭션에 넣고 검수 요청(검수 대기).
 * 운영자가 승인하기 전에는 고객에게 보이지 않는다.</li>
 * <li>수정: 상품 코드·브랜드는 바꾸지 않음. 컬러·사이즈·옵션은 지우지 않고(지난 주문·장바구니가 가리킴) 옵션은 판매 중지로,
 * 재고는 화면을 열 때 값과의 차이만큼 더하고 빼며(그 사이 주문으로 줄어든 재고를 덮어쓰지 않게) 사유와 함께 재고 조정 이력.
 * 검수 승인 상품은 저장하면 바로 반영(다시 검수하지 않음), 반려 상품은 저장하면 다시 검수 요청.</li>
 * <li>검수는 운영자 페이지가 없어 연습용 승인·반려 버튼(처리 주체 운영자, 등록자 A:demo).</li>
 * </ul>
 * 모든 조회·처리는 맡은 브랜드 안에서만(아니면 없는 것처럼 404).
 */
@Service
public class PartnerProductService {

	static final int PAGE_SIZE = 20;
	static final int MAX_IMAGES = 10;
	public static final int MAX_LABELS = 5;

	static final Map<String, String> INSPECT_TEXT = Map.of("PENDING", "검수 대기", "APPROVED", "승인", "REJECTED", "반려");
	static final Map<String, String> ACTION_TEXT = Map.of("REQUEST", "검수 요청", "APPROVE", "승인", "REJECT", "반려");
	static final Set<String> STATUSES = new HashSet<>(List.of("ACTIVE", "PAUSED", "ENDED")); // Set.of는 contains(null)에서 예외
	static final Set<String> GENDERS = new HashSet<>(List.of("WOMEN", "MEN", "UNISEX"));
	static final Map<String, String> PARTS = linked("OUTER", "겉감", "LINING", "안감", "FILLING", "충전재", "UPPER", "갑피", "SOLE", "밑창");
	static final Map<String, String> NOTICE_TYPES = linked("CLOTHING", "의류", "SHOES", "구두/신발", "BAG", "가방", "FASHION_ACC", "패션잡화",
			"JEWELRY_WATCH", "귀금속/시계");
	static final Map<String, String> CARE_GROUPS = linked("WASH", "물세탁", "BLEACH", "표백", "TUMBLE_DRY", "건조기", "NATURAL_DRY", "자연 건조",
			"IRON", "다림질", "DRYCLEAN", "드라이클리닝", "WETCLEAN", "웨트클리닝");
	private static final Pattern IMG = Pattern.compile("<img [^>]*>");
	private static final Pattern IMG_SRC = Pattern.compile("src=\"([^\"]*)\"");
	private static final String DEMO_PHOTO = "https://images.unsplash.com/";

	private final PartnerProductMapper mapper;
	private final StockMapper stockMapper;
	private final DemoPhotos photos;
	private final ProductPhotoStore store;
	private final ProductPhotoCache cache;
	private final Clock clock;

	public PartnerProductService(PartnerProductMapper mapper, StockMapper stockMapper, DemoPhotos photos, ProductPhotoStore store,
			ProductPhotoCache cache, Clock clock) {
		this.mapper = mapper;
		this.stockMapper = stockMapper;
		this.photos = photos;
		this.store = store;
		this.cache = cache;
		this.clock = clock;
	}

	// ===== 목록 =====

	@Transactional(readOnly = true)
	public PartnerProductView.Page products(PartnerUser user, String brand, String inspect, String q, int page) {
		Set<String> scope = user.scope(brand);
		String in = inspect != null && Set.of("APPROVED", "PENDING", "REJECTED", "REJECTED_ONCE").contains(inspect) ? inspect : "ALL";
		String query = q == null || q.isBlank() ? null : q.trim();
		int total = mapper.countProducts(scope, in, query);
		int pages = Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
		int p = Math.min(Math.max(page, 1), pages);
		List<ProductRow> rows = mapper.findProducts(scope, in, query, PAGE_SIZE, (p - 1) * PAGE_SIZE);
		List<String> codes = rows.stream().map(ProductRow::productCode).toList();
		Map<String, List<OptionRow>> options = codes.isEmpty() ? Map.of()
				: mapper.findOptions(codes).stream().collect(Collectors.groupingBy(OptionRow::productCode, LinkedHashMap::new, Collectors.toList()));
		Map<String, List<ProductInspectHistory>> histories = codes.isEmpty() ? Map.of()
				: mapper.findHistories(codes).stream().collect(Collectors.groupingBy(ProductInspectHistory::getProductCode));
		LocalDateTime now = LocalDateTime.now(clock);
		List<PartnerProductView.Row> out = new ArrayList<>();
		for (ProductRow r : rows) {
			List<OptionRow> ops = options.getOrDefault(r.productCode(), List.of());
			List<String> sizes = ops.stream().map(OptionRow::sizeLabel).distinct().toList();
			Map<Integer, List<OptionRow>> byColor = ops.stream().collect(Collectors.groupingBy(OptionRow::colorNo, LinkedHashMap::new, Collectors.toList()));
			List<StockColor> stock = byColor.values().stream().map(list -> new StockColor(list.get(0).brandColorName(),
					sizes.stream().map(s -> list.stream().filter(o -> o.sizeLabel().equals(s)).findFirst()
							.map(o -> new StockCell(o.optionNo(), o.stockQty(), "ACTIVE".equals(o.status()))).orElse(null)).toList()))
					.toList();
			out.add(new PartnerProductView.Row(r.productCode(), r.brandNameEn(), r.productName(), r.categoryName(), r.gender(), r.listPrice(),
					r.salePrice(), r.inspectStatus(), INSPECT_TEXT.get(r.inspectStatus()), r.inspectApprovedAt(), r.status(), r.saleStartedAt(),
					visible(r.inspectStatus(), r.status(), r.saleStartedAt(), now), r.totalStock(), r.likeCount(), r.reviewCount(),
					r.rejectCount() > 0, photos.product(r.productCode(), 0, 120, 160), sizes, stock,
					history(histories.getOrDefault(r.productCode(), List.of()))));
		}
		return new PartnerProductView.Page(out, total, p, pages, in);
	}

	private static boolean visible(String inspect, String status, LocalDateTime saleStartedAt, LocalDateTime now) {
		return "APPROVED".equals(inspect) && "ACTIVE".equals(status) && saleStartedAt != null && !saleStartedAt.isAfter(now);
	}

	private static List<History> history(List<ProductInspectHistory> list) {
		return list.stream().map(h -> new History(h.getCreatedAt(), h.getActionType(), ACTION_TEXT.get(h.getActionType()),
				"BRAND".equals(h.getActorType()) ? "브랜드" : "운영자", h.getReason())).toList();
	}

	// ===== 기준 데이터 =====

	@Transactional(readOnly = true)
	public PartnerProductView.FormRefs refs(PartnerUser user) {
		List<PartnerProductView.BrandRef> brands = mapper.findBrands(user.brandIds()).stream()
				.map(b -> new PartnerProductView.BrandRef(b.getBrandId(), b.getBrandNameEn(), b.getAsManagerName(), b.getAsPhone(), b.getQualityWarranty()))
				.toList();
		List<Code> colors = mapper.findStdColors().stream().map(c -> new Code(c.getColorCode(), c.getColorName(), c.getHexCode())).toList();
		List<Code> materials = mapper.findStdMaterials().stream().map(m -> new Code(m.getMaterialCode(), m.getMaterialName(), null)).toList();
		Map<String, List<Code>> careCodes = new LinkedHashMap<>();
		CARE_GROUPS.keySet().forEach(g -> careCodes.put(g, new ArrayList<>()));
		for (ProductStdCare c : mapper.findStdCares()) {
			careCodes.computeIfAbsent(c.getCareGroupType(), k -> new ArrayList<>()).add(new Code(c.getCareCode(), c.getCareName(), null));
		}
		List<CareGroup> cares = careCodes.entrySet().stream().map(e -> new CareGroup(e.getKey(), CARE_GROUPS.get(e.getKey()), e.getValue())).toList();
		return new PartnerProductView.FormRefs(brands, categories(), colors, materials, cares, codes(PARTS), codes(NOTICE_TYPES));
	}

	private static List<Code> codes(Map<String, String> map) {
		return map.entrySet().stream().map(e -> new Code(e.getKey(), e.getValue(), null)).toList();
	}

	/** 말단 카테고리 + 상위 경로 이름 + 실측 항목(말단에서 위로 올라가며 가장 가까운 카테고리에 지정된 항목) */
	private List<CategoryRef> categories() {
		List<ProductCategory> all = mapper.findCategories();
		Map<String, ProductCategory> byCode = new HashMap<>();
		all.forEach(c -> byCode.put(c.getCategoryCode(), c));
		Set<String> parents = all.stream().map(ProductCategory::getParentCode).filter(Objects::nonNull).collect(Collectors.toSet());
		Map<String, List<Code>> measures = new HashMap<>();
		for (MeasureRef m : mapper.findCategoryMeasures()) {
			measures.computeIfAbsent(m.categoryCode(), k -> new ArrayList<>()).add(new Code(m.measureItemCode(), m.measureItemName(), null));
		}
		Map<CategoryRef, String> out = new HashMap<>(); // 값 = 메뉴 순서(1단부터의 차례)
		for (ProductCategory c : all) {
			if (parents.contains(c.getCategoryCode())) {
				continue;
			}
			List<String> names = new ArrayList<>();
			List<Code> items = null;
			boolean ok = true;
			String order = "";
			for (ProductCategory x = c; x != null; x = x.getParentCode() == null ? null : byCode.get(x.getParentCode())) {
				names.add(0, x.getCategoryName());
				order = "%05d/".formatted(all.indexOf(x)) + order;
				if (items == null) {
					items = measures.get(x.getCategoryCode());
				}
				if (x.getParentCode() != null && !byCode.containsKey(x.getParentCode())) {
					ok = false; // 상위가 사용 중지
				}
			}
			if (ok) {
				out.put(new CategoryRef(c.getCategoryCode(), String.join(" > ", names), c.getItemType(), c.getDefaultNoticeType(),
						items == null ? List.of() : items), order);
			}
		}
		return out.entrySet().stream().sorted(Map.Entry.comparingByValue()).map(Map.Entry::getKey).toList();
	}

	/** 전에 올린 비슷한 상품: 같은 카테고리, 없으면 같은 품목. 제조자·제조국은 그것도 없으면 가장 최근 상품에서 */
	@Transactional(readOnly = true)
	public PartnerProductView.Past past(PartnerUser user, String brandId, String categoryCode) {
		if (brandId == null || !user.brandIds().contains(brandId)) {
			throw new PartnerException("담당 브랜드만 선택할 수 있습니다.");
		}
		List<PastRow> all = mapper.findPast(brandId);
		List<PastRow> same = all.stream().filter(r -> r.categoryCode().equals(categoryCode)).toList();
		List<PastRow> near = same;
		if (same.isEmpty()) {
			Map<String, String> types = categories().stream().collect(Collectors.toMap(CategoryRef::code, CategoryRef::itemType));
			String type = types.get(categoryCode);
			near = all.stream().filter(r -> type != null && type.equals(types.get(r.categoryCode()))).toList();
		}
		Long list = null, sale = null;
		List<String> sizes = List.of();
		List<PartnerProductForm.Measure> measures = List.of();
		if (!near.isEmpty()) {
			PastRow mid = near.stream().sorted(Comparator.comparing(PastRow::listPrice)).toList().get(near.size() / 2);
			list = mid.listPrice();
			sale = mid.salePrice();
			List<ProductSize> past = mapper.findSizes(near.get(0).productCode());
			sizes = past.stream().map(ProductSize::getSizeLabel).toList();
			if (!same.isEmpty()) {
				Map<Integer, Integer> at = index(past.stream().map(ProductSize::getSizeNo).toList());
				measures = mapper.findMeasures(near.get(0).productCode()).stream()
						.map(m -> new PartnerProductForm.Measure(at.get(m.getSizeNo()), m.getMeasureItemCode(), m.getMeasureValue())).toList();
			}
		}
		ProductNotice n = all.isEmpty() ? null : mapper.findNotice((near.isEmpty() ? all : near).get(0).productCode());
		return new PartnerProductView.Past(list, sale, sizes, measures, n == null ? null : n.getManufacturerName(), n == null ? null : n.getImporterName(),
				n == null ? null : n.getMadeIn());
	}

	// ===== 수정 화면 =====

	@Transactional(readOnly = true)
	public PartnerProductView.Edit edit(PartnerUser user, String productCode) {
		owned(user, mapper.findProduct(productCode));
		return view(productCode);
	}

	/** 코드 → 이름 (운영자 검수 화면이 폼 값을 읽기 쉽게: "MATERIAL:WOOL" → 울) */
	@Transactional(readOnly = true)
	public Map<String, String> codeNames() {
		return codeNames(categories());
	}

	private Map<String, String> codeNames(List<CategoryRef> categories) {
		Map<String, String> m = new HashMap<>();
		categories.forEach(c -> {
			m.put("CATEGORY:" + c.code(), c.path());
			c.measureItems().forEach(i -> m.put("MEASURE:" + i.code(), i.name()));
		});
		mapper.findStdColors().forEach(c -> m.put("COLOR:" + c.getColorCode(), c.getColorName()));
		mapper.findStdMaterials().forEach(x -> m.put("MATERIAL:" + x.getMaterialCode(), x.getMaterialName()));
		mapper.findStdCares().forEach(c -> m.put("CARE:" + c.getCareCode(), c.getCareName()));
		PARTS.forEach((k, v) -> m.put("PART:" + k, v));
		NOTICE_TYPES.forEach((k, v) -> m.put("NOTICE:" + k, v));
		return m;
	}

	/** 상품 한 개의 모든 값. 브랜드 확인 없이 읽으므로 운영자 화면이나 확인을 마친 곳에서만 */
	@Transactional(readOnly = true)
	public PartnerProductView.Edit view(String productCode) {
		return views(List.of(productCode)).get(productCode);
	}

	/** 상품 여러 개의 모든 값 (운영자 검수 목록) */
	@Transactional(readOnly = true)
	public Map<String, PartnerProductView.Edit> views(List<String> productCodes) {
		if (productCodes.isEmpty()) {
			return Map.of();
		}
		List<CategoryRef> categories = categories();
		Map<String, String> names = codeNames(categories);
		Map<String, PartnerProductView.Edit> out = new LinkedHashMap<>();
		productCodes.forEach(c -> out.put(c, view(c, categories, names)));
		return out;
	}

	private PartnerProductView.Edit view(String productCode, List<CategoryRef> categories, Map<String, String> names) {
		Product p = mapper.findProduct(productCode);
		if (p == null) {
			throw new PartnerException.NotFound();
		}
		List<ProductColor> colors = mapper.findColors(productCode);
		List<ProductSize> sizes = mapper.findSizes(productCode);
		Map<Integer, Integer> colorIdx = index(colors.stream().map(ProductColor::getColorNo).toList());
		Map<Integer, Integer> sizeIdx = index(sizes.stream().map(ProductSize::getSizeNo).toList());
		List<ProductImage> images = mapper.findImages(productCode);
		List<String> previews = new ArrayList<>();
		for (int k = 0; k < images.size(); k++) {
			previews.add(photos.gallery(productCode, k, 400, 400));
		}
		Map<String, String> cares = new LinkedHashMap<>();
		mapper.findCares(productCode).forEach(c -> cares.put(c.getCareGroupType(), c.getCareCode()));
		ProductNotice n = mapper.findNotice(productCode);
		PartnerProductForm.Notice notice = n == null ? null
				: new PartnerProductForm.Notice(n.getNoticeType(), n.getItemKind(), n.getMaterialText(), n.getColorText(), n.getSizeText(),
						n.getWeightText(), n.getManufacturerName(), n.getImporterName(), n.getMadeIn(), n.getCareText(), n.getManufacturedYm(),
						n.getSpecText(), n.getIsWarrantyCard() == null ? null : "Y".equals(n.getIsWarrantyCard()), n.getQualityWarranty(),
						n.getAsManagerName(), n.getAsPhone());
		PartnerProductForm form = new PartnerProductForm(p.getBrandId(), p.getCategoryCode(), p.getProductName(), p.getStyleNo(), p.getGender(),
				p.getListPrice(), p.getSalePrice(), p.getSaleStartedAt().truncatedTo(ChronoUnit.MINUTES).toString(), "Y".equals(p.getIsExclusive()),
				p.getStatus(),
				images.stream().map(i -> new PartnerProductForm.Image(i.getImageUrl(), i.getColorNo() == null ? null : colorIdx.get(i.getColorNo()))).toList(),
				p.getListImageUrl(), detailForEditor(productCode, mapper.findDetailHtml(productCode)),
				colors.stream().map(c -> new PartnerProductForm.Color(c.getColorNo(), c.getBrandColorName(), c.getColorCode())).toList(),
				sizes.stream().map(z -> new PartnerProductForm.Size(z.getSizeNo(), z.getSizeLabel())).toList(),
				mapper.findOptions(List.of(productCode)).stream().map(o -> new PartnerProductForm.Option(o.optionNo(), colorIdx.get(o.colorNo()),
						sizeIdx.get(o.sizeNo()), o.extraPrice(), o.stockQty(), o.stockQty(), "ACTIVE".equals(o.status()))).toList(),
				mapper.findMaterials(productCode).stream().map(m -> new PartnerProductForm.Material(m.getPartType(), m.getMaterialCode(), m.getRatio())).toList(),
				cares,
				mapper.findMeasures(productCode).stream().map(m -> new PartnerProductForm.Measure(sizeIdx.get(m.getSizeNo()), m.getMeasureItemCode(),
						m.getMeasureValue())).toList(),
				notice, null, mapper.findLabels(productCode));
		ProductStat st = mapper.findStat(productCode);
		LocalDateTime now = LocalDateTime.now(clock);
		String listPreview = p.getListImageUrl() == null ? null : photos.product(productCode, 0, 400, 400);
		return new PartnerProductView.Edit(productCode, form, previews, listPreview, p.getInspectStatus(), INSPECT_TEXT.get(p.getInspectStatus()),
				p.getInspectApprovedAt(), !p.getSaleStartedAt().isAfter(now), visible(p.getInspectStatus(), p.getStatus(), p.getSaleStartedAt(), now),
				st == null ? 0 : st.getLikeCount(), st == null ? 0 : st.getReviewCount(), p.getUpdatedBy(), p.getUpdatedAt(),
				history(mapper.findHistories(List.of(productCode))), ProductCheck.of(form, categories, names, YearMonth.from(now)));
	}

	private static Map<Integer, Integer> index(List<Integer> nos) {
		Map<Integer, Integer> m = new HashMap<>();
		for (int i = 0; i < nos.size(); i++) {
			m.put(nos.get(i), i);
		}
		return m;
	}

	/** 편집기에 넣을 본문: 기초 데이터의 가짜 이미지 주소는 상품 상세 화면과 같은 예시 사진으로 (올린 이미지는 그대로) */
	private String detailForEditor(String productCode, String html) {
		if (html == null) {
			return "";
		}
		StringBuilder out = new StringBuilder();
		Matcher m = IMG.matcher(html);
		int last = 0, k = 0;
		while (m.find()) {
			out.append(html, last, m.start());
			Matcher src = IMG_SRC.matcher(m.group());
			String url = src.find() ? HtmlUtils.htmlUnescape(src.group(1)) : "";
			if (!ProductPhotoCache.uploaded(url)) {
				url = photos.detailDemo(productCode, 1 + k++, 1100, 1375);
			}
			out.append("<img src=\"").append(HtmlUtils.htmlEscape(url, "UTF-8")).append("\">");
			last = m.end();
		}
		out.append(html.substring(last));
		return out.toString();
	}

	// ===== 등록 =====

	@Transactional
	public PartnerProductView.Saved create(PartnerUser user, PartnerProductForm f) {
		if (f == null) {
			throw new PartnerException("상품 정보를 입력해 주십시오.");
		}
		String brandId = text(f.brandId(), 30, "브랜드", true);
		if (!user.brandIds().contains(brandId)) {
			throw new PartnerException("담당 브랜드만 선택할 수 있습니다.");
		}
		LocalDateTime now = LocalDateTime.now(clock).withNano(0);
		Checked c = check(f, null, Set.of(), Set.of(), Set.of(), "", null, now);
		String actor = user.actor();

		Product p = new Product();
		p.setBrandId(brandId);
		fill(p, c);
		p.setSaleStartedAt(c.saleStartedAt == null ? now : c.saleStartedAt);
		p.setCreatedBy(actor);
		p.setUpdatedBy(actor);
		for (int attempt = 0;; attempt++) {
			p.setProductCode(mapper.nextProductCode());
			try {
				mapper.insertProduct(p);
				break;
			} catch (DuplicateKeyException e) {
				if (styleConflict(e)) {
					throw new PartnerException("해당 브랜드에 이미 등록된 품번입니다.");
				}
				if (attempt >= 2) {
					throw e;
				}
			}
		}
		String code = p.getProductCode();
		mapper.upsertDetail(code, c.detailHtml, actor);
		mapper.insertStat(code, actor);
		List<Integer> colorNos = new ArrayList<>();
		for (int i = 0; i < c.colors.size(); i++) {
			colorNos.add(i + 1);
			mapper.insertColor(color(code, i + 1, c.colors.get(i), i, actor));
		}
		List<Integer> sizeNos = new ArrayList<>();
		for (int i = 0; i < c.sizes.size(); i++) {
			sizeNos.add(i + 1);
			mapper.insertSize(size(code, i + 1, c.sizes.get(i).label(), i, actor));
		}
		int optionNo = 0;
		for (PartnerProductForm.Option o : c.options) {
			insertOption(code, ++optionNo, colorNos.get(o.color()), sizeNos.get(o.size()), o, actor, "상품 등록 입고");
		}
		writeChildren(code, c, colorNos, sizeNos, actor);
		inspect(code, "REQUEST", "BRAND", null, actor);
		cache.evict(code);
		return new PartnerProductView.Saved(code, "PENDING",
				"상품을 등록하고 검수를 요청했습니다. 운영자 승인 후 판매 시작일시부터 고객에게 공개됩니다.");
	}

	// ===== 수정 =====

	@Transactional
	public PartnerProductView.Saved update(PartnerUser user, String productCode, PartnerProductForm f) {
		Product p = owned(user, mapper.lockProduct(productCode));
		if (f == null) {
			throw new PartnerException("상품 정보를 입력해 주십시오.");
		}
		String actor = user.actor();
		LocalDateTime now = LocalDateTime.now(clock).withNano(0);
		List<ProductColor> oldColors = mapper.findColors(productCode);
		List<ProductSize> oldSizes = mapper.findSizes(productCode);
		List<OptionRow> oldOptions = mapper.findOptions(List.of(productCode));
		List<ProductImage> oldImages = mapper.findImages(productCode);
		String oldDetail = mapper.findDetailHtml(productCode);
		Set<String> oldImageUrls = oldImages.stream().map(ProductImage::getImageUrl).collect(Collectors.toSet());
		Set<String> oldLabels = new HashSet<>(mapper.findLabels(productCode));
		Checked c = check(f, p, oldImageUrls, oldLabels, srcs(oldDetail), p.getListImageUrl(), oldOptions, now);

		// 컬러·사이즈: 있던 것은 모두 그대로 있어야 함(지우지 않음)
		Set<Integer> colorKeep = c.colors.stream().map(PartnerProductForm.Color::colorNo).filter(Objects::nonNull).collect(Collectors.toSet());
		if (!colorKeep.equals(oldColors.stream().map(ProductColor::getColorNo).collect(Collectors.toSet()))) {
			throw new PartnerException("등록된 컬러는 삭제할 수 없습니다. 해당 컬러 옵션을 판매 중지로 변경해 주십시오.");
		}
		Set<Integer> sizeKeep = c.sizes.stream().map(PartnerProductForm.Size::sizeNo).filter(Objects::nonNull).collect(Collectors.toSet());
		if (!sizeKeep.equals(oldSizes.stream().map(ProductSize::getSizeNo).collect(Collectors.toSet()))) {
			throw new PartnerException("등록된 사이즈는 삭제할 수 없습니다. 해당 사이즈 옵션을 판매 중지로 변경해 주십시오.");
		}

		String beforeInspect = p.getInspectStatus();
		String oldList = p.getListImageUrl();
		fill(p, c);
		if (c.saleStartedAt != null && p.getSaleStartedAt().isAfter(now)) {
			p.setSaleStartedAt(c.saleStartedAt); // 아직 판매 전일 때만 바꿈
		}
		String status = c.status == null ? p.getStatus() : c.status;
		p.setEndedAt("ENDED".equals(status) ? (p.getEndedAt() != null ? p.getEndedAt() : now) : null);
		p.setStatus(status);
		p.setUpdatedBy(actor);
		try {
			mapper.updateProduct(p);
		} catch (DuplicateKeyException e) {
			throw new PartnerException(styleConflict(e) ? "해당 브랜드에 이미 등록된 품번입니다." : "저장하지 못했습니다. 다시 시도해 주십시오.");
		}
		mapper.upsertDetail(productCode, c.detailHtml, actor);

		int nextColor = oldColors.stream().mapToInt(ProductColor::getColorNo).max().orElse(0);
		List<Integer> colorNos = new ArrayList<>();
		for (int i = 0; i < c.colors.size(); i++) {
			PartnerProductForm.Color col = c.colors.get(i);
			if (col.colorNo() != null) {
				colorNos.add(col.colorNo());
				mapper.updateColor(color(productCode, col.colorNo(), col, i, actor));
			} else {
				colorNos.add(++nextColor);
				mapper.insertColor(color(productCode, nextColor, col, i, actor));
			}
		}
		int nextSize = oldSizes.stream().mapToInt(ProductSize::getSizeNo).max().orElse(0);
		mapper.tempSizeLabels(productCode); // 사이즈 이름을 서로 바꿔도 UNIQUE에 걸리지 않게
		List<Integer> sizeNos = new ArrayList<>();
		for (int i = 0; i < c.sizes.size(); i++) {
			PartnerProductForm.Size z = c.sizes.get(i);
			if (z.sizeNo() != null) {
				sizeNos.add(z.sizeNo());
				mapper.updateSize(size(productCode, z.sizeNo(), z.label(), i, actor));
			} else {
				sizeNos.add(++nextSize);
				mapper.insertSize(size(productCode, nextSize, z.label(), i, actor));
			}
		}

		Map<Integer, OptionRow> oldByNo = oldOptions.stream().collect(Collectors.toMap(OptionRow::optionNo, o -> o));
		int nextOption = oldOptions.stream().mapToInt(OptionRow::optionNo).max().orElse(0);
		for (PartnerProductForm.Option o : c.options) {
			int colorNo = colorNos.get(o.color());
			int sizeNo = sizeNos.get(o.size());
			if (o.optionNo() == null) {
				insertOption(productCode, ++nextOption, colorNo, sizeNo, o, actor, "옵션 추가 입고");
				continue;
			}
			OptionRow old = oldByNo.get(o.optionNo());
			if (old.colorNo() != colorNo || old.sizeNo() != sizeNo) {
				throw new PartnerException("등록된 옵션의 컬러·사이즈는 변경할 수 없습니다.");
			}
			mapper.updateOption(productCode, o.optionNo(), o.extraPrice(), o.active() ? "ACTIVE" : "PAUSED", actor);
			int delta = o.stock() - o.baseStock();
			if (delta != 0) {
				if (mapper.adjustStock(productCode, o.optionNo(), delta, actor) == 0) {
					throw new PartnerException(old.brandColorName() + " / " + old.sizeLabel()
							+ " 주문으로 재고가 감소하여 요청한 수량을 차감할 수 없습니다. 페이지를 새로고침한 후 다시 입력해 주십시오.");
				}
				stockHistory(productCode, o.optionNo(), "ADJUST", delta, c.stockReason, actor);
			}
		}
		mapper.deleteImages(productCode);
		mapper.deleteLabels(productCode);
		mapper.deleteMaterials(productCode);
		mapper.deleteCares(productCode);
		mapper.deleteMeasures(productCode);
		mapper.deleteNotice(productCode);
		writeChildren(productCode, c, colorNos, sizeNos, actor);

		String message;
		String inspect = beforeInspect;
		if ("REJECTED".equals(beforeInspect)) {
			mapper.updateInspect(productCode, "PENDING", actor);
			inspect(productCode, "REQUEST", "BRAND", null, actor);
			inspect = "PENDING";
			message = "수정 사항을 반영하여 재검수를 요청했습니다.";
		} else if ("PENDING".equals(beforeInspect)) {
			message = "저장했습니다. 현재 검수 대기 중이며 운영자 승인 후 고객에게 공개됩니다.";
		} else {
			message = "저장했습니다. 검수 승인 상품이므로 고객 화면에 즉시 반영됩니다.";
		}

		// 빠진 사진 파일은 커밋 뒤에 지움 (롤백되면 그대로)
		Set<String> keep = new HashSet<>(c.images.stream().map(PartnerProductForm.Image::url).toList());
		keep.addAll(srcs(c.detailHtml));
		keep.addAll(c.labels);
		if (c.listImageUrl != null) {
			keep.add(c.listImageUrl);
		}
		Set<String> gone = new HashSet<>(oldImageUrls);
		gone.addAll(srcs(oldDetail));
		gone.addAll(oldLabels);
		if (oldList != null) {
			gone.add(oldList);
		}
		gone.removeAll(keep);
		afterCommit(() -> gone.forEach(store::delete));
		cache.evict(productCode);
		return new PartnerProductView.Saved(productCode, inspect, message);
	}

	/** 판매 상태만 바꾸기 (상품 관리 목록) */
	@Transactional
	public void setStatus(PartnerUser user, String productCode, String status) {
		owned(user, mapper.lockProduct(productCode));
		if (!STATUSES.contains(status)) {
			throw new PartnerException("판매 상태를 선택해 주십시오.");
		}
		mapper.updateStatus(productCode, status, user.actor());
	}

	/** 운영자 검수: 검수 대기 상품은 승인·반려, 이미 승인한 상품은 반려(승인 취소)만. 권한 확인은 운영자 페이지에서 */
	@Transactional
	public void inspectByAdmin(String productCode, boolean approve, String reason, String actor) {
		Product p = mapper.lockProduct(productCode);
		if (p == null) {
			throw new PartnerException.NotFound();
		}
		if (!"PENDING".equals(p.getInspectStatus()) && (approve || !"APPROVED".equals(p.getInspectStatus()))) {
			throw new PartnerException("이미 처리한 상품입니다.");
		}
		String why = approve ? null : text(reason, 200, "반려 사유", true);
		mapper.updateInspect(productCode, approve ? "APPROVED" : "REJECTED", actor);
		inspect(productCode, approve ? "APPROVE" : "REJECT", "ADMIN", why, actor);
	}

	/** 상품 사진 올리기 → 주소 (저장 전이라 상품과 아직 연결되지 않음) */
	public String upload(MultipartFile file) {
		return store.save(file, YearMonth.now(clock));
	}

	// ===== 검사 =====

	/** 검사를 마친 폼 값 */
	private static final class Checked {
		String categoryCode, productName, styleNo, gender, status, listImageUrl, detailHtml, stockReason;
		long listPrice, salePrice;
		boolean exclusive;
		LocalDateTime saleStartedAt;
		List<PartnerProductForm.Image> images;
		List<String> labels;
		List<PartnerProductForm.Color> colors;
		List<PartnerProductForm.Size> sizes;
		List<PartnerProductForm.Option> options;
		List<PartnerProductForm.Material> materials;
		Map<String, String> cares;
		List<PartnerProductForm.Measure> measures;
		ProductNotice notice;
	}

	private Checked check(PartnerProductForm f, Product current, Set<String> oldImages, Set<String> oldLabels, Set<String> oldDetailSrcs, String oldListImage,
			List<OptionRow> oldOptions, LocalDateTime now) {
		Checked c = new Checked();
		c.productName = text(f.productName(), 200, "상품 이름", true);
		c.styleNo = text(f.styleNo(), 50, "브랜드 품번", false);
		c.gender = f.gender();
		if (!GENDERS.contains(c.gender)) {
			throw new PartnerException("성별을 선택해 주십시오.");
		}
		CategoryRef category = categories().stream().filter(x -> x.code().equals(f.categoryCode())).findFirst()
				.orElseThrow(() -> new PartnerException("카테고리를 마지막 단계까지 선택해 주십시오."));
		c.categoryCode = category.code();
		if (f.listPrice() == null || f.salePrice() == null || f.listPrice() < 100 || f.salePrice() < 100 || f.listPrice() > 100_000_000) {
			throw new PartnerException("정가·판매가는 100원 ~ 1억 원으로 입력해 주십시오.");
		}
		if (f.salePrice() > f.listPrice()) {
			throw new PartnerException("판매가는 정가보다 클 수 없습니다.");
		}
		c.listPrice = f.listPrice();
		c.salePrice = f.salePrice();
		c.exclusive = Boolean.TRUE.equals(f.exclusive());
		if (f.saleStartedAt() != null && !f.saleStartedAt().isBlank()) {
			try {
				c.saleStartedAt = LocalDateTime.parse(f.saleStartedAt().trim()).withSecond(0).withNano(0);
			} catch (DateTimeParseException e) {
				throw new PartnerException("판매 시작일시를 확인해 주십시오.");
			}
			if (c.saleStartedAt.isAfter(now.plusYears(1))) {
				throw new PartnerException("판매 시작일시는 1년 안으로 설정해 주십시오.");
			}
			if (c.saleStartedAt.isBefore(now) && (current == null || current.getSaleStartedAt().isAfter(now))) {
				c.saleStartedAt = now; // 지난 시각이면 지금부터
			}
		}
		if (current != null && f.status() != null) {
			if (!STATUSES.contains(f.status())) {
				throw new PartnerException("판매 상태를 선택해 주십시오.");
			}
			c.status = f.status();
		}

		// 컬러·사이즈
		c.colors = list(f.colors());
		c.sizes = list(f.sizes());
		if (c.colors.isEmpty() || c.colors.size() > 20) {
			throw new PartnerException("컬러는 1~20개로 입력해 주십시오.");
		}
		if (c.sizes.isEmpty() || c.sizes.size() > 30) {
			throw new PartnerException("사이즈는 1~30개로 입력해 주십시오.");
		}
		Set<String> stdColors = mapper.findStdColors().stream().map(x -> x.getColorCode()).collect(Collectors.toSet());
		Set<String> names = new HashSet<>();
		Set<Integer> nos = new HashSet<>();
		List<PartnerProductForm.Color> colors = new ArrayList<>();
		for (PartnerProductForm.Color col : c.colors) {
			String name = text(col.name(), 50, "컬러 이름", true);
			if (!names.add(name.toLowerCase(Locale.ROOT))) {
				throw new PartnerException("같은 컬러 이름이 두 번 있습니다: " + name);
			}
			if (!stdColors.contains(col.colorCode())) {
				throw new PartnerException(name + " 컬러의 표준 색상을 선택해 주십시오.");
			}
			if (col.colorNo() != null && (current == null || !nos.add(col.colorNo()))) {
				throw new PartnerException("컬러 정보가 올바르지 않습니다.");
			}
			colors.add(new PartnerProductForm.Color(col.colorNo(), name, col.colorCode()));
		}
		c.colors = colors;
		names.clear();
		nos.clear();
		List<PartnerProductForm.Size> sizes = new ArrayList<>();
		for (PartnerProductForm.Size z : c.sizes) {
			String label = text(z.label(), 20, "사이즈", true);
			if (!names.add(label.toLowerCase(Locale.ROOT))) {
				throw new PartnerException("같은 사이즈가 두 번 있습니다: " + label);
			}
			if (z.sizeNo() != null && (current == null || !nos.add(z.sizeNo()))) {
				throw new PartnerException("사이즈 정보가 올바르지 않습니다.");
			}
			sizes.add(new PartnerProductForm.Size(z.sizeNo(), label));
		}
		c.sizes = sizes;

		// 옵션
		Map<Integer, OptionRow> oldByNo = oldOptions == null ? Map.of() : oldOptions.stream().collect(Collectors.toMap(OptionRow::optionNo, o -> o));
		List<PartnerProductForm.Option> options = new ArrayList<>();
		Set<String> combos = new HashSet<>();
		Set<Integer> seenOptions = new HashSet<>();
		boolean stockChanged = false;
		for (PartnerProductForm.Option o : list(f.options())) {
			if (o.color() == null || o.size() == null || o.color() < 0 || o.color() >= c.colors.size() || o.size() < 0 || o.size() >= c.sizes.size()) {
				throw new PartnerException("옵션의 컬러·사이즈가 올바르지 않습니다.");
			}
			String label = c.colors.get(o.color()).name() + " / " + c.sizes.get(o.size()).label();
			if (!combos.add(o.color() + "x" + o.size())) {
				throw new PartnerException("같은 옵션이 두 번 있습니다: " + label);
			}
			long extra = o.extraPrice() == null ? 0 : o.extraPrice();
			int stock = o.stock() == null ? 0 : o.stock();
			if (extra < 0 || extra > 10_000_000) {
				throw new PartnerException(label + " 추가 금액은 0 ~ 1천만 원으로 입력해 주십시오.");
			}
			if (stock < 0 || stock > 99_999) {
				throw new PartnerException(label + " 재고는 0 ~ 99,999개로 입력해 주십시오.");
			}
			Integer base = null;
			if (o.optionNo() != null) {
				if (!oldByNo.containsKey(o.optionNo()) || !seenOptions.add(o.optionNo())) {
					throw new PartnerException("옵션 정보가 올바르지 않습니다. 페이지를 새로고침해 주십시오.");
				}
				if (o.baseStock() == null) {
					throw new PartnerException("옵션 정보가 올바르지 않습니다. 페이지를 새로고침해 주십시오.");
				}
				base = o.baseStock();
				stockChanged |= stock != base;
			}
			options.add(new PartnerProductForm.Option(o.optionNo(), o.color(), o.size(), extra, stock, base, !Boolean.FALSE.equals(o.active())));
		}
		if (options.isEmpty()) {
			throw new PartnerException("옵션(컬러 × 사이즈)을 하나 이상 등록해 주십시오.");
		}
		if (!seenOptions.equals(oldByNo.keySet())) {
			throw new PartnerException("등록된 옵션은 삭제할 수 없습니다. 판매 중지로 변경해 주십시오.");
		}
		c.options = options;
		c.stockReason = text(f.stockReason(), 200, "재고 조정 사유", false);
		if (stockChanged && c.stockReason == null) {
			throw new PartnerException("재고 변경 시 조정 사유를 입력해 주십시오. (예: 실사 결과 2개 부족)");
		}

		// 이미지
		Predicate<String> imageOk = u -> u != null && (store.exists(u) || oldImages.contains(u));
		c.images = list(f.images());
		if (c.images.isEmpty() || c.images.size() > MAX_IMAGES) {
			throw new PartnerException("갤러리 이미지는 1~" + MAX_IMAGES + "장 등록해 주십시오. 첫 장이 대표 이미지입니다.");
		}
		Set<String> urls = new HashSet<>();
		for (PartnerProductForm.Image im : c.images) {
			if (!imageOk.test(im.url()) || !urls.add(im.url())) {
				throw new PartnerException("이미지를 다시 등록해 주십시오.");
			}
			if (im.color() != null && (im.color() < 0 || im.color() >= c.colors.size())) {
				throw new PartnerException("이미지의 컬러가 올바르지 않습니다.");
			}
		}
		String list = f.listImageUrl() == null || f.listImageUrl().isBlank() ? null : f.listImageUrl();
		if (list != null && !store.exists(list) && !list.equals(oldListImage)) {
			throw new PartnerException("목록 이미지를 다시 등록해 주십시오.");
		}
		c.listImageUrl = list;
		c.labels = list(f.labels());
		if (c.labels.size() > MAX_LABELS) {
			throw new PartnerException("라벨 사진은 " + MAX_LABELS + "장까지 올릴 수 있습니다.");
		}
		if (new HashSet<>(c.labels).size() != c.labels.size() || !c.labels.stream().allMatch(u -> store.exists(u) || oldLabels.contains(u))) {
			throw new PartnerException("라벨 사진을 다시 등록해 주십시오.");
		}

		// 상세 본문: 허용한 태그만, 이미지는 올린 것·원래 본문에 있던 것·예시 사진만
		c.detailHtml = DetailHtml.clean(f.detailHtml(), u -> store.exists(u) || oldDetailSrcs.contains(u) || u.startsWith(DEMO_PHOTO));
		if (!DetailHtml.hasContent(c.detailHtml)) {
			throw new PartnerException("상세 설명을 입력해 주십시오.");
		}
		if (c.detailHtml.length() > 100_000) {
			throw new PartnerException("상세 설명이 너무 깁니다.");
		}

		// 소재
		Set<String> stdMaterials = mapper.findStdMaterials().stream().map(x -> x.getMaterialCode()).collect(Collectors.toSet());
		List<PartnerProductForm.Material> materials = new ArrayList<>();
		Set<String> mkeys = new HashSet<>();
		for (PartnerProductForm.Material m : list(f.materials())) {
			if (m.materialCode() == null || m.materialCode().isBlank()) {
				continue;
			}
			if (!PARTS.containsKey(m.part()) || !stdMaterials.contains(m.materialCode())) {
				throw new PartnerException("소재의 부위·소재를 선택해 주십시오.");
			}
			if (!mkeys.add(m.part() + ":" + m.materialCode())) {
				throw new PartnerException(PARTS.get(m.part()) + "에 같은 소재가 두 번 있습니다.");
			}
			if (m.ratio() != null && (m.ratio().signum() <= 0 || m.ratio().compareTo(BigDecimal.valueOf(100)) > 0 || m.ratio().scale() > 2)) {
				throw new PartnerException("혼용률은 0보다 크고 100 이하(소수 둘째 자리까지)로 입력해 주십시오.");
			}
			materials.add(m);
		}
		if (materials.size() > 20) {
			throw new PartnerException("소재는 20줄까지 입력할 수 있습니다.");
		}
		for (String part : PARTS.keySet()) {
			List<PartnerProductForm.Material> ps = materials.stream().filter(m -> m.part().equals(part)).toList();
			long withRatio = ps.stream().filter(m -> m.ratio() != null).count();
			if (withRatio > 0) {
				BigDecimal sum = ps.stream().map(PartnerProductForm.Material::ratio).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
				if (withRatio != ps.size() || sum.compareTo(BigDecimal.valueOf(100)) != 0) {
					throw new PartnerException(PARTS.get(part) + " 혼용률 합계가 100%가 되게 입력해 주십시오. (지금 " + sum.stripTrailingZeros().toPlainString() + "%)");
				}
			}
		}
		c.materials = materials;

		// 세탁 기호: 분류마다 하나
		Map<String, String> careOf = new HashMap<>();
		mapper.findStdCares().forEach(x -> careOf.put(x.getCareCode(), x.getCareGroupType()));
		c.cares = new LinkedHashMap<>();
		if (f.cares() != null) {
			for (Map.Entry<String, String> e : f.cares().entrySet()) {
				if (e.getValue() == null || e.getValue().isBlank()) {
					continue;
				}
				if (!CARE_GROUPS.containsKey(e.getKey()) || !e.getKey().equals(careOf.get(e.getValue()))) {
					throw new PartnerException("세탁 기호를 다시 선택해 주십시오.");
				}
				c.cares.put(e.getKey(), e.getValue());
			}
		}

		// 실측: 카테고리 실측 항목만
		Set<String> items = category.measureItems().stream().map(Code::code).collect(Collectors.toSet());
		List<PartnerProductForm.Measure> measures = new ArrayList<>();
		Set<String> keys = new HashSet<>();
		for (PartnerProductForm.Measure m : list(f.measures())) {
			if (m.value() == null) {
				continue;
			}
			if (m.size() == null || m.size() < 0 || m.size() >= c.sizes.size() || !items.contains(m.item()) || !keys.add(m.size() + ":" + m.item())) {
				throw new PartnerException("실측 항목이 이 카테고리와 맞지 않습니다. 카테고리를 변경한 경우 실측값을 다시 입력해 주십시오.");
			}
			if (m.value().signum() <= 0 || m.value().compareTo(new BigDecimal("999.9")) > 0 || m.value().stripTrailingZeros().scale() > 1) {
				throw new PartnerException("실측값은 0보다 크고 999.9 이하(소수 첫째 자리까지, cm)로 입력해 주십시오.");
			}
			measures.add(m);
		}
		c.measures = measures;
		c.notice = notice(f.notice());
		return c;
	}

	/** 상품 정보 고시: 유형마다 필수 칸 (DB CHECK와 같은 규칙) */
	private static ProductNotice notice(PartnerProductForm.Notice n) {
		if (n == null || !NOTICE_TYPES.containsKey(n.noticeType())) {
			throw new PartnerException("상품정보제공 고시 유형을 선택해 주십시오.");
		}
		String type = n.noticeType();
		ProductNotice x = new ProductNotice();
		x.setNoticeType(type);
		x.setItemKind(text(n.itemKind(), 100, "고시 종류", Set.of("BAG", "FASHION_ACC").contains(type)));
		x.setMaterialText(text(n.materialText(), 500, "고시 소재", true));
		x.setColorText(text(n.colorText(), 200, "고시 색상", Set.of("CLOTHING", "SHOES", "BAG").contains(type)));
		x.setSizeText(text(n.sizeText(), 500, "고시 치수", true));
		boolean jewelry = "JEWELRY_WATCH".equals(type);
		x.setWeightText(text(n.weightText(), 100, "고시 중량", jewelry));
		x.setManufacturerName(text(n.manufacturerName(), 100, "제조자", true));
		x.setImporterName(text(n.importerName(), 100, "수입자", false));
		x.setMadeIn(text(n.madeIn(), 100, "제조국", true));
		x.setCareText(text(n.careText(), 1000, "취급 시 주의사항", true));
		x.setManufacturedYm(text(n.manufacturedYm(), 50, "제조연월", "CLOTHING".equals(type)));
		x.setSpecText(text(n.specText(), 500, "주요 사양", jewelry));
		x.setIsWarrantyCard(jewelry ? (Boolean.TRUE.equals(n.warrantyCard()) ? "Y" : "N") : null);
		x.setQualityWarranty(text(n.qualityWarranty(), 500, "품질보증기준", true));
		x.setAsManagerName(text(n.asManagerName(), 100, "A/S 책임자", true));
		x.setAsPhone(text(n.asPhone(), 30, "A/S 전화번호", true));
		return x;
	}

	private static <T> List<T> list(List<T> l) {
		return l == null ? List.of() : l.stream().filter(Objects::nonNull).toList();
	}

	static String text(String s, int max, String label, boolean required) {
		String v = s == null ? null : s.strip();
		if (v == null || v.isEmpty()) {
			if (required) {
				throw new PartnerException(label + "을(를) 입력해 주십시오.");
			}
			return null;
		}
		if (v.length() > max) {
			throw new PartnerException(label + "은(는) " + max + "자까지 입력할 수 있습니다.");
		}
		return v;
	}

	// ===== 저장 도우미 =====

	private static void fill(Product p, Checked c) {
		p.setCategoryCode(c.categoryCode);
		p.setProductName(c.productName);
		p.setStyleNo(c.styleNo);
		p.setGender(c.gender);
		p.setListPrice(c.listPrice);
		p.setSalePrice(c.salePrice);
		p.setIsExclusive(c.exclusive ? "Y" : "N");
		p.setListImageUrl(c.listImageUrl);
	}

	private void writeChildren(String code, Checked c, List<Integer> colorNos, List<Integer> sizeNos, String actor) {
		for (int i = 0; i < c.images.size(); i++) {
			PartnerProductForm.Image im = c.images.get(i);
			ProductImage x = new ProductImage();
			x.setProductCode(code);
			x.setImageNo(i + 1);
			x.setColorNo(im.color() == null ? null : colorNos.get(im.color()));
			x.setImageType(i == 0 ? "MAIN" : "SUB");
			x.setImageUrl(im.url());
			x.setSortOrder(i + 1);
			x.setCreatedBy(actor);
			x.setUpdatedBy(actor);
			mapper.insertImage(x);
		}
		for (int i = 0; i < c.labels.size(); i++) {
			ProductLabelImage x = new ProductLabelImage();
			x.setProductCode(code);
			x.setImageNo(i + 1);
			x.setImageUrl(c.labels.get(i));
			x.setSortOrder(i + 1);
			x.setCreatedBy(actor);
			x.setUpdatedBy(actor);
			mapper.insertLabel(x);
		}
		Map<String, Integer> order = new HashMap<>();
		for (PartnerProductForm.Material m : c.materials) {
			ProductMaterial x = new ProductMaterial();
			x.setProductCode(code);
			x.setPartType(m.part());
			x.setMaterialCode(m.materialCode());
			x.setRatio(m.ratio());
			x.setSortOrder(order.merge(m.part(), 1, Integer::sum));
			x.setCreatedBy(actor);
			x.setUpdatedBy(actor);
			mapper.insertMaterial(x);
		}
		for (Map.Entry<String, String> e : c.cares.entrySet()) {
			ProductCare x = new ProductCare();
			x.setProductCode(code);
			x.setCareGroupType(e.getKey());
			x.setCareCode(e.getValue());
			x.setCreatedBy(actor);
			x.setUpdatedBy(actor);
			mapper.insertCare(x);
		}
		for (PartnerProductForm.Measure m : c.measures) {
			mapper.insertMeasure(code, sizeNos.get(m.size()), m.item(), m.value(), actor);
		}
		c.notice.setProductCode(code);
		c.notice.setCreatedBy(actor);
		c.notice.setUpdatedBy(actor);
		mapper.insertNotice(c.notice);
	}

	private static ProductColor color(String code, int no, PartnerProductForm.Color col, int sort, String actor) {
		ProductColor x = new ProductColor();
		x.setProductCode(code);
		x.setColorNo(no);
		x.setBrandColorName(col.name());
		x.setColorCode(col.colorCode());
		x.setSortOrder(sort + 1);
		x.setCreatedBy(actor);
		x.setUpdatedBy(actor);
		return x;
	}

	private static ProductSize size(String code, int no, String label, int sort, String actor) {
		ProductSize x = new ProductSize();
		x.setProductCode(code);
		x.setSizeNo(no);
		x.setSizeLabel(label);
		x.setSortOrder(sort + 1);
		x.setCreatedBy(actor);
		x.setUpdatedBy(actor);
		return x;
	}

	private void insertOption(String code, int optionNo, int colorNo, int sizeNo, PartnerProductForm.Option o, String actor, String reason) {
		ProductOption x = new ProductOption();
		x.setProductCode(code);
		x.setOptionNo(optionNo);
		x.setColorNo(colorNo);
		x.setSizeNo(sizeNo);
		x.setExtraPrice(o.extraPrice());
		x.setStatus(o.active() ? "ACTIVE" : "PAUSED");
		x.setCreatedBy(actor);
		x.setUpdatedBy(actor);
		mapper.insertOption(x);
		mapper.insertStock(code, optionNo, o.stock(), actor);
		if (o.stock() > 0) {
			stockHistory(code, optionNo, "INBOUND", o.stock(), reason, actor);
		}
	}

	private void stockHistory(String code, int optionNo, String type, int qty, String reason, String actor) {
		ProductStockHistory h = new ProductStockHistory();
		h.setProductCode(code);
		h.setOptionNo(optionNo);
		h.setHistoryNo(stockMapper.nextHistoryNo(code, optionNo));
		h.setChangeType(type);
		h.setChangeQty(qty);
		h.setAfterStockQty(stockMapper.findStock(code, optionNo));
		h.setActorType("BRAND");
		h.setReason(reason);
		h.setCreatedBy(actor);
		h.setUpdatedBy(actor);
		stockMapper.insertHistory(h);
	}

	private void inspect(String code, String action, String actorType, String reason, String actor) {
		ProductInspectHistory h = new ProductInspectHistory();
		h.setProductCode(code);
		h.setHistoryNo(mapper.nextInspectNo(code));
		h.setActionType(action);
		h.setActorType(actorType);
		h.setReason(reason);
		h.setCreatedBy(actor);
		h.setUpdatedBy(actor);
		mapper.insertInspect(h);
	}

	private static Product owned(PartnerUser user, Product p) {
		if (p == null || !user.brandIds().contains(p.getBrandId())) {
			throw new PartnerException.NotFound();
		}
		return p;
	}

	private static boolean styleConflict(DuplicateKeyException e) {
		return String.valueOf(e.getMessage()).contains("uk_product_brand_style");
	}

	/** 본문 속 이미지 주소 */
	private static Set<String> srcs(String html) {
		Set<String> out = new LinkedHashSet<>();
		if (html == null) {
			return out;
		}
		Matcher m = IMG.matcher(html);
		while (m.find()) {
			Matcher s = IMG_SRC.matcher(m.group());
			if (s.find()) {
				out.add(HtmlUtils.htmlUnescape(s.group(1)));
			}
		}
		return out;
	}

	private static void afterCommit(Runnable r) {
		if (TransactionSynchronizationManager.isSynchronizationActive()) {
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void afterCommit() {
					r.run();
				}
			});
		} else {
			r.run();
		}
	}

	private static Map<String, String> linked(String... kv) {
		Map<String, String> m = new LinkedHashMap<>();
		for (int i = 0; i < kv.length; i += 2) {
			m.put(kv[i], kv[i + 1]);
		}
		return m;
	}

}
