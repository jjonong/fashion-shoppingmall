<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ include file="/WEB-INF/views/layout/taglibs.jspf" %>
<c:set var="pageTitle" value="${page.title}"/>
<%@ include file="/WEB-INF/views/layout/header.jspf" %>
<c:set var="cond" value="${page.cond}"/>
<div class="wrap list">
  <aside class="lnb">
    <h3>CATEGORY</h3>
    <nav class="cat-nav"><c:forEach var="l" items="${page.categoryNav}"><a href="${ctx}${l.url}" class="d${l.depth}${l.on ? ' on' : ''}"><c:out value="${l.label}"/></a></c:forEach></nav>
    <h3>성별</h3>
    <div class="chips"><c:forEach var="l" items="${page.genderLinks}"><a href="${ctx}${l.url}" class="chip${l.on ? ' on' : ''}">${l.label}</a></c:forEach></div>
    <%-- 색상·가격·소재는 여러 개 골라 [적용]: 주소 파라미터로 서버가 거름 --%>
    <form action="${ctx}/products" method="get">
      <c:if test="${not empty cond.category}"><input type="hidden" name="category" value="<c:out value='${cond.category}'/>"></c:if>
      <c:if test="${not empty cond.gender}"><input type="hidden" name="gender" value="<c:out value='${cond.gender}'/>"></c:if>
      <c:if test="${not empty cond.exclusive}"><input type="hidden" name="exclusive" value="<c:out value='${cond.exclusive}'/>"></c:if>
      <c:if test="${cond.sort ne 'new'}"><input type="hidden" name="sort" value="<c:out value='${cond.sort}'/>"></c:if>
      <h3>색상</h3>
      <div class="sw"><c:forEach var="c" items="${page.colors}" varStatus="st"><input type="checkbox" class="tg" id="sw${st.index}" name="color" value="${c.colorCode}"${cond.color.contains(c.colorCode) ? ' checked' : ''}><label for="sw${st.index}" title="<c:out value='${c.colorName}'/>" style="background:${c.hexCode}"></label></c:forEach></div>
      <h3>가격</h3>
      <div class="chips col"><c:forEach var="pr" items="${page.prices}" varStatus="st"><input type="checkbox" class="tg" id="pr${st.index}" name="price" value="${pr[0]}"${cond.price.contains(pr[0]) ? ' checked' : ''}><label for="pr${st.index}" class="chip">${pr[1]}</label></c:forEach></div>
      <h3>소재</h3>
      <div class="chips"><c:forEach var="m" items="${page.materials}" varStatus="st"><input type="checkbox" class="tg" id="mt${st.index}" name="material" value="${m.materialCode}"${cond.material.contains(m.materialCode) ? ' checked' : ''}><label for="mt${st.index}" class="chip"><c:out value="${m.materialName}"/></label></c:forEach></div>
      <div class="flt-btns"><button type="submit" class="btn blk sm">적용</button><c:if test="${cond.filtered}"><a class="btn sm" href="${ctx}${page.resetUrl}">초기화</a></c:if></div>
    </form>
  </aside>
  <section class="list-main">
    <div class="crumb"><a href="${ctx}/">HOME</a><c:forEach var="c" items="${page.path}"> › <a href="${ctx}/products?category=${c.categoryCode}"><c:out value="${c.categoryName}"/></a></c:forEach></div>
    <h1 class="pt"><c:out value="${page.title}"/> <small>${page.total}개 상품</small></h1>
    <div class="sortbar"><c:forEach var="l" items="${page.sortLinks}"><a href="${ctx}${l.url}" class="srt${l.on ? ' on' : ''}">${l.label}</a></c:forEach></div>
    <c:choose>
      <c:when test="${empty page.items}"><p class="empty">조건에 맞는 상품이 없습니다.</p></c:when>
      <c:otherwise><div class="grid g4"><c:forEach var="p" items="${page.items}"><%@ include file="/WEB-INF/views/common/product-card.jspf" %></c:forEach></div></c:otherwise>
    </c:choose>
    <c:if test="${not empty page.pageLinks}"><nav class="pager"><c:forEach var="l" items="${page.pageLinks}"><a href="${ctx}${l.url}"${l.on ? ' class="on"' : ''}>${l.label}</a></c:forEach></nav></c:if>
  </section>
</div>
<%@ include file="/WEB-INF/views/layout/footer.jspf" %>
