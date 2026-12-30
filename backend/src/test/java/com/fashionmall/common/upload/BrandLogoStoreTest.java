package com.fashionmall.common.upload;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Path;
import java.time.YearMonth;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

/** 브랜드 로고 저장 (DB 없이) */
class BrandLogoStoreTest {

	@TempDir
	Path dir;

	@Test
	void 줄여서_저장하고_투명한_배경은_흰색_지우면_없음() throws Exception {
		BrandLogoStore store = new BrandLogoStore(dir.toString());
		String url = store.save(png(1200, 800), YearMonth.of(2026, 12));
		assertThat(url).matches("/api/files/brands/202612/[0-9a-f]{32}\\.jpg");
		assertThat(store.exists(url)).isTrue();
		BufferedImage saved = ImageIO.read(store.find("202612", url.substring(url.lastIndexOf('/') + 1)).orElseThrow().toFile());
		assertThat(saved.getWidth()).isEqualTo(600);
		assertThat(saved.getHeight()).isEqualTo(400);
		assertThat(new Color(saved.getRGB(300, 200)).getBlue()).isGreaterThan(250);
		store.delete(url);
		assertThat(store.exists(url)).isFalse();
	}

	@Test
	void 그림이_아니거나_다른_주소면_받지_않음() {
		BrandLogoStore store = new BrandLogoStore(dir.toString());
		assertThatThrownBy(() -> store.save(new MockMultipartFile("file", "a.png", "image/png", "글자".getBytes()), YearMonth.of(2026, 12)))
				.isInstanceOf(ImageFileStore.PhotoException.class);
		assertThat(store.exists("/brand/atelier-noon.svg")).isFalse();
		assertThat(store.exists("https://example.com/a.png")).isFalse();
		assertThat(store.exists("/api/files/brands/202612/../../a.jpg")).isFalse();
	}

	private static MockMultipartFile png(int w, int h) throws Exception {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ImageIO.write(new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB), "png", out);
		return new MockMultipartFile("file", "logo.png", "image/png", out.toByteArray());
	}
}
