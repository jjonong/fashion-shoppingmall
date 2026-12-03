<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ include file="/WEB-INF/views/layout/taglibs.jspf" %>
<c:set var="pageTitle" value="메인"/>
<%@ include file="/WEB-INF/views/layout/header.jspf" %>
<%-- 슬라이드·BEST 탭은 라디오 + CSS로 전환(서버에 다시 묻지 않음) --%>
<style>
<c:forEach var="s" items="${slides}" varStatus="st">#hs-${st.count}:checked ~ .hero .slides{transform:translateX(-${st.index * 100}%)} #hs-${st.count}:checked ~ .hero label[for="hs-${st.count}"]{background:#fff}
</c:forEach>
#bt-all:checked ~ .wrap label[for="bt-all"]<c:forEach var="t" items="${bestTabs}">,#bt-${t.categoryCode}:checked ~ .wrap label[for="bt-${t.categoryCode}"]</c:forEach>{background:#111;color:#fff;border-color:#111}
<c:forEach var="t" items="${bestTabs}">#bt-${t.categoryCode}:checked ~ .wrap .best .card:not([data-c1="${t.categoryCode}"]){display:none}
</c:forEach>
</style>
<c:forEach var="s" items="${slides}" varStatus="st"><input type="radio" class="tg" name="hs" id="hs-${st.count}"${st.first ? ' checked' : ''}></c:forEach>
<input type="radio" class="tg" name="bt" id="bt-all" checked><c:forEach var="t" items="${bestTabs}"><input type="radio" class="tg" name="bt" id="bt-${t.categoryCode}"></c:forEach>
<section class="hero"><div class="slides">
  <c:forEach var="s" items="${slides}"><div class="slide"><div class="im hero-im" style="background:#2b2b2b"><img src="${s.imageUrl}" alt="<c:out value='${s.brandNameEn}'/>"></div>
    <div class="hero-tx"><p>${s.typeLabel}</p><h1><c:out value="${s.brandNameEn}"/></h1><span><c:out value="${s.description}"/></span><a href="${ctx}/brands/${s.brandId}" class="btn wht">브랜드관 보기</a></div></div></c:forEach>
</div><div class="dots"><c:forEach var="s" items="${slides}" varStatus="st"><label for="hs-${st.count}" class="dot"></label></c:forEach></div></section>
<div class="wrap">
  <section class="sec"><h2>NEW ARRIVALS <small>판매 시작일시 최신 순</small><a class="more" href="${ctx}/products">더보기 ›</a></h2>
    <div class="grid g5"><c:forEach var="p" items="${newArrivals}"><%@ include file="/WEB-INF/views/common/product-card.jspf" %></c:forEach></div></section>
  <section class="sec best"><h2>BEST <small>찜 수 순</small><a class="more" href="${ctx}/products?sort=popular">더보기 ›</a></h2>
    <div class="tabs-r"><label for="bt-all" class="chip">전체</label><c:forEach var="t" items="${bestTabs}"><label for="bt-${t.categoryCode}" class="chip"><c:out value="${t.categoryName}"/></label></c:forEach></div>
    <div class="grid g5"><c:forEach var="p" items="${best}" varStatus="bst"><c:set var="rank" value="${bst.count}"/><%@ include file="/WEB-INF/views/common/product-card.jspf" %></c:forEach><c:remove var="rank"/></div></section>
  <section class="sec"><h2>BRANDS <small>브랜드 찜 수 순</small><a class="more" href="${ctx}/brands">전체 브랜드 ›</a></h2>
    <div class="brands"><c:forEach var="b" items="${brands}"><div class="brand-tile"><a href="${ctx}/brands/${b.brandId}"><b><c:out value="${b.brandNameEn}"/></b><span><c:out value="${b.brandNameKo}"/></span></a><span class="like"><i></i><span>${b.likeCount}</span></span></div></c:forEach></div></section>
</div>
<%@ include file="/WEB-INF/views/layout/footer.jspf" %>
