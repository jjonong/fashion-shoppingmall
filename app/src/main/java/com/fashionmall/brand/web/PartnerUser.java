package com.fashionmall.brand.web;

import java.io.Serializable;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.fashionmall.brand.service.OrderHandler;

/**
 * 로그인한 브랜드 관리자 (세션 속성 {@value #SESSION_KEY}, 고객 로그인 {@code loginMember}와 따로).
 * 맡은 브랜드는 로그인할 때 정함: 대표 관리자는 입점사의 모든 브랜드, 담당자는 브랜드 관리자 담당 브랜드에 지정된 브랜드만.
 *
 * @param brands 맡은 브랜드 (영문명 순)
 */
public record PartnerUser(String brandUserId, String name, String roleType, String sellerId, String sellerName, List<PartnerBrand> brands)
		implements Serializable, OrderHandler {

	public static final String SESSION_KEY = "loginPartner";

	/** 맡은 브랜드 하나 */
	public record PartnerBrand(String brandId, String brandNameEn, String brandNameKo) implements Serializable {
	}

	/** 등록자·수정자에 적는 값 (B: 접두사) */
	@Override
	public String actor() {
		return "B:" + brandUserId;
	}

	@Override
	public String actorType() {
		return "BRAND";
	}

	public boolean master() {
		return "MASTER".equals(roleType);
	}

	@Override
	public Set<String> brandIds() {
		Set<String> ids = new LinkedHashSet<>();
		brands.forEach(b -> ids.add(b.brandId()));
		return ids;
	}
}
