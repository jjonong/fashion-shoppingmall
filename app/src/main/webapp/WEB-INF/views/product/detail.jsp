<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ include file="/WEB-INF/views/layout/taglibs.jspf" %>
<c:set var="p" value="${v.product}"/>
<c:set var="s" value="${v.stat}"/>
<c:set var="rs" value="${v.reviews}"/>
<c:set var="pageTitle" value="${p.productName}"/>
<%@ include file="/WEB-INF/views/layout/header.jspf" %>
<%--
  갤러리·컬러·사이즈 선택은 라디오 + CSS로 바로 바뀜(서버에 다시 묻지 않음).
  컬러·사이즈 라디오는 주문 폼(buy)의 값이라 장바구니·바로 구매를 누르면 함께 보냄.
--%>
<style>
<c:forEach var="u" items="${v.galleryImages}" varStatus="st">#gl-${st.count}:checked ~ .wrap .pd-main .im:nth-child(${st.count}){display:block}
#gl-${st.count}:checked ~ .wrap label[for="gl-${st.count}"]{outline:2px solid #111;outline-offset:-2px}
</c:forEach>
<c:forEach var="c" items="${v.colors}">#cl-${c.colorNo}:checked ~ .wrap label[for="cl-${c.colorNo}"]{border-color:#111;box-shadow:inset 0 0 0 1px #111}
#cl-${c.colorNo}:checked ~ .wrap .v-cl-${c.colorNo}{display:inline}
#cl-${c.colorNo}:checked ~ .wrap .sizes label.x-${c.colorNo}{color:#bbb;text-decoration:line-through}
</c:forEach>
<c:forEach var="z" items="${v.sizes}">#sz-${z.sizeNo}:checked ~ .wrap label[for="sz-${z.sizeNo}"]{background:#111;color:#fff;border-color:#111}
#sz-${z.sizeNo}:checked ~ .wrap .v-sz-${z.sizeNo}{display:inline}
</c:forEach>
<c:forEach var="o" items="${v.cells}">#cl-${o.colorNo}:checked ~ #sz-${o.sizeNo}:checked ~ .wrap .v-st-${o.colorNo}-${o.sizeNo}{display:inline}
</c:forEach>
</style>
<c:forEach var="u" items="${v.galleryImages}" varStatus="st"><input type="radio" class="tg" name="gl" id="gl-${st.count}"${st.first ? ' checked' : ''}></c:forEach>
<c:forEach var="c" items="${v.colors}"><input type="radio" class="tg" form="buy" name="colorNo" value="${c.colorNo}" id="cl-${c.colorNo}"${c.colorNo == v.selectedColorNo ? ' checked' : ''}></c:forEach>
<c:forEach var="z" items="${v.sizes}"><input type="radio" class="tg" form="buy" name="sizeNo" value="${z.sizeNo}" id="sz-${z.sizeNo}"${z.sizeNo == v.selectedSizeNo ? ' checked' : ''}></c:forEach>
<div class="wrap">
  <div class="crumb"><a href="${ctx}/">HOME</a><c:forEach var="c" items="${v.path}"> › <a href="${ctx}/products?category=${c.categoryCode}"><c:out value="${c.categoryName}"/></a></c:forEach></div>
  <div class="pd">
    <div class="pd-gal">
      <div class="thumbs"><c:forEach var="u" items="${v.galleryThumbs}" varStatus="st"><label for="gl-${st.count}"><div class="im" style="background:#eee"><img src="${u}" alt="<c:out value='${p.productName}'/>"></div></label></c:forEach></div>
      <div class="pd-main"><c:forEach var="u" items="${v.galleryImages}"><div class="im" style="background:#eee"><img src="${u}" alt="<c:out value='${p.productName}'/>"></div></c:forEach></div>
    </div>
    <div class="pd-info">
      <a class="pd-brand" href="${ctx}/brands/${v.brand.brandId}"><c:out value="${v.brand.brandNameEn}"/> <small><c:out value="${v.brand.brandNameKo}"/> ›</small></a>
      <h1><c:out value="${p.productName}"/></h1>
      <div class="pd-rv"><c:if test="${s.reviewCount > 0}">★ <fmt:formatNumber value="${s.ratingAvg}" pattern="0.0"/> <a href="#review">리뷰 ${s.reviewCount}</a> · </c:if>상품 코드 ${p.productCode}<c:if test="${not empty p.styleNo}"> · 품번 <c:out value="${p.styleNo}"/></c:if></div>
      <div class="pd-price"><c:if test="${p.listPrice > p.salePrice}"><s><fmt:formatNumber value="${p.listPrice}" pattern="#,###"/></s></c:if>
        <div><c:if test="${v.discountRate > 0}"><b class="rate">${v.discountRate}%</b></c:if><b class="big"><fmt:formatNumber value="${p.salePrice}" pattern="#,###"/></b><span>원</span></div></div>
      <c:if test="${p.isExclusive eq 'Y'}"><div class="tag-line"><span class="tag">단독</span> FASHION MALL에서만 판매</div></c:if>
      <dl class="pd-dl">
        <dt>적립</dt><dd><c:if test="${not empty v.pointAmount}"><fmt:formatNumber value="${v.pointAmount}" pattern="#,###"/>P </c:if><small><c:out value="${v.pointNote}"/></small></dd>
        <c:if test="${not empty v.shipping}"><dt>배송</dt><dd><c:out value="${v.shippingRows[0].value}"/><br><small><c:out value="${v.shippingRows[1].value}"/></small></dd></c:if>
      </dl>
      <c:choose>
        <c:when test="${p.status eq 'ENDED'}"><p class="soldout">판매가 끝난 상품입니다.</p></c:when>
        <c:otherwise>
      <div class="opt"><div class="opt-h">컬러 <c:forEach var="c" items="${v.colors}"><b class="v v-cl-${c.colorNo}"><c:out value="${c.brandColorName}"/></b></c:forEach></div>
        <div class="sw big"><c:forEach var="c" items="${v.colors}"><label for="cl-${c.colorNo}"><i style="background:${v.colorHex[c.colorCode]}"></i><c:out value="${c.brandColorName}"/></label></c:forEach></div></div>
      <div class="opt"><div class="opt-h">사이즈 <a class="lnk" href="#size">사이즈 정보</a></div>
        <div class="sizes"><c:forEach var="z" items="${v.sizes}"><c:set var="x" value=""/><c:forEach var="o" items="${v.cells}"><c:if test="${o.sizeNo == z.sizeNo and not o.onSale}"><c:set var="x" value="${x} x-${o.colorNo}"/></c:if></c:forEach><label for="sz-${z.sizeNo}" class="${x}"><c:out value="${z.sizeLabel}"/></label></c:forEach></div></div>
      <form id="buy" action="${ctx}/cart" method="get">
        <input type="hidden" name="productCode" value="${p.productCode}">
        <div class="sel"><span><c:forEach var="c" items="${v.colors}"><span class="v v-cl-${c.colorNo}"><c:out value="${c.brandColorName}"/></span></c:forEach> / <c:forEach var="z" items="${v.sizes}"><span class="v v-sz-${z.sizeNo}"><c:out value="${z.sizeLabel}"/></span></c:forEach>
          <small class="stk"><c:forEach var="o" items="${v.cells}"><span class="v v-st-${o.colorNo}-${o.sizeNo}"> · ${o.onSale ? '재고 ' += o.stockQty += '개' : '품절'}</span></c:forEach></small></span>
          <input class="qty" type="number" name="quantity" min="1" max="10" value="1" aria-label="수량"><b><fmt:formatNumber value="${p.salePrice}" pattern="#,###"/>원</b></div>
        <div class="tot">총 상품 금액 <b><fmt:formatNumber value="${p.salePrice}" pattern="#,###"/></b>원</div>
        <div class="btns"><input type="checkbox" class="tg" id="lk-p"><label for="lk-p" class="like btn-like" title="찜"><i></i><span>${s.likeCount}</span></label>
          <button type="submit" class="btn">장바구니</button><button type="submit" class="btn blk" formaction="${ctx}/order">바로 구매</button></div>
      </form>
        </c:otherwise>
      </c:choose>
      <details class="acc"><summary>쿠폰</summary><p>
        <c:choose><c:when test="${empty v.productCoupons}">이 상품에 쓸 수 있는 상품 쿠폰이 없습니다.</c:when>
          <c:otherwise><c:forEach var="cp" items="${v.productCoupons}" varStatus="st"><b><c:out value="${cp.couponName}"/></b><c:if test="${not st.last}"><br></c:if></c:forEach></c:otherwise></c:choose>
        <c:if test="${not empty v.cartCoupons}"><br>장바구니 쿠폰 <c:forEach var="cp" items="${v.cartCoupons}" varStatus="st"><c:out value="${cp.couponName}"/><c:if test="${not st.last}">, </c:if></c:forEach>은 주문서에서 적용합니다.</c:if></p></details>
    </div>
  </div>

  <nav class="tabs"><a href="#info">상품 정보</a><a href="#size">사이즈</a><a href="#review">리뷰 (${s.reviewCount})</a><a href="#seller">판매자 · 배송 · 교환/반품</a></nav>
  <section class="pd-sec" id="info"><h3>상품 정보</h3><div class="detail">${v.detailHtml}</div></section>

  <c:if test="${not empty v.measureItems}">
  <section class="pd-sec" id="size"><h3>사이즈 정보 <small>단위 cm</small></h3>
    <table class="tb"><tr><th>사이즈</th><c:forEach var="i" items="${v.measureItems}"><th><c:out value="${i.measureItemName}"/></th></c:forEach></tr>
      <c:forEach var="r" items="${v.sizeRows}"><tr><th><c:out value="${r.label}"/></th><c:forEach var="cell" items="${r.cells}"><td>${cell}</td></c:forEach></tr></c:forEach></table>
    <details class="acc"><summary>측정 방법</summary><p><c:forEach var="i" items="${v.measureItems}" varStatus="st"><b><c:out value="${i.measureItemName}"/></b> <c:out value="${i.measureGuide}"/><c:if test="${not st.last}"><br></c:if></c:forEach></p></details></section>
  </c:if>

  <section class="pd-sec two">
    <div><h3>소재</h3><table class="tb"><c:forEach var="r" items="${v.materials}"><tr><th><c:out value="${r.label}"/></th><td><c:out value="${r.value}"/></td><td>${empty r.note ? '-' : r.note}</td></tr></c:forEach></table></div>
    <div><h3>세탁 방법</h3><div class="care"><c:forEach var="r" items="${v.cares}"><span><i><c:out value="${fn:substring(r.label, 0, 2)}"/></i><c:out value="${r.value}"/></span></c:forEach></div></div>
  </section>

  <c:if test="${not empty v.noticeRows}">
  <section class="pd-sec"><details class="acc big" open><summary>상품정보제공 고시 <small><c:out value="${v.noticeTypeLabel}"/></small></summary>
    <table class="tb kv"><c:forEach var="r" items="${v.noticeRows}"><tr><th><c:out value="${r.label}"/></th><td><c:out value="${r.value}"/></td></tr></c:forEach></table></details></section>
  </c:if>

  <%-- 리뷰: 포토 리뷰·나와 비슷한 체형은 주소 파라미터(photo=Y, similar=Y)로 서버가 거름 --%>
  <c:set var="photoQ" value="${rs.photo ? 'N' : 'Y'}"/>
  <c:set var="simQ" value="${rs.similar ? 'N' : 'Y'}"/>
  <section class="pd-sec" id="review"><h3>리뷰 <small>${rs.total}개</small></h3>
    <div class="rv-sum">
      <div><b>★ <fmt:formatNumber value="${s.ratingAvg}" pattern="0.0"/></b><span>${s.reviewCount}개 리뷰</span></div>
      <c:set var="fitTotal" value="${s.sizeSmallCount + s.sizeTrueCount + s.sizeLargeCount}"/>
      <c:if test="${fitTotal > 0}"><div class="fit">
        <div><span>작아요</span><i><em style="width:${s.sizeSmallCount * 100 / fitTotal}%"></em></i><b><fmt:formatNumber value="${s.sizeSmallCount * 100 / fitTotal}" pattern="0"/>%</b></div>
        <div><span>정사이즈</span><i><em style="width:${s.sizeTrueCount * 100 / fitTotal}%"></em></i><b><fmt:formatNumber value="${s.sizeTrueCount * 100 / fitTotal}" pattern="0"/>%</b></div>
        <div><span>커요</span><i><em style="width:${s.sizeLargeCount * 100 / fitTotal}%"></em></i><b><fmt:formatNumber value="${s.sizeLargeCount * 100 / fitTotal}" pattern="0"/>%</b></div></div></c:if>
      <div class="rv-flt">
        <a href="?photo=${photoQ}&similar=${rs.similar ? 'Y' : 'N'}#review" class="chip${rs.photo ? ' on' : ''}">포토 리뷰 ${rs.photoCount}</a>
        <c:choose>
          <c:when test="${not empty rs.me}"><a href="?photo=${rs.photo ? 'Y' : 'N'}&similar=${simQ}#review" class="chip${rs.similar ? ' on' : ''}">나와 비슷한 체형 ${rs.similarCount}</a></c:when>
          <c:when test="${empty loginMemberId}"><a href="${ctx}/login" class="chip" title="로그인하면 회원 정보의 체형으로 거를 수 있어요">나와 비슷한 체형 · 로그인</a></c:when>
          <c:otherwise><a href="${ctx}/mypage" class="chip" title="회원 정보에 키·몸무게를 넣으면 거를 수 있어요">나와 비슷한 체형 · 체형 입력</a></c:otherwise>
        </c:choose>
      </div>
    </div>
    <c:if test="${rs.similar}"><p class="rv-simnote on">내 체형(키 ${rs.me.heightCm}cm · 몸무게 ${rs.me.weightKg}kg, 회원 정보의 체형) 기준 키 ±${rs.range}cm · 몸무게 ±${rs.range}kg, 체형을 공개한 리뷰만</p></c:if>
    <div class="rv-bar"><span>${rs.filterLabel} <b>${rs.shownCount}</b>개</span><span>최신순</span></div>
    <c:if test="${empty rs.reviews}"><p class="rv-none on">${rs.total == 0 ? '아직 리뷰가 없습니다.' : '조건에 맞는 리뷰가 없습니다.'}</p></c:if>
    <c:forEach var="rv" items="${rs.reviews}" varStatus="st"><c:set var="r" value="${rv.review}"/>
      <div class="rv">
        <div class="rv-h"><b><c:forEach begin="1" end="${r.rating}">★</c:forEach></b> <c:out value="${rv.writer}"/> · ${r.createdAt.toLocalDate()}<c:if test="${not empty rv.optionLabel}"> · 구매 옵션 <c:out value="${rv.optionLabel}"/></c:if></div>
        <div class="rv-body"><c:choose><c:when test="${r.isBodyPublic eq 'Y' and not empty r.heightCm}">${r.heightCm}cm · ${r.weightKg}kg<c:if test="${not empty r.topSize}"> · 평소 상의 <c:out value="${r.topSize}"/></c:if></c:when><c:otherwise>체형 비공개</c:otherwise></c:choose>
          <c:if test="${not empty rv.sizeFitLabel}"> · 사이즈 <b>${rv.sizeFitLabel}</b></c:if><c:if test="${not empty rv.widthFitLabel}"> · <b>${rv.widthFitLabel}</b></c:if><c:if test="${rv.similar}"> · <span class="sim-tag">나와 비슷한 체형</span></c:if></div>
        <c:if test="${not empty rv.imageUrls}"><div class="rv-ph"><c:forEach var="u" items="${rv.imageUrls}"><div class="im" style="background:#ddd"><img src="${u}" alt="리뷰 사진" loading="lazy"></div></c:forEach></div></c:if>
        <p><c:out value="${r.content}"/></p>
        <div class="rv-f"><input type="checkbox" class="tg" id="hp-${st.index}"><label for="hp-${st.index}" class="like helpful" title="도움돼요"><i></i><span>${r.helpfulCount}</span></label></div>
        <c:if test="${not empty rv.reply}"><div class="reply"><b><c:out value="${v.brand.brandNameEn}"/> 답글</b><p><c:out value="${rv.reply.replyContent}"/></p></div></c:if>
      </div>
    </c:forEach>
  </section>

  <section class="pd-sec two" id="seller">
    <div><h3>판매자 정보</h3><table class="tb kv"><c:forEach var="r" items="${v.sellerRows}"><tr><th><c:out value="${r.label}"/></th><td><c:out value="${r.value}"/></td></tr></c:forEach></table></div>
    <div><h3>배송 · 교환/반품</h3><table class="tb kv"><c:forEach var="r" items="${v.shippingRows}"><tr><th><c:out value="${r.label}"/></th><td><c:out value="${r.value}"/></td></tr></c:forEach></table></div>
  </section>
</div>
<%@ include file="/WEB-INF/views/layout/footer.jspf" %>
