package com.fashionmall.community.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.fashionmall.order.dto.MyOrderView;

/** 리뷰 쓰기 화면·내 리뷰 */
public final class ReviewWriteView {

	private ReviewWriteView() {
	}

	public record Code(String code, String name) {
	}

	/** 리뷰를 쓸(쓴) 상품 줄 */
	public record Item(String orderNo, int itemNo, String brandNameEn, String productCode, String productName, String option, int quantity,
			long listAmount, long amount, String imageUrl) {
	}

	public record Image(int imageNo, String url) {
	}

	/** 고칠 때 지금 값 */
	public record Current(int rating, String content, String sizeFitType, String widthFitType, boolean bodyPublic, List<Image> images) {
	}

	/**
	 * 쓰기 화면. 사이즈 평가는 의류·신발, 발볼 평가는 신발만 묻는다.
	 *
	 * @param body 회원 체형 한 줄(없으면 null), bodyPublic 체형 공개 기본값(회원 체형의 리뷰 공개 기본 여부)
	 */
	public record Form(MyOrderView.Summary summary, Item item, LocalDate deadline, List<Code> sizeFits, List<Code> widthFits, String body,
			boolean bodyPublic, int maxImages, int minContent, int maxContent, int textPoint, int photoPoint, Current current) {
	}

	/** 내가 쓴 리뷰 한 개 */
	public record Written(Item item, int rating, String content, String sizeFitLabel, String widthFitLabel, String body, boolean bodyPublic,
			List<String> imageUrls, int helpfulCount, String status, String statusText, String hideReason, LocalDateTime createdAt,
			boolean edited) {
	}

	/** 쓸 수 있는 리뷰 한 줄 */
	public record Writable(Item item, LocalDate deadline) {
	}

	public record Mine(MyOrderView.Summary summary, List<Writable> writable, List<Written> written) {
	}

	/** 저장 결과 → 상품 상세로 */
	public record Saved(String orderNo, int itemNo, String productCode, int earnedPoint, int issuedCoupons) {
	}
}
