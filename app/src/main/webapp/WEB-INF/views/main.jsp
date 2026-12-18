<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ include file="/WEB-INF/views/layout/taglibs.jspf" %>
<c:set var="pageTitle" value="메인"/>
<%@ include file="/WEB-INF/views/layout/header.jspf" %>
<div class="wrap">
  <c:if test="${empty sessionScope.loginMember}">
    <div class="msg home-msg">회원가입과 로그인, 상품 목록·상세를 해 볼 수 있어요. 장바구니·주문은 아직 구현 전이에요. <a class="lnk" href="${ctx}/join">회원가입 ›</a></div>
  </c:if>
  <section class="sec"><h2>NEW ARRIVALS <small>판매 시작일시 최신 순</small><a class="more" href="${ctx}/products">더보기 ›</a></h2>
    <div class="grid g5"><c:forEach var="p" items="${newArrivals}"><%@ include file="/WEB-INF/views/common/product-card.jspf" %></c:forEach></div></section>
</div>
<%@ include file="/WEB-INF/views/layout/footer.jspf" %>
