package com.fashionmall.common.web;

import org.springframework.boot.jackson.JacksonMixin;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fashionmall.brand.domain.Brand;
import com.fashionmall.brand.domain.BrandShippingPolicy;
import com.fashionmall.brand.domain.Seller;
import com.fashionmall.community.domain.ProductReview;
import com.fashionmall.community.domain.ProductReviewReply;
import com.fashionmall.member.domain.MemberBody;
import com.fashionmall.member.domain.Style;
import com.fashionmall.member.domain.Terms;
import com.fashionmall.product.domain.Product;
import com.fashionmall.product.domain.ProductCategory;
import com.fashionmall.product.domain.ProductColor;
import com.fashionmall.product.domain.ProductMeasureItem;
import com.fashionmall.product.domain.ProductSize;
import com.fashionmall.product.domain.ProductStat;
import com.fashionmall.product.domain.ProductStdColor;
import com.fashionmall.product.domain.ProductStdMaterial;

/**
 * 도메인 클래스를 JSON으로 보낼 때 빼는 칸. 도메인 클래스는 dbml에서 다시 만들어지므로 클래스에 직접 붙이지 않고 여기(믹스인)에 둔다.
 * JSP와 달리 JSON은 화면에 안 그린 칸도 브라우저에서 다 보이기 때문.
 */
public final class JsonMixins {

	private JsonMixins() {
	}

	/** 등록자·수정자: 브랜드 관리자·운영자 로그인 아이디(B:…, A:…)라 고객 화면에 보내지 않음 */
	@JacksonMixin({ Product.class, ProductStat.class, ProductCategory.class, ProductColor.class, ProductSize.class,
			ProductMeasureItem.class, ProductStdColor.class, ProductStdMaterial.class, Brand.class, Seller.class,
			BrandShippingPolicy.class, ProductReviewReply.class, MemberBody.class, Terms.class, Style.class })
	@JsonIgnoreProperties({ "createdBy", "updatedBy" })
	abstract static class HideAudit {
	}

	/** 리뷰: 작성 회원 아이디·주문 번호는 보내지 않음(화면에는 가린 작성자만), 숨김 관련 칸도 */
	@JacksonMixin(ProductReview.class)
	@JsonIgnoreProperties({ "memberId", "orderNo", "itemNo", "createdBy", "updatedBy", "status", "hideReason",
			"hiddenAt", "deletedAt" })
	abstract static class HideReviewer {
	}
}
