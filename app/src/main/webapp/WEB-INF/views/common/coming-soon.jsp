<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ include file="/WEB-INF/views/layout/taglibs.jspf" %>
<c:set var="pageTitle" value="${screenName}"/>
<%@ include file="/WEB-INF/views/layout/header.jspf" %>
<div class="wrap coming">
  <h1><c:out value="${screenName}"/> 화면은 아직 구현 전이에요</h1>
  <p>지금은 메인 · 상품 목록 · 상품 상세까지 만들었어요. 이 화면의 모양은 화면 시안에서 볼 수 있어요.</p>
  <div class="btns"><a class="btn" href="${ctx}/">메인으로</a><a class="btn blk" href="${mockupUrl}" target="_blank" rel="noopener">화면 시안 보기 ↗</a></div>
</div>
<%@ include file="/WEB-INF/views/layout/footer.jspf" %>
