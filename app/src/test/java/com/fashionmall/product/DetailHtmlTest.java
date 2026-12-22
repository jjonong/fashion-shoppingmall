package com.fashionmall.product;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.fashionmall.product.service.DetailHtml;

/** 상품 상세 본문 정리 (DB 없이) */
class DetailHtmlTest {

	private static String clean(String html) {
		return DetailHtml.clean(html, u -> u.startsWith("/api/files/products/"));
	}

	@Test
	void 허용한_태그만_속성은_지움() {
		assertThat(clean("<div style=\"color:red\">가<b class=x>나</b><span>다</span></div><h1>제목</h1><br/><hr>"))
				.isEqualTo("<p>가<b>나</b>다</p><h3>제목</h3><br><hr>");
	}

	@Test
	void 스크립트와_이벤트_속성_다른_주소_이미지는_지움() {
		assertThat(clean("<p>안녕<script>alert(1)</script></p><img src=x onerror=alert(1)><svg onload=alert(1)><circle/></svg>"
				+ "<img src=\"/api/files/products/202612/a.jpg\" onerror=\"alert(1)\"><a href=\"javascript:alert(1)\">링크</a><!-- 주석 -->"))
				.isEqualTo("<p>안녕</p><img src=\"/api/files/products/202612/a.jpg\">링크");
	}

	@Test
	void 글은_한_번만_이스케이프() {
		assertThat(clean("<p>A &amp; B &lt;태그&gt; 3 < 5</p>")).isEqualTo("<p>A &amp; B &lt;태그&gt; 3 &lt; 5</p>");
		assertThat(DetailHtml.hasContent(clean("<p> </p><br>"))).isFalse();
		assertThat(DetailHtml.hasContent(clean("<img src=\"/api/files/products/202612/a.jpg\">"))).isTrue();
	}
}
