<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ include file="/WEB-INF/views/layout/taglibs.jspf" %>
<c:set var="pageTitle" value="로그인"/>
<%@ include file="/WEB-INF/views/layout/header.jspf" %>
<div class="wrap auth"><h1 class="pt c">LOGIN</h1>
  <div class="auth-tabs"><span class="at" style="border-bottom:2px solid #111;color:#111">회원 로그인</span></div>
  <c:if test="${not empty joined}"><div class="msg"><b><c:out value="${joined}"/></b>님, 가입을 환영합니다. 로그인해 주세요.</div></c:if>
  <c:if test="${not empty error}"><div class="msg err"><c:out value="${error}"/></div></c:if>
  <form action="${ctx}/login" method="post">
    <c:if test="${not empty redirect}"><input type="hidden" name="redirect" value="<c:out value='${redirect}'/>"></c:if>
    <input class="in" name="memberId" placeholder="아이디 (영문 소문자·숫자 4~20자)" value="<c:out value='${memberId}'/>" autocomplete="username" ${empty memberId ? 'autofocus' : ''}>
    <input class="in" type="password" name="password" placeholder="비밀번호" autocomplete="current-password" ${empty memberId ? '' : 'autofocus'}>
    <button type="submit" class="btn blk full">로그인</button>
    <a class="btn full" href="${ctx}/join">회원가입</a>
    <p class="sub">5회 연속 틀리면 30분 동안 잠깁니다. 로그인 시도는 성공·실패 모두 로그인 기록에 3개월 보관합니다.</p>
  </form>
</div>
<%@ include file="/WEB-INF/views/layout/footer.jspf" %>
