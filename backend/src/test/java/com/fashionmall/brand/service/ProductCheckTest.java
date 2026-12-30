package com.fashionmall.brand.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.fashionmall.brand.dto.InspectCheck;
import com.fashionmall.brand.dto.PartnerProductForm;
import com.fashionmall.brand.dto.PartnerProductForm.Color;
import com.fashionmall.brand.dto.PartnerProductForm.Image;
import com.fashionmall.brand.dto.PartnerProductForm.Material;
import com.fashionmall.brand.dto.PartnerProductForm.Measure;
import com.fashionmall.brand.dto.PartnerProductForm.Notice;
import com.fashionmall.brand.dto.PartnerProductForm.Option;
import com.fashionmall.brand.dto.PartnerProductForm.Size;
import com.fashionmall.brand.dto.PartnerProductView.CategoryRef;
import com.fashionmall.brand.dto.PartnerProductView.Code;

/** 검수 리포트의 규칙 (DB 없음) */
class ProductCheckTest {

	private static final List<CategoryRef> CATEGORIES = List.of(
			new CategoryRef("COAT", "의류 > 아우터 > 코트", "CLOTHING", "CLOTHING", List.of(new Code("CHEST", "가슴 단면", null))),
			new CategoryRef("TRENCH", "의류 > 아우터 > 트렌치코트", "CLOTHING", "CLOTHING", List.of()),
			new CategoryRef("KNIT", "의류 > 상의 > 니트", "CLOTHING", "CLOTHING", List.of()),
			new CategoryRef("SWEAT", "의류 > 상의 > 맨투맨", "CLOTHING", "CLOTHING", List.of()),
			new CategoryRef("SHIRT", "의류 > 상의 > 셔츠", "CLOTHING", "CLOTHING", List.of()),
			new CategoryRef("DRESS", "의류 > 원피스 > 미디 원피스", "CLOTHING", "CLOTHING", List.of()),
			new CategoryRef("TOTE", "가방 > 토트백 > 레더 토트백", "BAG", "BAG", List.of()));
	private static final Map<String, String> NAMES = Map.of("MATERIAL:WOOL", "울", "MATERIAL:CASHMERE", "캐시미어", "MATERIAL:POLYESTER", "폴리에스터", "MATERIAL:COTTON", "면",
			"MATERIAL:COW_LEATHER", "소가죽");
	private static final String DETAIL = "<p>어깨선이 자연스럽게 떨어지는 코트입니다. 안에 두꺼운 니트를 입어도 편안합니다.</p>";

	/** 고칠 값만 바꿔 가며 쓰는, 확인할 점이 없는 코트 */
	private static final class Sample {
		String category = "COAT", name = "벨티드 더블 코트", detail = DETAIL, material = "겉감: 울 70%, 캐시미어 30%", color = "카멜, 차콜", maker = "아뜰리에", madeIn = "대한민국", ym = "2026년 10월",
				care = "드라이클리닝 전용";
		long list = 400000, sale = 320000;
		int stock = 5;
		List<Image> images = List.of(new Image("a", null), new Image("b", null));
		List<String> labels = List.of("l");
		List<Material> materials = List.of(new Material("OUTER", "WOOL", new BigDecimal("70.00")), new Material("OUTER", "CASHMERE", new BigDecimal("30.00")));
		List<Measure> measures = List.of(new Measure(0, "CHEST", new BigDecimal("52")), new Measure(1, "CHEST", new BigDecimal("55")));
		Map<String, String> cares = Map.of("WASH", "WASH_NO");

		List<InspectCheck> check() {
			PartnerProductForm f = new PartnerProductForm("b", category, name, null, "WOMEN", list, sale, null, false, "ACTIVE", images, null, detail,
					List.of(new Color(1, "카멜", "BROWN"), new Color(2, "차콜", "GRAY")), List.of(new Size(1, "S"), new Size(2, "M")),
					List.of(new Option(1, 0, 0, 0L, stock, stock, true)), materials, cares, measures,
					new Notice("CLOTHING", null, material, color, "S, M (상세 사이즈 표 참고)", null, maker, null, madeIn, care, ym, null, null, "기준", "담당", "02"), null, labels);
			return ProductCheck.of(f, CATEGORIES, NAMES, YearMonth.of(2026, 12));
		}

		List<String> areas() {
			return check().stream().filter(InspectCheck::warn).map(InspectCheck::area).toList();
		}
	}

	@Test
	void 잘_적은_상품은_걸리지_않음() {
		assertThat(new Sample().check()).isEmpty();
	}

	@Test
	void 연습용_예시로_올린_상품() {
		Sample s = new Sample();
		s.name = "연습용 예시 상품";
		s.detail = "<h3>연습용 예시 제목</h3><p>연습용으로 넣은 설명입니다.</p>";
		s.labels = List.of();
		assertThat(s.areas()).containsExactly("productName", "detail");
		assertThat(s.check()).filteredOn(c -> !c.warn()).extracting(InspectCheck::area).containsExactly("labels");
	}

	@Test
	void 이름의_맨_뒤_품목이_카테고리와_다르면_알림() {
		Sample s = new Sample();
		s.name = "케이블 터틀넥 스웨터";
		assertThat(s.check()).singleElement().satisfies(c -> {
			assertThat(c.area()).isEqualTo("category");
			assertThat(c.detail()).contains("'스웨터'", "'코트'");
		});
		for (String[] ok : new String[][] { { "COAT", "니트 배색 코트" }, { "COAT", "트렌치코트" }, { "TRENCH", "라이트 코트" }, { "SWEAT", "로고 스웨트셔츠" }, { "DRESS", "니트 원피스" }, { "COAT", "르네" }, { "TRENCH", "다운 코트" }, { "SHIRT", "폴로 니트" },
				{ "TOTE", "소프트 레더 토트백" } }) {
			Sample x = new Sample();
			x.category = ok[0];
			x.name = ok[1];
			x.measures = "COAT".equals(ok[0]) ? x.measures : List.of();
			assertThat(x.areas()).as(ok[1]).doesNotContain("category");
		}
	}

	@Test
	void 소재_칸과_고시가_다르면_무엇이_다른지_알림() {
		Sample s = new Sample();
		s.material = "겉감: 양모 60%, 폴리에스터 40%";
		assertThat(s.check()).singleElement().satisfies(c -> assertThat(c.detail()).isEqualTo("고시에 없음: 캐시미어 · 소재 칸에 없음: 폴리에스터 · 비율이 다름: 울 70%"));
		s = new Sample();
		s.material = "상세페이지 참조";
		assertThat(s.check()).singleElement().satisfies(c -> assertThat(c.fix()).isEqualTo("고시의 소재 칸에 실제 값을 입력해 주십시오."));
		s = new Sample();
		s.materials = List.of(new Material("OUTER", "WOOL", null));
		s.material = "울";
		assertThat(s.areas()).containsExactly("materials");
	}

	@Test
	void 숫자가_이상한_것() {
		Sample s = new Sample();
		s.sale = 100000;
		s.stock = 0;
		s.ym = "2027년 3월";
		s.measures = List.of(new Measure(0, "CHEST", new BigDecimal("55")), new Measure(1, "CHEST", new BigDecimal("5.5")));
		assertThat(s.areas()).containsExactly("price", "stock", "measures", "manufacturedYm");
		s = new Sample();
		s.measures = List.of(new Measure(0, "CHEST", new BigDecimal("55")));
		assertThat(s.check()).singleElement().satisfies(c -> assertThat(c.title()).isEqualTo("실측이 1칸 비었습니다"));
	}

	@Test
	void 고시와_설명의_말() {
		Sample s = new Sample();
		s.color = "카멜";
		s.care = "30도 이하 손세탁";
		s.madeIn = "베트남";
		s.detail = DETAIL + "<p>업계 1위 원단, 문의는 010-1234-5678</p>";
		assertThat(s.areas()).containsExactly("cares", "colors", "detail", "detail");
		assertThat(s.check()).filteredOn(c -> !c.warn()).extracting(InspectCheck::area).containsExactly("manufacturer");
	}

	@Test
	void 반려_사유에_네다섯_개는_들어가게_짧게() {
		Sample s = new Sample();
		s.name = "테스트";
		s.material = "울";
		s.images = List.of(new Image("a", null));
		s.cares = Map.of();
		s.measures = List.of();
		assertThat(s.check()).allSatisfy(c -> assertThat(c.fix().length()).isLessThanOrEqualTo(40));
	}
}
