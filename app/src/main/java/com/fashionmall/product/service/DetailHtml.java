package com.fashionmall.product.service;

import java.util.Locale;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.web.util.HtmlUtils;

/**
 * 상품 상세 본문 정리: 브랜드 관리자가 편집기·HTML 칸에서 보낸 본문을 허용한 태그만 남겨 저장한다.
 * 남기는 것: p(div는 p로)·h3(h1~h6은 h3으로)·b·strong·br·hr과 허용한 주소의 img(src만). 속성은 모두 지움(on으로 시작하는 속성·style 등).
 * script·style·iframe 같은 블록은 안의 글까지 지우고, 그 밖의 태그는 태그만 지우고 글은 남긴다. 글은 이스케이프해서 저장.
 * 상품 상세 화면(ProductService.renderDetail)이 같은 태그만 다시 살려 그린다.
 */
public final class DetailHtml {

	private static final Pattern BLOCK = Pattern.compile("(?is)<(script|style|iframe|object|embed|template|noscript|svg|math)\\b.*?</\\1\\s*>|<!--.*?-->");
	private static final Pattern TAG = Pattern.compile("<(/?)([a-zA-Z][a-zA-Z0-9]*)([^>]*)>");
	private static final Pattern SRC = Pattern.compile("(?i)\\bsrc\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')");

	private DetailHtml() {
	}

	/** @param imageAllowed 본문에 남길 수 있는 이미지 주소인지 */
	public static String clean(String html, Predicate<String> imageAllowed) {
		if (html == null) {
			return "";
		}
		String s = BLOCK.matcher(html).replaceAll("");
		StringBuilder out = new StringBuilder();
		Matcher m = TAG.matcher(s);
		int last = 0;
		while (m.find()) {
			out.append(text(s.substring(last, m.start())));
			out.append(tag(m.group(1).equals("/"), m.group(2).toLowerCase(Locale.ROOT), m.group(3), imageAllowed));
			last = m.end();
		}
		out.append(text(s.substring(last)));
		return out.toString().trim();
	}

	/** 태그를 지운 글자 수 (빈 본문인지 볼 때) */
	public static boolean hasContent(String cleaned) {
		return cleaned.contains("<img ") || !HtmlUtils.htmlUnescape(cleaned.replaceAll("<[^>]*>", "")).isBlank();
	}

	private static String text(String s) {
		// <가 남아 있으면(태그가 아닌 글자) 그대로 글자로: 풀었다가 다시 이스케이프
		return HtmlUtils.htmlEscape(HtmlUtils.htmlUnescape(s), "UTF-8");
	}

	private static String tag(boolean close, String name, String attrs, Predicate<String> imageAllowed) {
		switch (name) {
			case "p", "div" -> {
				return close ? "</p>" : "<p>";
			}
			case "h1", "h2", "h3", "h4", "h5", "h6" -> {
				return close ? "</h3>" : "<h3>";
			}
			case "b", "strong" -> {
				return close ? "</" + name + ">" : "<" + name + ">";
			}
			case "br" -> {
				return close ? "" : "<br>";
			}
			case "hr" -> {
				return close ? "" : "<hr>";
			}
			case "img" -> {
				if (close) {
					return "";
				}
				Matcher src = SRC.matcher(attrs);
				if (!src.find()) {
					return "";
				}
				String url = HtmlUtils.htmlUnescape(src.group(1) != null ? src.group(1) : src.group(2)).trim();
				return imageAllowed.test(url) ? "<img src=\"" + HtmlUtils.htmlEscape(url, "UTF-8") + "\">" : "";
			}
			default -> {
				return "";
			}
		}
	}
}
