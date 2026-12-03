package com.fashionmall.product.repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.stereotype.Repository;

import com.fashionmall.common.seed.SeedStore;
import com.fashionmall.product.domain.Product;
import com.fashionmall.product.domain.ProductCare;
import com.fashionmall.product.domain.ProductColor;
import com.fashionmall.product.domain.ProductDetail;
import com.fashionmall.product.domain.ProductImage;
import com.fashionmall.product.domain.ProductMaterial;
import com.fashionmall.product.domain.ProductNotice;
import com.fashionmall.product.domain.ProductOption;
import com.fashionmall.product.domain.ProductOptionStock;
import com.fashionmall.product.domain.ProductSize;
import com.fashionmall.product.domain.ProductSizeMeasure;
import com.fashionmall.product.domain.ProductStat;
import com.fashionmall.product.dto.ProductSearch;

/** 상품 조회: 기초 데이터 구현 (DB 접근 방식을 정하면 같은 인터페이스의 DB 구현으로 바꿈) */
@Repository
public class SeedProductRepository implements ProductRepository {

	private final SeedStore seed;

	public SeedProductRepository(SeedStore seed) {
		this.seed = seed;
	}

	private <T> Stream<T> rows(String table, Class<T> type) {
		return seed.rows(table, type).stream();
	}

	private <T> List<T> ofProduct(String table, Class<T> type, Function<T, String> code, String productCode, Comparator<T> order) {
		return rows(table, type).filter(r -> productCode.equals(code.apply(r))).sorted(order).toList();
	}

	@Override
	public List<Product> findVisible(LocalDateTime now) {
		return rows("product", Product.class).filter(visible(now)).toList();
	}

	/** 노출 조건: inspect_status = 'APPROVED' AND status = 'ACTIVE' AND sale_started_at <= NOW() */
	private static Predicate<Product> visible(LocalDateTime now) {
		return p -> "APPROVED".equals(p.getInspectStatus()) && "ACTIVE".equals(p.getStatus()) && !p.getSaleStartedAt().isAfter(now);
	}

	private Stream<Product> filtered(ProductSearch c, LocalDateTime now) {
		Set<String> colorMatch = c.getColor().isEmpty() ? null : rows("product_color", ProductColor.class)
				.filter(x -> c.getColor().contains(x.getColorCode())).map(ProductColor::getProductCode).collect(Collectors.toSet());
		Set<String> materialMatch = c.getMaterial().isEmpty() ? null : rows("product_material", ProductMaterial.class)
				.filter(x -> c.getMaterial().contains(x.getMaterialCode())).map(ProductMaterial::getProductCode).collect(Collectors.toSet());
		return rows("product", Product.class).filter(visible(now))
				.filter(p -> c.getCategoryCodes().isEmpty() || c.getCategoryCodes().contains(p.getCategoryCode()))
				.filter(p -> c.getGender() == null || c.getGender().isBlank() || c.getGender().equals(p.getGender()) || "UNISEX".equals(p.getGender()))
				.filter(p -> !"Y".equals(c.getExclusive()) || "Y".equals(p.getIsExclusive()))
				.filter(p -> colorMatch == null || colorMatch.contains(p.getProductCode()))
				.filter(p -> materialMatch == null || materialMatch.contains(p.getProductCode()))
				.filter(p -> c.getPrice().isEmpty() || c.getPrice().stream().anyMatch(range -> inRange(p.getSalePrice(), range)));
	}

	/** 가격대 코드 "50000-100000"(최소 이상, 최대 미만), "300000-"(최소 이상) */
	private static boolean inRange(long price, String range) {
		String[] mm = range.split("-", -1);
		try {
			long min = mm[0].isBlank() ? 0 : Long.parseLong(mm[0]);
			long max = mm.length < 2 || mm[1].isBlank() ? Long.MAX_VALUE : Long.parseLong(mm[1]);
			return price >= min && price < max;
		} catch (NumberFormatException e) {
			return true;
		}
	}

	@Override
	public List<Product> search(ProductSearch c, LocalDateTime now) {
		Map<String, ProductStat> stats = rows("product_stat", ProductStat.class).collect(Collectors.toMap(ProductStat::getProductCode, s -> s));
		ProductStat empty = new ProductStat();
		Function<Product, ProductStat> st = p -> stats.getOrDefault(p.getProductCode(), empty);
		Comparator<Product> order = switch (c.getSort() == null ? "new" : c.getSort()) {
			case "popular" -> Comparator.comparing((Product p) -> st.apply(p).getLikeCount()).reversed();
			case "low" -> Comparator.comparing(Product::getSalePrice);
			case "high" -> Comparator.comparing(Product::getSalePrice).reversed();
			case "review" -> Comparator.comparing((Product p) -> st.apply(p).getReviewCount()).reversed()
					.thenComparing(Comparator.comparing((Product p) -> st.apply(p).getRatingSum()).reversed());
			default -> Comparator.comparing(Product::getSaleStartedAt).reversed();
		};
		return filtered(c, now).sorted(order.thenComparing(Comparator.comparing(Product::getProductCode).reversed()))
				.skip(c.getOffset()).limit(c.getSize()).toList();
	}

	@Override
	public int count(ProductSearch c, LocalDateTime now) {
		return (int) filtered(c, now).count();
	}

	@Override
	public Optional<Product> findByCode(String productCode) {
		return rows("product", Product.class).filter(p -> p.getProductCode().equals(productCode)).findFirst();
	}

	@Override
	public ProductStat findStat(String productCode) {
		return rows("product_stat", ProductStat.class).filter(s -> s.getProductCode().equals(productCode)).findFirst().orElseGet(() -> {
			ProductStat s = new ProductStat();
			s.setProductCode(productCode);
			s.setRatingAvg(BigDecimal.ZERO);
			return s;
		});
	}

	@Override
	public List<ProductColor> findColors(String productCode) {
		return ofProduct("product_color", ProductColor.class, ProductColor::getProductCode, productCode, Comparator.comparing(ProductColor::getSortOrder));
	}

	@Override
	public List<ProductSize> findSizes(String productCode) {
		return ofProduct("product_size", ProductSize.class, ProductSize::getProductCode, productCode, Comparator.comparing(ProductSize::getSortOrder));
	}

	@Override
	public List<ProductOption> findOptions(String productCode) {
		return ofProduct("product_option", ProductOption.class, ProductOption::getProductCode, productCode, Comparator.comparing(ProductOption::getOptionNo));
	}

	@Override
	public List<ProductOptionStock> findStocks(String productCode) {
		return ofProduct("product_option_stock", ProductOptionStock.class, ProductOptionStock::getProductCode, productCode, Comparator.comparing(ProductOptionStock::getOptionNo));
	}

	@Override
	public List<ProductImage> findImages(String productCode) {
		return ofProduct("product_image", ProductImage.class, ProductImage::getProductCode, productCode, Comparator.comparing(ProductImage::getSortOrder));
	}

	@Override
	public Optional<ProductDetail> findDetail(String productCode) {
		return rows("product_detail", ProductDetail.class).filter(d -> d.getProductCode().equals(productCode)).findFirst();
	}

	@Override
	public List<ProductSizeMeasure> findSizeMeasures(String productCode) {
		return ofProduct("product_size_measure", ProductSizeMeasure.class, ProductSizeMeasure::getProductCode, productCode, Comparator.comparing(ProductSizeMeasure::getSizeNo));
	}

	@Override
	public List<ProductMaterial> findMaterials(String productCode) {
		return ofProduct("product_material", ProductMaterial.class, ProductMaterial::getProductCode, productCode, Comparator.comparing(ProductMaterial::getSortOrder));
	}

	@Override
	public List<ProductCare> findCares(String productCode) {
		return ofProduct("product_care", ProductCare.class, ProductCare::getProductCode, productCode, Comparator.comparing(ProductCare::getCareGroupType));
	}

	@Override
	public Optional<ProductNotice> findNotice(String productCode) {
		return rows("product_notice", ProductNotice.class).filter(n -> n.getProductCode().equals(productCode)).findFirst();
	}
}
