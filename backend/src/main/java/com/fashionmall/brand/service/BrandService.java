package com.fashionmall.brand.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.fashionmall.brand.domain.Brand;
import com.fashionmall.brand.domain.BrandShippingPolicy;
import com.fashionmall.brand.domain.Seller;
import com.fashionmall.brand.mapper.BrandMapper;
import com.fashionmall.common.photo.DemoPhotos;
import com.fashionmall.product.dto.CategoryCount;
import com.fashionmall.product.dto.ProductCard;
import com.fashionmall.product.dto.ProductListPage;
import com.fashionmall.product.dto.ProductSearch;
import com.fashionmall.product.service.ProductService;

/**
 * 브랜드 목록·브랜드관.
 * <ul>
 * <li>운영 중(ACTIVE)인 브랜드만 (일시 중지·퇴점은 목록에서 빠지고 브랜드관은 없음)</li>
 * <li>상품 수·미리 보기·브랜드관 상품은 상품 목록과 같은 노출 조건</li>
 * <li>배너는 브랜드관 배너 이미지가 있는 브랜드만 (기초 데이터 주소는 가짜라 예시 사진으로)</li>
 * </ul>
 */
@Service
public class BrandService {

	public static final Map<String, String> TYPE_NAMES = Map.of("DESIGNER", "디자이너", "IMPORT", "수입", "OWN", "자체");
	static final int PREVIEW = 4;

	private final BrandMapper brandMapper;
	private final ProductService productService;
	private final DemoPhotos photos;

	public BrandService(BrandMapper brandMapper, ProductService productService, DemoPhotos photos) {
		this.brandMapper = brandMapper;
		this.productService = productService;
		this.photos = photos;
	}

	/** 브랜드 목록 (type: DESIGNER/IMPORT/OWN, 그 밖의 값이면 전체) */
	public BrandList list(String type, String memberId) {
		String t = type != null && TYPE_NAMES.containsKey(type) ? type : null;
		Set<String> liked = likedIds(memberId);
		List<BrandRow> rows = new ArrayList<>();
		for (Brand b : brandMapper.findActiveBrands(t)) {
			ProductSearch c = brandCond(b.getBrandId());
			c.setSize(PREVIEW);
			rows.add(new BrandRow(info(b, liked), productService.count(c), productService.cards(c, null)));
		}
		return new BrandList(t, brandMapper.findActiveBrands(null).size(), rows);
	}

	/** 브랜드관 (cond의 category·sort·page는 주소에서). 운영 중이 아니면 빈 값 */
	public Optional<BrandPage> page(String brandId, ProductSearch cond, String memberId) {
		Brand b = brandId == null ? null : brandMapper.findBrand(brandId);
		if (b == null || !"ACTIVE".equals(b.getStatus())) {
			return Optional.empty();
		}
		List<CategoryCount> categories = productService.categoryCounts(brandCond(brandId));
		int total = categories.stream().mapToInt(CategoryCount::productCount).sum();
		if (cond.getCategory() != null && categories.stream().noneMatch(x -> x.categoryCode().equals(cond.getCategory()))) {
			cond.setCategory(null); // 이 브랜드에 상품이 없는 카테고리는 전체로
		}
		cond.setBrand(brandId);
		cond.setQ(null);
		ProductListPage products = productService.list(cond, memberId);

		String banner = null;
		if (b.getBannerImageUrl() != null) { // 배너가 있는 브랜드마다 다른 예시 사진
			List<String> withBanner = brandMapper.findActiveBrands(null).stream().filter(x -> x.getBannerImageUrl() != null)
					.map(Brand::getBrandId).toList();
			banner = photos.hero(withBanner.indexOf(brandId), 1920, 480);
		}
		BrandShippingPolicy policy = brandMapper.findShippingPolicy(brandId);
		Seller seller = brandMapper.findSeller(b.getSellerId());
		return Optional.of(new BrandPage(info(b, likedIds(memberId)), banner, total, categories, products,
				policy == null ? null : new Shipping(policy.getBaseShippingFee(), policy.getFreeShippingMinAmount(),
						policy.getJejuExtraFee(), policy.getRemoteExtraFee()),
				seller == null ? null : seller.getSellerName()));
	}

	private static ProductSearch brandCond(String brandId) {
		ProductSearch c = new ProductSearch();
		c.setBrand(brandId);
		return c;
	}

	private Set<String> likedIds(String memberId) {
		return memberId == null ? Set.of() : Set.copyOf(brandMapper.findLikedBrandIds(memberId));
	}

	private static Info info(Brand b, Set<String> liked) {
		return new Info(b.getBrandId(), b.getBrandNameEn(), b.getBrandNameKo(), b.getBrandType(), TYPE_NAMES.get(b.getBrandType()),
				b.getDescription(), logo(b.getLogoUrl()), initials(b.getBrandNameEn()), b.getLikeCount(), liked.contains(b.getBrandId()));
	}

	/** 로고는 이 사이트에 있는 이미지만 (다른 주소나 비어 있으면 null: 화면은 글자 로고로) */
	static String logo(String url) {
		return url != null && url.startsWith("/") && !url.startsWith("//") ? url : null;
	}

	/** 로고가 없을 때 쓰는 글자: 영문명 낱말 첫 글자 2개 (ATELIER NOON → AN) */
	static String initials(String nameEn) {
		StringBuilder sb = new StringBuilder();
		for (String w : nameEn.trim().split("\\s+")) {
			if (!w.isEmpty() && sb.length() < 2) {
				sb.append(Character.toUpperCase(w.charAt(0)));
			}
		}
		return sb.length() == 1 && nameEn.trim().length() > 1 ? nameEn.trim().substring(0, 2).toUpperCase() : sb.toString();
	}

	/** 브랜드 정보 (화면에 보내는 칸만) */
	public record Info(String brandId, String brandNameEn, String brandNameKo, String brandType, String typeName,
			String description, String logoUrl, String initials, int likeCount, boolean liked) {
	}

	public record BrandRow(Info brand, int productCount, List<ProductCard> preview) {
	}

	/** @param total 운영 중인 전체 브랜드 수 (유형을 골라도 전체 칩에 씀) */
	public record BrandList(String type, int total, List<BrandRow> brands) {
	}

	public record Shipping(Long baseShippingFee, Long freeShippingMinAmount, Long jejuExtraFee, Long remoteExtraFee) {
	}

	/** @param productTotal 이 브랜드의 보이는 상품 수 (카테고리를 골라도 "전체 N") */
	public record BrandPage(Info brand, String bannerUrl, int productTotal, List<CategoryCount> categories,
			ProductListPage products, Shipping shipping, String sellerName) {
	}

}
