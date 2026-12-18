<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ include file="/WEB-INF/views/layout/taglibs.jspf" %>
<c:set var="pageTitle" value="회원가입"/>
<%@ include file="/WEB-INF/views/layout/header.jspf" %>
<div class="wrap auth"><h1 class="pt c">JOIN</h1>
  <div class="jsteps"><span class="js on"><b>01</b>본인인증</span><span class="js"><b>02</b>약관 동의</span><span class="js"><b>03</b>정보 입력</span><span class="js"><b>04</b>취향 선택</span></div>
  <section>
    <h3>휴대폰 본인인증</h3>
    <p class="sub">가입은 본인인증이 필수입니다. 이름·휴대폰·생년월일·성별은 인증 결과로 채워지고 뒤 단계에서 고칠 수 없습니다. 만 14세 미만은 가입할 수 없습니다.</p>
    <p class="sub">이름·생년월일·성별·통신사·휴대폰 번호를 입력하고 인증번호를 받아 주세요. 인증번호를 받은 뒤 정보를 바꾸면 다시 받아야 합니다.</p>
    <p class="demo-note"><b>연습용 본인인증</b> · 실제 서비스는 PASS 같은 본인확인기관 화면에서 인증하지만, 계약이 필요해서 지금은 직접 입력합니다. 인증번호도 문자 대신 이 화면에 보여 줍니다. 같은 이름·생년월일·휴대폰으로는 한 번만 가입할 수 있습니다.</p>
    <c:if test="${not empty error}"><div class="msg err"><c:out value="${error}"/></div></c:if>
    <c:if test="${not empty notice and empty error}"><div class="msg"><c:out value="${notice}"/></div></c:if>
    <form class="idt-in" action="${ctx}/join/identity" method="post">
      <%-- 입력 칸에서 Enter를 누르면 [인증번호 받기]가 아니라 [다음]이 눌리게 맨 앞에 둔 기본 버튼 --%>
      <button type="submit" name="action" value="verify" class="enter-default" tabindex="-1" aria-hidden="true"></button>
      <label class="fl">이름<input class="in" name="name" value="<c:out value='${name}'/>" placeholder="실명" maxlength="20" autocomplete="name" ${empty name ? 'autofocus' : ''}></label>
      <label class="fl">생년월일<input class="in" type="date" name="birthDate" value="<c:out value='${birthDate}'/>" min="${birthMin}" max="${today}"></label>
      <div class="fl">성별
        <div class="gender"><label><input type="radio" name="gender" value="F" ${gender == 'F' ? 'checked' : ''}> 여</label><label><input type="radio" name="gender" value="M" ${gender == 'M' ? 'checked' : ''}> 남</label></div>
      </div>
      <div class="fl">휴대폰 번호
        <div class="ph">
          <select class="in carrier" name="carrier" aria-label="통신사"><option value="">통신사</option><c:forEach var="c" items="${carriers}"><option value="${c.key}" ${carrier == c.key ? 'selected' : ''}><c:out value="${c.value}"/></option></c:forEach></select>
          <input class="in num" name="phone1" value="<c:out value='${empty phone1 ? "010" : phone1}'/>" maxlength="3" inputmode="numeric" pattern="01[016789]" title="010" aria-label="휴대폰 번호 앞 3자리">
          <span>-</span>
          <input class="in num" name="phone2" value="<c:out value='${phone2}'/>" maxlength="4" inputmode="numeric" pattern="[0-9]{3,4}" title="숫자 3~4자리" aria-label="휴대폰 번호 가운데 4자리">
          <span>-</span>
          <input class="in num" name="phone3" value="<c:out value='${phone3}'/>" maxlength="4" inputmode="numeric" pattern="[0-9]{4}" title="숫자 4자리" aria-label="휴대폰 번호 끝 4자리">
          <button type="submit" name="action" value="send" class="btn sm" formnovalidate>${smsSent ? '다시 받기' : '인증번호 받기'}</button>
        </div>
      </div>
      <c:if test="${smsSent}">
        <div class="fl">인증번호
          <div class="ph">
            <input class="in num code" name="smsCode" maxlength="6" inputmode="numeric" pattern="[0-9]{6}" title="숫자 6자리" placeholder="6자리" autocomplete="one-time-code" autofocus>
            <span class="timer" data-left="${smsLeftSeconds}"></span>
          </div>
          <small class="demo-code">연습용 인증번호 <b><c:out value="${demoCode}"/></b> (실제 서비스는 문자로 받습니다)</small>
        </div>
      </c:if>
      <button type="submit" name="action" value="verify" class="btn blk full">본인인증 하고 다음</button>
    </form>
  </section>
</div>
<script>
(function () {
  // 휴대폰·인증번호 칸: 숫자만, 칸이 차면 다음 칸으로
  var nums = document.querySelectorAll('.idt-in .num');
  nums.forEach(function (el, i) {
    el.addEventListener('input', function () {
      el.value = el.value.replace(/[^0-9]/g, '');
      var next = nums[i + 1];
      if (el.value.length >= el.maxLength && next && el.name.indexOf('phone') === 0 && next.name.indexOf('phone') === 0) next.focus();
    });
  });
  // 인증번호 남은 시간
  var t = document.querySelector('.idt-in .timer');
  if (t) {
    var left = parseInt(t.dataset.left, 10);
    var tick = function () {
      if (left <= 0) { t.textContent = '시간 초과'; t.classList.add('over'); return; }
      t.textContent = Math.floor(left / 60) + ':' + String(left % 60).padStart(2, '0');
      left--; setTimeout(tick, 1000);
    };
    tick();
  }
})();
</script>
<%@ include file="/WEB-INF/views/layout/footer.jspf" %>
