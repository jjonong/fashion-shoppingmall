package com.fashionmall.common.upload;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.YearMonth;
import java.util.Iterator;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;

import org.springframework.web.multipart.MultipartFile;

/**
 * 올린 사진을 서버 폴더에 저장 (폴더/연월/UUID.jpg, 주소 접두사/연월/UUID.jpg). 리뷰 사진·상품 사진이 같이 쓴다.
 * 올린 파일을 그대로 두지 않고 그림으로 읽어 JPEG로 다시 저장한다: 사진에 든 촬영 위치(GPS) 같은 메타데이터를 지우고,
 * 그림이 아닌 파일은 거르고, 정해 둔 폭·높이 안으로 줄인다. 화면은 올리기 전에 회전(EXIF 방향)을 맞춰 보낸다.
 */
public class ImageFileStore {

	static final long MAX_BYTES = 10L * 1024 * 1024;
	static final long MAX_PIXELS = 40_000_000L; // 압축을 풀면 메모리를 다 쓰는 파일(픽셀 수만 큰 PNG 등)을 읽기 전에 거름
	private static final Pattern YM = Pattern.compile("\\d{6}");
	private static final Pattern NAME = Pattern.compile("[0-9a-f]{32}\\.jpg");

	private final Path root;
	private final String urlPrefix;
	private final int maxWidth;
	private final int maxHeight;

	protected ImageFileStore(String dir, String folder, String urlPrefix, int maxWidth, int maxHeight) {
		this.root = Path.of(dir).toAbsolutePath().normalize().resolve(folder);
		this.urlPrefix = urlPrefix;
		this.maxWidth = maxWidth;
		this.maxHeight = maxHeight;
	}

	public String urlPrefix() {
		return urlPrefix;
	}

	/** 사진 한 장 저장 → 주소. 그림이 아니거나 너무 크면 PhotoException */
	public String save(MultipartFile file, YearMonth ym) {
		if (file == null || file.isEmpty()) {
			throw new PhotoException("빈 파일은 올릴 수 없습니다.");
		}
		if (file.getSize() > MAX_BYTES) {
			throw new PhotoException("사진은 한 장에 10MB까지 올릴 수 있습니다.");
		}
		BufferedImage img;
		try (InputStream in = file.getInputStream()) {
			img = read(in);
		} catch (IOException e) {
			throw new PhotoException("사진을 읽지 못했습니다. JPG·PNG 사진을 올려 주세요.");
		}
		BufferedImage out = shrink(img, maxWidth, maxHeight);
		String folder = String.format("%04d%02d", ym.getYear(), ym.getMonthValue());
		String name = UUID.randomUUID().toString().replace("-", "") + ".jpg";
		Path dir = root.resolve(folder);
		try {
			Files.createDirectories(dir);
			writeJpeg(out, dir.resolve(name).toFile());
		} catch (IOException e) {
			throw new UncheckedIOException("사진 저장 실패", e);
		}
		return urlPrefix + folder + "/" + name;
	}

	/** 주소의 파일 (이 저장소가 만든 이름이 아니면 빈 값) */
	public Optional<Path> find(String folder, String name) {
		if (!YM.matcher(folder).matches() || !NAME.matcher(name).matches()) {
			return Optional.empty();
		}
		Path p = root.resolve(folder).resolve(name);
		return Files.isRegularFile(p) ? Optional.of(p) : Optional.empty();
	}

	/** 이 저장소가 만든 주소이고 파일이 있는지 */
	public boolean exists(String url) {
		return file(url).isPresent();
	}

	private Optional<Path> file(String url) {
		if (url == null || !url.startsWith(urlPrefix)) {
			return Optional.empty();
		}
		String[] parts = url.substring(urlPrefix.length()).split("/");
		return parts.length == 2 ? find(parts[0], parts[1]) : Optional.empty();
	}

	/** 저장한 사진을 긴 변 maxSide 이하의 JPEG로 (AI에 보낼 때). 이 저장소의 사진이 아니면 빈 값 */
	public Optional<byte[]> small(String url, int maxSide) {
		return file(url).map(p -> {
			try (InputStream in = Files.newInputStream(p); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
				writeJpeg(shrink(read(in), maxSide, maxSide), out);
				return out.toByteArray();
			} catch (IOException e) {
				throw new UncheckedIOException("사진 읽기 실패", e);
			}
		});
	}

	/** 저장한 사진 지우기 (저장이 롤백됐거나 고칠 때 뺀 사진) */
	public void delete(String url) {
		file(url).ifPresent(p -> {
			try {
				Files.deleteIfExists(p);
			} catch (IOException e) {
				// 지우지 못한 파일은 남겨 둠 (다음 정리 때)
			}
		});
	}

	private static BufferedImage read(InputStream in) throws IOException {
		try (ImageInputStream iis = ImageIO.createImageInputStream(in)) {
			Iterator<ImageReader> readers = iis == null ? null : ImageIO.getImageReaders(iis);
			if (readers == null || !readers.hasNext()) {
				throw new PhotoException("JPG·PNG 사진만 올릴 수 있습니다.");
			}
			ImageReader reader = readers.next();
			try {
				reader.setInput(iis, true, true);
				long pixels = (long) reader.getWidth(0) * reader.getHeight(0);
				if (pixels > MAX_PIXELS) {
					throw new PhotoException("사진이 너무 큽니다(4천만 화소까지).");
				}
				if (reader.getWidth(0) < 50 || reader.getHeight(0) < 50) {
					throw new PhotoException("사진이 너무 작습니다.");
				}
				return reader.read(0);
			} finally {
				reader.dispose();
			}
		}
	}

	/** 폭·높이를 정해 둔 크기 이하로, 투명한 부분은 흰 바탕 (JPEG에는 투명이 없음) */
	private static BufferedImage shrink(BufferedImage img, int maxWidth, int maxHeight) {
		int w = img.getWidth();
		int h = img.getHeight();
		double scale = Math.min(1.0, Math.min((double) maxWidth / w, (double) maxHeight / h));
		int nw = Math.max(1, (int) Math.round(w * scale));
		int nh = Math.max(1, (int) Math.round(h * scale));
		BufferedImage out = new BufferedImage(nw, nh, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = out.createGraphics();
		try {
			g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
			g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
			g.setColor(java.awt.Color.WHITE);
			g.fillRect(0, 0, nw, nh);
			g.drawImage(img, 0, 0, nw, nh, null);
		} finally {
			g.dispose();
		}
		return out;
	}

	/** @param to 파일 또는 OutputStream */
	private static void writeJpeg(BufferedImage img, Object to) throws IOException {
		ImageWriter writer = ImageIO.getImageWritersByFormatName("jpg").next();
		try (ImageOutputStream out = ImageIO.createImageOutputStream(to)) {
			writer.setOutput(out);
			ImageWriteParam param = writer.getDefaultWriteParam();
			param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
			param.setCompressionQuality(0.88f);
			writer.write(null, new IIOImage(img, null, null), param);
		} finally {
			writer.dispose();
		}
	}

	/** 올린 사진이 쓸 수 없을 때 (문장은 화면에 그대로) */
	public static class PhotoException extends RuntimeException {
		private static final long serialVersionUID = 1L;

		public PhotoException(String message) {
			super(message);
		}
	}
}
