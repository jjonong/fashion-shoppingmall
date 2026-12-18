<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ include file="/WEB-INF/views/layout/taglibs.jspf" %>
<c:set var="pageTitle" value="메인"/>
<%@ include file="/WEB-INF/views/layout/header.jspf" %>
<div class="wrap home">
  <h1>FASHION MALL</h1>
  <c:choose>
    <c:when test="${empty sessionScope.loginMember}">
      <p>메인 화면(상품)은 아직 구현 전이에요. 지금은 회원가입과 로그인을 해 볼 수 있어요.</p>
      <div class="btns"><a class="btn blk" href="${ctx}/join">회원가입</a><a class="btn" href="${ctx}/login">로그인</a></div>
    </c:when>
    <c:otherwise>
      <p><b><c:out value="${sessionScope.loginMember.nickname}"/></b>님, 로그인되었습니다. (아이디 <c:out value="${sessionScope.loginMember.memberId}"/> · 등급 <c:out value="${sessionScope.loginMember.gradeCode}"/>)</p>
      <p>메인 화면(상품)은 아직 구현 전이에요.</p>
    </c:otherwise>
  </c:choose>
</div>
<%@ include file="/WEB-INF/views/layout/footer.jspf" %>
