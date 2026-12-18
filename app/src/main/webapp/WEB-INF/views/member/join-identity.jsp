<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ include file="/WEB-INF/views/layout/taglibs.jspf" %>
<c:set var="pageTitle" value="회원가입"/>
<%@ include file="/WEB-INF/views/layout/header.jspf" %>
<div class="wrap auth"><h1 class="pt c">JOIN</h1>
  <div class="jsteps"><span class="js done"><b>01</b>본인인증</span><span class="js"><b>02</b>약관 동의</span><span class="js"><b>03</b>정보 입력</span><span class="js"><b>04</b>취향 선택</span></div>
  <section>
    <h3>휴대폰 본인인증</h3>
    <p class="sub">가입은 본인인증이 필수입니다. 이름·휴대폰·생년월일·성별은 인증 결과로 채워지고 뒤 단계에서 고칠 수 없습니다. 만 14세 미만은 가입할 수 없습니다.</p>
    <p class="demo-note"><b>연습용 본인인증</b> · 실제 서비스는 PASS 같은 본인확인기관 화면에서 인증하지만, 계약이 필요해서 지금은 직접 입력하면 인증된 것으로 봅니다. 같은 이름·생년월일·휴대폰으로는 한 번만 가입할 수 있습니다.</p>
    <c:if test="${not empty error}"><div class="msg err"><c:out value="${error}"/></div></c:if>
    <form class="idt-in" action="${ctx}/join/identity" method="post">
      <label class="fl">이름<input class="in" name="name" value="<c:out value='${name}'/>" placeholder="실명" autofocus></label>
      <label class="fl">휴대폰 번호<input class="in" name="phone" value="<c:out value='${phone}'/>" placeholder="010-1234-5678" inputmode="tel"></label>
      <label class="fl">생년월일<input class="in" type="date" name="birthDate" value="<c:out value='${birthDate}'/>"></label>
      <div class="fl">성별
        <div class="gd"><label><input type="radio" name="gender" value="F" ${gender == 'F' ? 'checked' : ''}> 여</label><label><input type="radio" name="gender" value="M" ${gender == 'M' ? 'checked' : ''}> 남</label></div>
      </div>
      <button type="submit" class="btn blk full">본인인증 하고 다음</button>
    </form>
  </section>
</div>
<%@ include file="/WEB-INF/views/layout/footer.jspf" %>
