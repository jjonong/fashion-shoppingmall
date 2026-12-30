package com.fashionmall.visit;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.common.photo.DemoPhotos;

/**
 * 머문 시간: 화면이 보낸 시간을 날짜별 합계에 더하고, 오래 본 상품·관심은 높지만 판매가 적은 상품을 찾음.
 * 운영자는 모든 브랜드, 브랜드 관리자는 맡은 브랜드만 (평균도 그 범위 안에서).
 */
@Service
public class StayService {

	static final Set<String> PAGE_TYPES = Set.of("MAIN", "LIST", "PRODUCT", "SEARCH", "BRAND", "TASTE", "CART", "ORDER", "MYPAGE", "LOGIN", "ETC");
	/** 한 번 볼 때 최대 30분 (화면도 같은 값에서 멈춤: frontend/src/components/StayMeter.jsx) */
	static final int MAX_SECONDS = 1800;
	/** 이보다 적게 본 상품은 평균이 한두 사람에게 흔들려서 뺌 */
	static final int MIN_VIEWS = 10;
	private static final Set<Integer> DAYS = Set.of(7, 30, 90);
	private static final int TOP = 50;

	private final StayMapper mapper;
	private final DemoPhotos photos;
	private final Clock clock;

	public StayService(StayMapper mapper, DemoPhotos photos, Clock clock) {
		this.mapper = mapper;
		this.photos = photos;
		this.clock = clock;
	}

	/** @param first 이 화면을 열고 처음 보내는 것이면 조회 +1, 탭을 옮겼다 돌아와 이어 본 시간이면 시간만 */
	@Transactional
	public void add(String pageType, String productCode, int seconds, boolean first) {
		if (pageType == null || !PAGE_TYPES.contains(pageType) || seconds < 1) {
			return;
		}
		LocalDate today = LocalDate.now(clock);
		int sec = Math.min(seconds, MAX_SECONDS);
		int views = first ? 1 : 0;
		mapper.addPage(today, pageType, views, sec);
		if ("PRODUCT".equals(pageType) && productCode != null && productCode.matches("\\d{1,20}")) {
			mapper.addProduct(today, productCode, views, sec);
		}
	}

	/** @param brands null이면 모든 브랜드  @param sort VIEWS면 조회 많은 순 (오래 본 상품에서만) */
	@Transactional(readOnly = true)
	public StayView.Products products(Collection<String> brands, String group, int days, String sort) {
		LocalDate to = LocalDate.now(clock);
		LocalDate from = to.minusDays((DAYS.contains(days) ? days : 30) - 1);
		boolean miss = "MISS".equals(group);
		boolean byViews = !miss && "VIEWS".equals(sort);
		List<StayView.Row> all = brands != null && brands.isEmpty() ? List.of() : mapper.products(brands, from, to);
		long views = all.stream().mapToLong(StayView.Row::views).sum();
		long seconds = all.stream().mapToLong(StayView.Row::seconds).sum();
		long orders = all.stream().mapToLong(StayView.Row::orders).sum();
		double avg = views == 0 ? 0 : (double) seconds / views;
		double rate = views == 0 ? 0 : (double) orders / views;

		List<StayView.Item> items = all.stream().filter(r -> r.views() >= MIN_VIEWS)
				// 평균보다 오래 봤는데, 조회에 견준 주문은 평균의 절반 이하인 상품
				.filter(r -> !miss || stay(r) > avg && (double) r.orders() / r.views() <= rate / 2)
				.sorted((miss ? Comparator.comparingLong(StayView.Row::seconds)
						: byViews ? Comparator.comparingLong(StayView.Row::views) : Comparator.comparingDouble(StayService::stay)).reversed()
						.thenComparing(StayView.Row::productCode))
				.limit(TOP).map(r -> new StayView.Item(r, Math.round(stay(r)), photos.product(r.productCode(), 0, 120, 160), miss ? checks(r) : List.of()))
				.toList();
		return new StayView.Products(miss ? "MISS" : "STAY", byViews ? "VIEWS" : "", from, to, MIN_VIEWS, Math.round(avg), Math.round(rate * 1000) / 10.0, items);
	}

	private static double stay(StayView.Row r) {
		return r.views() == 0 ? 0 : (double) r.seconds() / r.views();
	}

	/** 까닭을 짐작하지 않고, 상품 정보에서 비어 있거나 막힌 것만 */
	private static List<String> checks(StayView.Row r) {
		List<String> out = new ArrayList<>();
		if (r.options() == 0 || r.soldOut() == r.options()) {
			out.add("전체 품절");
		} else if (r.soldOut() > 0) {
			out.add("품절 옵션 " + r.soldOut() + "/" + r.options());
		}
		if (r.reviews() == 0) {
			out.add("리뷰 없음");
		}
		if (r.measures() == 0) {
			out.add("실측 없음");
		}
		if (r.images() < 2) {
			out.add("사진 " + r.images() + "장");
		}
		return out;
	}

}
