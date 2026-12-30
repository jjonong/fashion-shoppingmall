package com.fashionmall.brand;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.fashionmall.brand.dto.PartnerProductForm;
import com.fashionmall.brand.dto.PartnerProductView;
import com.fashionmall.brand.service.PartnerException;
import com.fashionmall.brand.service.PartnerLoginService;
import com.fashionmall.brand.service.PartnerProductService;
import com.fashionmall.brand.web.PartnerUser;
import com.fashionmall.common.photo.DemoPhotos;
import com.fashionmall.product.dto.ProductDetailView;
import com.fashionmall.product.service.ProductService;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class PartnerProductServiceTest {

	@Autowired
	PartnerProductService service;
	@Autowired
	PartnerLoginService loginService;
	@Autowired
	ProductService productService;
	@Autowired
	DemoPhotos photos;
	@Autowired
	JdbcTemplate jdbc;

	private PartnerUser login(String id) {
		assertThat(loginService.checkPassword(id, "partner1234!", "127.0.0.1", "JUnit").result()).isEqualTo(PartnerLoginService.Result.PASSWORD_OK);
		return loginService.complete(id, "127.0.0.1", "JUnit").user();
	}

	private String upload(int w, int h) throws Exception {
		BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ImageIO.write(img, "png", out);
		return service.upload(new MockMultipartFile("file", "a.png", "image/png", out.toByteArray()));
	}

	private static PartnerProductForm.Notice coatNotice() {
		return new PartnerProductForm.Notice("CLOTHING", null, "겉감: 울 70%, 캐시미어 30%", "카멜, 차콜", "S, M", null, "아뜰리에 눈", null, "대한민국",
				"드라이클리닝 전용", "2026년 10월", null, null, "소비자분쟁해결기준에 따름", "아뜰리에 눈 고객센터", "02-1234-5678");
	}

	/** 코트 2컬러 × 2사이즈 */
	private PartnerProductForm coat(String image, String detailImage, Long sale, PartnerProductForm.Notice notice,
			List<PartnerProductForm.Material> materials) {
		List<PartnerProductForm.Option> ops = new ArrayList<>();
		for (int c = 0; c < 2; c++) {
			for (int s = 0; s < 2; s++) {
				ops.add(new PartnerProductForm.Option(null, c, s, s == 1 ? 5000L : 0L, c == 0 ? 10 : 0, null, true));
			}
		}
		return new PartnerProductForm("atelier-noon", "COAT", "캐시미어 블렌드 롱 코트", "AN26FW-CT99", "WOMEN", 458000L, sale, null, true, null,
				List.of(new PartnerProductForm.Image(image, null)), null,
				"<h3>롱 코트</h3><p onclick=\"x()\">가볍고 &amp; 따뜻해요<script>alert(1)</script></p><img src=\"" + detailImage
						+ "\" onerror=\"x()\"><img src=\"https://evil.example/a.jpg\"><iframe src=x></iframe>",
				List.of(new PartnerProductForm.Color(null, "카멜", "BROWN"), new PartnerProductForm.Color(null, "차콜", "GRAY")),
				List.of(new PartnerProductForm.Size(null, "S"), new PartnerProductForm.Size(null, "M")), ops, materials,
				Map.of("WASH", "WASH_NO", "DRYCLEAN", "DRYCLEAN_P"),
				List.of(new PartnerProductForm.Measure(0, "TOTAL_LENGTH", new BigDecimal("108")), new PartnerProductForm.Measure(1, "CHEST", new BigDecimal("55.5"))),
				notice, null, null);
	}

	private static List<PartnerProductForm.Material> wool() {
		return List.of(new PartnerProductForm.Material("OUTER", "WOOL", new BigDecimal("70")),
				new PartnerProductForm.Material("OUTER", "CASHMERE", new BigDecimal("30")));
	}

	@Test
	void 기준_데이터는_맡은_브랜드와_말단_카테고리_실측_항목() {
		PartnerProductView.FormRefs refs = service.refs(login("an_admin"));
		assertThat(refs.brands()).extracting(PartnerProductView.BrandRef::brandId).containsExactlyInAnyOrder("atelier-noon", "sora-studio");
		PartnerProductView.CategoryRef coat = refs.categories().stream().filter(c -> c.code().equals("COAT")).findFirst().orElseThrow();
		assertThat(coat.path()).isEqualTo("의류 > 아우터 > 코트");
		assertThat(coat.measureItems()).extracting(PartnerProductView.Code::code).containsExactly("TOTAL_LENGTH", "SHOULDER", "CHEST", "SLEEVE");
		assertThat(refs.categories()).extracting(PartnerProductView.CategoryRef::code).doesNotContain("OUTER", "CLOTHING");
		assertThat(service.refs(login("ss_admin")).brands()).extracting(PartnerProductView.BrandRef::brandId).containsExactly("sora-studio");
	}

	@Test
	void 등록하면_검수_대기_승인하면_고객에게_보임() throws Exception {
		PartnerUser an = login("an_admin");
		String img = upload(800, 1000);
		String det = upload(1100, 3000);
		PartnerProductView.Saved saved = service.create(an, coat(img, det, 389000L, coatNotice(), wool()));
		String code = saved.productCode();
		assertThat(saved.inspectStatus()).isEqualTo("PENDING");
		assertThat(jdbc.queryForObject("SELECT inspect_status FROM product WHERE product_code = ?", String.class, code)).isEqualTo("PENDING");
		assertThat(jdbc.queryForList("SELECT CONCAT(action_type, ':', actor_type, ':', created_by) FROM product_inspect_history WHERE product_code = ?",
				String.class, code)).containsExactly("REQUEST:BRAND:B:an_admin");
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM product_option WHERE product_code = ?", Integer.class, code)).isEqualTo(4);
		assertThat(jdbc.queryForList("SELECT CONCAT(change_type, ':', change_qty, ':', after_stock_qty) FROM product_stock_history WHERE product_code = ?",
				String.class, code)).containsExactly("INBOUND:10:10", "INBOUND:10:10");
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM product_stat WHERE product_code = ?", Integer.class, code)).isEqualTo(1);
		// 상세 본문: 허용한 태그와 올린 이미지만
		String html = jdbc.queryForObject("SELECT detail_html FROM product_detail WHERE product_code = ?", String.class, code);
		assertThat(html).isEqualTo("<h3>롱 코트</h3><p>가볍고 &amp; 따뜻해요</p><img src=\"" + det + "\">");
		// 검수 전에는 고객에게 안 보임
		assertThat(productService.detail(code, false, false, null)).isEmpty();

		service.inspectByAdmin(code, true, null, "A:md_admin");
		assertThat(jdbc.queryForList("SELECT CONCAT(action_type, ':', actor_type, ':', created_by) FROM product_inspect_history WHERE product_code = ?",
				String.class, code)).containsExactly("REQUEST:BRAND:B:an_admin", "APPROVE:ADMIN:A:md_admin");
		ProductDetailView v = productService.detail(code, false, false, null).orElseThrow();
		assertThat(v.getGalleryImages()).containsExactly(img);
		assertThat(v.getDetailHtml()).contains("<img src=\"" + det + "\"").contains("가볍고 &amp; 따뜻해요");
		assertThat(photos.product(code, 0, 600, 800)).isEqualTo(img);
	}

	@Test
	void 등록_검사() throws Exception {
		PartnerUser an = login("an_admin");
		String img = upload(400, 400);
		assertThatThrownBy(() -> service.create(an, coat(img, img, 500000L, coatNotice(), wool())))
				.isInstanceOf(PartnerException.class).hasMessage("판매가는 정가보다 클 수 없습니다.");
		assertThatThrownBy(() -> service.create(an, coat("/api/files/products/202612/" + "0".repeat(32) + ".jpg", img, 389000L, coatNotice(), wool())))
				.isInstanceOf(PartnerException.class).hasMessage("이미지를 다시 등록해 주십시오.");
		assertThatThrownBy(() -> service.create(an, coat(img, img, 389000L, coatNotice(),
				List.of(new PartnerProductForm.Material("OUTER", "WOOL", new BigDecimal("70"))))))
				.isInstanceOf(PartnerException.class).hasMessageContaining("겉감 혼용률 합계가 100%");
		PartnerProductForm.Notice noYm = new PartnerProductForm.Notice("CLOTHING", null, "울", "카멜", "S", null, "눈", null, "대한민국", "드라이",
				null, null, null, "기준", "센터", "02");
		assertThatThrownBy(() -> service.create(an, coat(img, img, 389000L, noYm, wool())))
				.isInstanceOf(PartnerException.class).hasMessage("제조연월을(를) 입력해 주십시오.");
		PartnerProductForm other = coat(img, img, 389000L, coatNotice(), wool());
		PartnerProductForm notMine = new PartnerProductForm("mono-shoes", other.categoryCode(), other.productName(), null, other.gender(),
				other.listPrice(), other.salePrice(), null, false, null, other.images(), null, other.detailHtml(), other.colors(), other.sizes(),
				other.options(), other.materials(), other.cares(), other.measures(), other.notice(), null, null);
		assertThatThrownBy(() -> service.create(an, notMine)).isInstanceOf(PartnerException.class).hasMessage("담당 브랜드만 선택할 수 있습니다.");
	}

	@Test
	void 수정은_컬러_옵션을_지우지_않고_재고는_차이만큼_사유와_함께() {
		PartnerUser an = login("an_admin");
		PartnerProductView.Edit e = service.edit(an, "1000123");
		PartnerProductForm f = e.form();
		assertThat(e.inspectStatus()).isEqualTo("APPROVED");
		assertThat(f.colors()).hasSize(2);
		assertThat(f.images()).isNotEmpty();
		assertThat(f.detailHtml()).contains("https://images.unsplash.com/").doesNotContain("cdn.example.com");

		// 컬러 하나를 빼면 막음
		PartnerProductForm lessColor = with(f, f.colors().subList(0, 1), f.options(), null);
		assertThatThrownBy(() -> service.update(an, "1000123", lessColor)).isInstanceOf(PartnerException.class);

		// 첫 옵션 재고 +3 → 사유가 없으면 막고, 있으면 재고 조정 이력
		List<PartnerProductForm.Option> ops = new ArrayList<>(f.options());
		PartnerProductForm.Option o = ops.get(0);
		ops.set(0, new PartnerProductForm.Option(o.optionNo(), o.color(), o.size(), o.extraPrice(), o.stock() + 3, o.baseStock(), o.active()));
		// 그 사이 주문으로 재고가 1 줄었다고 치면 결과는 (지금 재고 + 3)
		jdbc.update("UPDATE product_option_stock SET stock_qty = stock_qty - 1 WHERE product_code = '1000123' AND option_no = ?", o.optionNo());
		assertThatThrownBy(() -> service.update(an, "1000123", with(f, f.colors(), ops, null)))
				.isInstanceOf(PartnerException.class).hasMessageContaining("조정 사유를 입력");
		PartnerProductView.Saved saved = service.update(an, "1000123", with(f, f.colors(), ops, "실사 결과 3개 더 있음"));
		assertThat(saved.message()).contains("즉시 반영");
		assertThat(jdbc.queryForObject("SELECT stock_qty FROM product_option_stock WHERE product_code = '1000123' AND option_no = ?", Integer.class,
				o.optionNo())).isEqualTo(o.baseStock() - 1 + 3);
		assertThat(jdbc.queryForObject("SELECT CONCAT(change_type, ':', change_qty, ':', reason) FROM product_stock_history"
				+ " WHERE product_code = '1000123' AND option_no = ? ORDER BY history_no DESC LIMIT 1", String.class, o.optionNo()))
				.isEqualTo("ADJUST:3:실사 결과 3개 더 있음");
		// 기초 데이터 이미지(가짜 주소)는 그대로 남음
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM product_image WHERE product_code = '1000123'", Integer.class)).isEqualTo(f.images().size());
		assertThat(jdbc.queryForObject("SELECT updated_by FROM product WHERE product_code = '1000123'", String.class)).isEqualTo("B:an_admin");
	}

	@Test
	void 맡지_않은_브랜드_상품은_없는_것처럼() {
		assertThatThrownBy(() -> service.edit(login("ms_admin"), "1000123")).isInstanceOf(PartnerException.NotFound.class);
		assertThatThrownBy(() -> service.edit(login("ss_admin"), "1000123")).isInstanceOf(PartnerException.NotFound.class);
		assertThat(service.products(login("ss_admin"), null, null, null, 1).products()).extracting(PartnerProductView.Row::productCode)
				.hasSize(12).contains("1000401", "1000402", "1000403").allMatch(c -> c.startsWith("10004")); // 소라 스튜디오 상품만
	}

	@Test
	void 반려하면_고친_뒤_다시_검수_요청_판매_상태_바꾸기() throws Exception {
		PartnerUser an = login("an_admin");
		String img = upload(400, 400);
		String code = service.create(an, coat(img, img, 389000L, coatNotice(), wool())).productCode();
		assertThatThrownBy(() -> service.inspectByAdmin(code, false, " ", "A:md_admin")).isInstanceOf(PartnerException.class);
		service.inspectByAdmin(code, false, "정보 고시 소재 항목 보완 필요", "A:md_admin");
		PartnerProductView.Page rejected = service.products(an, null, "REJECTED_ONCE", null, 1);
		assertThat(rejected.products()).extracting(PartnerProductView.Row::productCode).contains(code);
		assertThat(rejected.products()).extracting(PartnerProductView.Row::productCode).contains("1000403"); // 기초 데이터: 반려 후 승인

		PartnerProductView.Saved again = service.update(an, code, service.edit(an, code).form());
		assertThat(again.inspectStatus()).isEqualTo("PENDING");
		assertThat(jdbc.queryForList("SELECT action_type FROM product_inspect_history WHERE product_code = ? ORDER BY history_no", String.class, code))
				.containsExactly("REQUEST", "REJECT", "REQUEST");

		service.setStatus(an, code, "ENDED");
		assertThat(jdbc.queryForObject("SELECT ended_at IS NOT NULL FROM product WHERE product_code = ?", Boolean.class, code)).isTrue();
		service.setStatus(an, code, "ACTIVE");
		assertThat(jdbc.queryForObject("SELECT ended_at IS NULL FROM product WHERE product_code = ?", Boolean.class, code)).isTrue();
	}

	private static PartnerProductForm with(PartnerProductForm f, List<PartnerProductForm.Color> colors, List<PartnerProductForm.Option> options,
			String reason) {
		return new PartnerProductForm(f.brandId(), f.categoryCode(), f.productName(), f.styleNo(), f.gender(), f.listPrice(), f.salePrice(),
				f.saleStartedAt(), f.exclusive(), f.status(), f.images(), f.listImageUrl(), f.detailHtml(), colors, f.sizes(), options, f.materials(),
				f.cares(), f.measures(), f.notice(), reason, f.labels());
	}

	@Test
	void 라벨_사진은_따로_저장하고_고객에게_보이지_않음() throws Exception {
		PartnerUser an = login("an_admin");
		String img = upload(800, 1000), label = upload(400, 300), label2 = upload(400, 300);
		PartnerProductForm f = coat(img, upload(1100, 3000), 389000L, coatNotice(), wool());
		String code = service.create(an, labels(f, List.of(label, label2))).productCode();
		PartnerProductView.Edit e = service.edit(an, code);
		assertThat(e.form().labels()).containsExactly(label, label2);
		assertThat(e.form().images()).extracting(PartnerProductForm.Image::url).containsExactly(img);
		assertThat(e.checks()).extracting(c -> c.area()).doesNotContain("labels");
		service.inspectByAdmin(code, true, null, "A:admin01");
		assertThat(photos.gallery(code, 1, 400, 400)).isNotEqualTo(label);

		// 고칠 때 순서를 바꾸고 하나를 뺌
		service.update(an, code, labels(service.edit(an, code).form(), List.of(label2)));
		assertThat(service.edit(an, code).form().labels()).containsExactly(label2);

		assertThatThrownBy(() -> service.update(an, code, labels(service.edit(an, code).form(), List.of("https://evil.example/a.jpg"))))
				.isInstanceOf(PartnerException.class).hasMessage("라벨 사진을 다시 등록해 주십시오.");
		assertThatThrownBy(() -> service.update(an, code, labels(service.edit(an, code).form(), List.of(label2, label2))))
				.isInstanceOf(PartnerException.class);
	}

	private static PartnerProductForm labels(PartnerProductForm f, List<String> labels) {
		return new PartnerProductForm(f.brandId(), f.categoryCode(), f.productName(), f.styleNo(), f.gender(), f.listPrice(), f.salePrice(),
				f.saleStartedAt(), f.exclusive(), f.status(), f.images(), f.listImageUrl(), f.detailHtml(), f.colors(), f.sizes(), f.options(),
				f.materials(), f.cares(), f.measures(), f.notice(), null, labels);
	}
}
