package com.fashionmall.common.desk;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.common.photo.DemoPhotos;

/** 대시보드 그림: 운영자는 모든 브랜드, 브랜드 관리자는 맡은(고른) 브랜드만 */
@Service
public class DeskChartService {

	/** 요일마다 같은 횟수가 되게 4주, 오늘은 아직 끝나지 않아 어제까지 */
	static final int HOUR_DAYS = 28;
	static final int SOLD_DAYS = 30;
	private static final int LOW_STOCK = 5;
	private static final int TOP = 5;

	private final DeskChartMapper mapper;
	private final DemoPhotos photos;
	private final Clock clock;

	public DeskChartService(DeskChartMapper mapper, DemoPhotos photos, Clock clock) {
		this.mapper = mapper;
		this.photos = photos;
		this.clock = clock;
	}

	/** @param brands null이면 모든 브랜드  @param flows 모든 입점사의 수수료가 드러나므로 쇼핑몰 운영자에게만 */
	@Transactional(readOnly = true)
	public DeskCharts charts(Collection<String> brands, boolean tops, boolean flows, boolean stocks) {
		LocalDate today = LocalDate.now(clock);
		LocalDate sold = today.minusDays(SOLD_DAYS - 1);
		return new DeskCharts(mapper.findHours(brands, today.minusDays(HOUR_DAYS), today),
				!tops ? null : mapper.findTops(brands, sold, TOP).stream().map(r -> new DeskCharts.Top(r, photo(r.productCode()))).toList(),
				!tops ? null : mapper.findCats(brands, sold),
				!flows ? null : mapper.findFlows(sold),
				!stocks ? null : mapper.findStocks(brands, sold, LOW_STOCK, TOP).stream().map(r -> new DeskCharts.Stock(r,
						r.soldQty() == 0 ? null : (int) Math.ceil((double) r.stockQty() * SOLD_DAYS / r.soldQty()), photo(r.productCode()))).toList());
	}

	private String photo(String productCode) {
		return photos.product(productCode, 0, 120, 160);
	}
}
