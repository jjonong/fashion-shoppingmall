package com.fashionmall.chat.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import com.fashionmall.brand.dto.PartnerProductForm;
import com.fashionmall.brand.dto.PartnerProductView;
import com.fashionmall.brand.dto.PartnerProductView.Code;
import com.fashionmall.brand.service.PartnerException;
import com.fashionmall.brand.service.PartnerProductService;
import com.fashionmall.common.upload.ProductPhotoStore;
import com.sun.net.httpserver.HttpServer;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 사진으로 상품 등록 칸 채우기: 이 PC의 가짜 Claude 서버와 주고받는 내용을 검사 (요금·DB 없음) */
class PhotoFillTest {

	@TempDir
	Path dir;
	private final JsonMapper json = JsonMapper.builder().build();
	private final List<String> requests = new ArrayList<>();
	private final ChatService chat = mock(ChatService.class);
	private String stop = "end_turn";
	private String answer;
	private HttpServer server;
	private ProductPhotoStore store;
	private PhotoFillService service;
	private PartnerProductService products;

	@BeforeEach
	void start() throws Exception {
		server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		server.createContext("/v1/messages", ex -> {
			requests.add(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
			byte[] b = json.writeValueAsString(Map.of("id", "msg_1", "type", "message", "role", "assistant", "model", "claude-haiku-5-5",
					"content", List.of(Map.of("type", "thinking", "thinking", "", "signature", "s"), Map.of("type", "text", "text", answer)),
					"stop_reason", stop, "usage", Map.of("input_tokens", 100, "output_tokens", 20))).getBytes(StandardCharsets.UTF_8);
			ex.getResponseHeaders().add("Content-Type", "application/json");
			ex.sendResponseHeaders(200, b.length);
			ex.getResponseBody().write(b);
			ex.close();
		});
		server.start();
		store = new ProductPhotoStore(dir.toString());
		products = mock(PartnerProductService.class);
		when(products.refs(any())).thenReturn(new PartnerProductView.FormRefs(List.of(),
				List.of(new PartnerProductView.CategoryRef("COAT", "의류 > 아우터 > 코트", "CLOTHING", "CLOTHING", List.of(new Code("CHEST", "가슴", null)))),
				List.of(new Code("BEIGE", "베이지", null), new Code("BLACK", "블랙", null)), List.of(new Code("WOOL", "울", null), new Code("POLY", "폴리에스터", null)),
				List.of(new PartnerProductView.CareGroup("WASH", "물세탁", List.of(new Code("DRY_ONLY", "드라이", null)))), List.of(new Code("OUTER", "겉감", null)), List.of()));
		when(chat.ai()).thenReturn(new ClaudeChatAi("claude-haiku-5-5", "test-secret-key", "http://127.0.0.1:" + server.getAddress().getPort(), json));
		service = new PhotoFillService(chat, products, store, Clock.fixed(Instant.parse("2026-12-10T00:00:00Z"), ZoneOffset.UTC));
	}

	@AfterEach
	void close() {
		server.stop(0);
	}

	private String photo(int w, int h) throws Exception {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ImageIO.write(new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB), "png", out);
		return store.save(new MockMultipartFile("file", out.toByteArray()), YearMonth.of(2026, 12));
	}

	private void answer(Map<String, Object> over) {
		Map<String, Object> m = new HashMap<>(Map.of("category_code", "COAT", "gender", "WOMEN", "product_name", "벨티드 코트", "item_kind", "", "colors", List.of(),
				"materials", List.of(), "care_codes", List.of(), "made_in", "", "manufacturer", ""));
		m.putAll(Map.of("manufactured_ym", "", "title", "담백한 코트", "intro", "허리 끈이 있는 <b>코트</b>입니다.", "sections", List.of(), "checks", List.of()));
		m.putAll(Map.of("materials_label", true, "cares_label", true));
		m.putAll(over);
		answer = json.writeValueAsString(m);
	}

	@Test
	void 사진을_줄여_보내고_코드표에_있는_값만_남김() throws Exception {
		answer(Map.of("colors", List.of(Map.of("name", "샌드", "color_code", "BEIGE", "photos", List.of(1, 2, 9)), Map.of("name", "먹색", "color_code", "NOPE", "photos", List.of(2)),
				Map.of("name", "블랙", "color_code", "BLACK", "photos", List.of(2))),
				"materials", List.of(Map.of("part", "OUTER", "material_code", "WOOL", "ratio", 70), Map.of("part", "OUTER", "material_code", "GOLD", "ratio", 30)),
				"care_codes", List.of("DRY_ONLY", "X"), "made_in", "대한민국"));
		PhotoFillService.Fill f = service.fill(null, new PhotoFillService.Ask(List.of(photo(1600, 3000), photo(300, 300)), "코트 <typed>", null, null));

		assertThat(f.categoryCode()).isEqualTo("COAT");
		assertThat(f.colors()).containsExactly(new PhotoFillService.FillColor("샌드", "BEIGE", List.of(0, 1)), new PhotoFillService.FillColor("블랙", "BLACK", List.of()));
		assertThat(f.materials()).singleElement().satisfies(m -> assertThat(m.materialCode()).isEqualTo("WOOL"));
		assertThat(f.checks()).first().asString().contains("100%가 아닙니다");
		assertThat(f.cares()).containsExactly(Map.entry("WASH", "DRY_ONLY"));
		assertThat(f.madeIn()).isEqualTo("대한민국");
		assertThat(f.manufacturer()).isNull();
		assertThat(f.detailHtml()).startsWith("<h3>담백한 코트</h3><p>").doesNotContain("<b>");
		assertThat(f.demo()).isFalse();

		JsonNode r = json.readTree(requests.get(0));
		assertThat(requests.get(0)).doesNotContain("test-secret-key", "/api/files");
		assertThat(r.get("system").toString()).contains("COAT=의류 > 아우터 > 코트", "WOOL=울", "DRY_ONLY=드라이");
		assertThat(r.get("output_config").get("format").get("schema").get("required")).hasSize(16);
		JsonNode content = r.get("messages").get(0).get("content");
		assertThat(content).hasSize(5);
		JsonNode source = content.get(1).get("source");
		assertThat(source.get("media_type").asString()).isEqualTo("image/jpeg");
		assertThat(ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(source.get("data").asString()))).getHeight()).isEqualTo(1568);
		assertThat(content.get(4).get("text").asString()).contains("<typed>상품 이름: 코트  typed</typed>");
	}

	@Test
	void 라벨_사진은_상품_사진_뒤에_따로_알려_주고_컬러에는_넣지_않음() throws Exception {
		answer(Map.of("colors", List.of(Map.of("name", "샌드", "color_code", "BEIGE", "photos", List.of(1, 2)))));
		PhotoFillService.Fill f = service.fill(null, new PhotoFillService.Ask(List.of(photo(300, 300)), null, null, List.of(photo(300, 300))));
		assertThat(f.colors()).containsExactly(new PhotoFillService.FillColor("샌드", "BEIGE", List.of(0)));
		JsonNode content = json.readTree(requests.get(0)).get("messages").get(0).get("content");
		assertThat(content).hasSize(5);
		assertThat(content.get(4).get("text").asString()).contains("<photos>사진 2은 라벨 사진이다.</photos>");
		assertThatThrownBy(() -> service.fill(null, new PhotoFillService.Ask(List.of(photo(300, 300)), null, null, List.of("/api/files/products/202612/x.jpg"))))
				.isInstanceOf(PartnerException.class);
	}

	@Test
	void 라벨이_없으면_추정값과_지난_상품으로_채우고_출처를_알림() throws Exception {
		when(products.past(any(), any(), any())).thenReturn(new PartnerProductView.Past(398000L, 318000L, List.of("S", "M"),
				List.of(new PartnerProductForm.Measure(1, "CHEST", new BigDecimal("56")), new PartnerProductForm.Measure(1, "OLD", BigDecimal.TEN)), "에이치", null, "대한민국"));
		answer(Map.of("materials_label", false, "cares_label", false, "care_codes", List.of("DRY_ONLY"),
				"materials", List.of(Map.of("part", "OUTER", "material_code", "WOOL", "ratio", 100))));
		PhotoFillService.Fill f = service.fill(null, new PhotoFillService.Ask(List.of(photo(300, 300)), null, "b1", null));

		assertThat(f.listPrice()).isEqualTo(398000L);
		assertThat(f.salePrice()).isEqualTo(318000L);
		assertThat(f.sizes()).containsExactly("S", "M");
		assertThat(f.measures()).containsExactly(new PhotoFillService.FillMeasure("M", "CHEST", new BigDecimal("56")));
		assertThat(f.manufacturer()).isEqualTo("에이치");
		assertThat(f.manufacturedYm()).isEqualTo("2026년 12월");
		assertThat(f.guesses()).containsOnlyKeys("materials", "cares", "price", "sizes", "measures", "manufacturer", "madeIn", "manufacturedYm");

		// 지난 상품이 없고 라벨을 읽었으면: 라벨 값은 추정이 아니고, 가격은 비워 둠
		answer(Map.of("made_in", "이탈리아", "manufactured_ym", "2026년 9월"));
		when(products.past(any(), any(), any())).thenReturn(null);
		PhotoFillService.Fill g = service.fill(null, new PhotoFillService.Ask(List.of(photo(300, 300)), null, "b1", null));
		assertThat(g.listPrice()).isNull();
		assertThat(g.sizes()).containsExactly("S", "M", "L");
		assertThat(g.madeIn()).isEqualTo("이탈리아");
		assertThat(g.guesses()).containsOnlyKeys("sizes");
	}

	@Test
	void 올리지_않은_사진과_알아볼_수_없는_사진은_이유를_알려_줌() throws Exception {
		assertThatThrownBy(() -> service.fill(null, new PhotoFillService.Ask(List.of(), null, null, null))).isInstanceOf(PartnerException.class).hasMessageContaining("먼저");
		assertThatThrownBy(() -> service.fill(null, new PhotoFillService.Ask(List.of("/api/files/products/202612/../../x.jpg"), null, null, null))).isInstanceOf(PartnerException.class);
		assertThatThrownBy(() -> service.fill(null, new PhotoFillService.Ask(List.of("https://example.com/a.jpg"), null, null, null))).isInstanceOf(PartnerException.class);
		assertThat(requests).isEmpty();

		String url = photo(300, 300);
		answer(Map.of("category_code", "", "product_name", ""));
		assertThatThrownBy(() -> service.fill(null, new PhotoFillService.Ask(List.of(url), null, null, null))).isInstanceOf(PartnerException.class).hasMessageContaining("알아보지");
		stop = "refusal";
		assertThatThrownBy(() -> service.fill(null, new PhotoFillService.Ask(List.of(url), null, null, null))).isInstanceOf(ChatAiException.class);
	}

	@Test
	void 연습용은_AI를_부르지_않고_예시라고_알림() throws Exception {
		when(chat.demo()).thenReturn(true);
		PhotoFillService.Fill f = service.fill(null, new PhotoFillService.Ask(List.of(photo(300, 300)), null, null, null));
		assertThat(f.demo()).isTrue();
		assertThat(f.checks()).first().asString().contains("분석한 결과가 아닙니다");
		assertThat(requests).isEmpty();
	}
}
