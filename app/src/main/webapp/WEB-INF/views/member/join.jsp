<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ include file="/WEB-INF/views/layout/taglibs.jspf" %>
<c:set var="pageTitle" value="회원가입"/>
<%@ include file="/WEB-INF/views/layout/header.jspf" %>
<%-- 2~4단계는 한 화면: 단계 이동은 화면 시안처럼 라디오 + label(자바스크립트 없이), 오류가 나면 서버가 그 단계를 열어서 돌려줌 --%>
<style>
#js-2:checked ~ .wrap label[for="js-2"],
#js-3:checked ~ .wrap label[for="js-3"],
#js-4:checked ~ .wrap label[for="js-4"]{color:#111;border-color:#111}
#js-2:checked ~ .wrap .st-2,#js-3:checked ~ .wrap .st-3,#js-4:checked ~ .wrap .st-4{display:block}
</style>
<input type="radio" class="tg" name="js" id="js-2" ${step == 2 ? 'checked' : ''}><input type="radio" class="tg" name="js" id="js-3" ${step == 3 ? 'checked' : ''}><input type="radio" class="tg" name="js" id="js-4" ${step == 4 ? 'checked' : ''}>
<div class="wrap auth"><h1 class="pt c">JOIN</h1>
  <div class="jsteps"><span class="js done"><b>01</b>본인인증</span><label for="js-2" class="js" id="step2"><b>02</b>약관 동의</label><label for="js-3" class="js" id="step3"><b>03</b>정보 입력</label><label for="js-4" class="js"><b>04</b>취향 선택</label></div>

  <form action="${ctx}/join/form" method="post" id="joinForm">
    <%-- 02 약관 동의 --%>
    <section class="t-pane st-2"><h3>약관 동의</h3>
      <table class="tb kv"><tr><th>이름</th><td><c:out value="${idName}"/></td></tr><tr><th>휴대폰</th><td><c:out value="${idPhone}"/></td></tr><tr><th>생년월일 · 성별</th><td><c:out value="${idBirth}"/> · <c:out value="${idGender}"/></td></tr></table>
      <c:if test="${not empty errors.terms}"><div class="msg err"><c:out value="${errors.terms}"/></div></c:if>
      <div class="agree-all"><input type="checkbox" class="tg ckb" id="ta"><label for="ta" class="ck"></label><label for="ta"><b>전체 동의</b></label></div>
      <c:forEach var="t" items="${terms}" varStatus="st">
        <div class="agree"><input type="checkbox" class="tg ckb jt" id="jt${st.index}" ${t.termsType == 'MARKETING' ? 'data-marketing' : ''} ${t.isRequired == 'Y' ? 'data-required' : ''} name="terms" value="${t.termsType}" ${form.terms.contains(t.termsType) ? 'checked' : ''}><label for="jt${st.index}" class="ck"></label><label for="jt${st.index}">${t.isRequired == 'Y' ? '[필수]' : '[선택]'} <c:out value="${t.termsName}"/></label><details class="acc sm"><summary>보기</summary><p style="white-space:pre-line"><c:out value="${t.termsContent}"/></p></details></div>
      </c:forEach>
      <div class="sub-ch">마케팅 수신 채널
        <input type="checkbox" class="tg mk" id="mk1" name="smsMarketing" value="true" ${form.smsMarketing ? 'checked' : ''}><label for="mk1" class="chip">문자</label>
        <input type="checkbox" class="tg mk" id="mk2" name="emailMarketing" value="true" ${form.emailMarketing ? 'checked' : ''}><label for="mk2" class="chip">이메일</label>
        <input type="checkbox" class="tg mk" id="mk3" name="pushMarketing" value="true" ${form.pushMarketing ? 'checked' : ''}><label for="mk3" class="chip">앱 푸시</label>
        <input type="checkbox" class="tg mk" id="mk4" name="nightPushMarketing" value="true" ${form.nightPushMarketing ? 'checked' : ''}><label for="mk4" class="chip">야간(21~8시) 푸시</label>
      </div>
      <c:if test="${not empty errors.marketing}"><span class="err-t"><c:out value="${errors.marketing}"/></span></c:if>
      <p class="sub">마케팅 정보 수신에 동의하면 받을 채널을 하나 이상 골라 주세요. 야간 푸시는 앱 푸시를 켜야 고를 수 있습니다.</p>
      <span class="pwmsg" id="termsMsg"></span>
      <label for="js-3" class="btn blk full">다음</label>
    </section>

    <%-- 03 정보 입력 --%>
    <section class="t-pane st-3"><h3>정보 입력</h3>
      <div class="fl">아이디<div class="dup"><input class="in ${not empty errors.memberId ? 'bad' : ''}" name="memberId" value="<c:out value='${form.memberId}'/>" autocomplete="username"><button type="button" class="btn sm" data-check="memberId">중복 확인</button><small class="dupmsg"></small></div>
        <c:if test="${not empty errors.memberId}"><span class="err-t"><c:out value="${errors.memberId}"/></span></c:if>
        <small>영문 소문자로 시작, 영문 소문자·숫자 4~20자. 바꿀 수 없고 탈퇴 후에도 다시 쓸 수 없습니다.</small></div>
      <label class="fl">비밀번호<input class="in ${not empty errors.password ? 'bad' : ''}" type="password" name="password" autocomplete="new-password"><span class="pwmsg" id="pwRule"></span>
        <c:if test="${not empty errors.password}"><span class="err-t"><c:out value="${errors.password}"/></span></c:if>
        <small>8~20자, 영문·숫자·특수문자 중 2종류 이상, 아이디는 넣을 수 없습니다.</small></label>
      <label class="fl">비밀번호 확인<input class="in ${not empty errors.passwordConfirm ? 'bad' : ''}" type="password" name="passwordConfirm" autocomplete="new-password"><span class="pwmsg" id="pwSame"></span>
        <c:if test="${not empty errors.passwordConfirm}"><span class="err-t"><c:out value="${errors.passwordConfirm}"/></span></c:if></label>
      <div class="fl">이메일<div class="dup em">
          <input class="in ${not empty errors.email ? 'bad' : ''}" name="emailLocal" value="<c:out value='${form.emailLocal}'/>" maxlength="64" aria-label="이메일 아이디"><span class="at">@</span><input class="in ${not empty errors.email ? 'bad' : ''}" name="emailDomain" value="<c:out value='${form.emailDomain}'/>" maxlength="100" aria-label="이메일 도메인">
          <select class="in pick" id="emailPick" aria-label="이메일 도메인 고르기"><option value="">직접 입력</option><c:forEach var="d" items="naver.com,gmail.com,daum.net,hanmail.net,kakao.com,nate.com"><option ${form.emailDomain == d ? 'selected' : ''}>${d}</option></c:forEach></select>
          <button type="button" class="btn sm" data-check="email">중복 확인</button><small class="dupmsg"></small></div>
        <c:if test="${not empty errors.email}"><span class="err-t"><c:out value="${errors.email}"/></span></c:if>
        <small>대소문자를 구분하지 않고 확인합니다.</small></div>
      <div class="fl">닉네임<div class="dup"><input class="in ${not empty errors.nickname ? 'bad' : ''}" name="nickname" value="<c:out value='${form.nickname}'/>"><button type="button" class="btn sm" data-check="nickname">중복 확인</button><small class="dupmsg"></small></div>
        <c:if test="${not empty errors.nickname}"><span class="err-t"><c:out value="${errors.nickname}"/></span></c:if>
        <small>2~12자 한글·영문·숫자·_.</small></div>
      <c:if test="${not empty errors.joinChannel}"><div class="msg err"><c:out value="${errors.joinChannel}"/></div></c:if>
      <label for="js-4" class="btn blk full">다음</label><label for="js-2" class="btn full">이전</label>
    </section>

    <%-- 04 취향 선택 --%>
    <section class="t-pane st-4"><h3>어떤 스타일을 좋아하세요? <small>최대 ${maxStyles}개 · 건너뛰어도 됩니다</small></h3>
      <c:if test="${not empty errors.style}"><div class="msg err"><c:out value="${errors.style}"/></div></c:if>
      <p class="sty-count" id="styCount" data-max="${maxStyles}"></p>
      <div class="styles">
        <c:forEach var="s" items="${styles}" varStatus="st">
          <input type="checkbox" class="tg sy" id="sy${st.index}" name="styles" value="${s.styleCode}" ${form.styles.contains(s.styleCode) ? 'checked' : ''}><label for="sy${st.index}" class="sty"><b><c:out value="${s.styleName}"/></b><small><c:out value="${s.styleCode}"/></small></label>
        </c:forEach>
      </div>
      <button type="submit" class="btn blk full">가입 완료</button><label for="js-3" class="btn full">이전</label>
      <p class="sub">가입 완료를 누르면 약관·정보·취향을 한 번에 확인하고, 맞지 않는 칸이 있으면 그 단계로 돌아가 알려 줍니다.</p>
    </section>
  </form>
</div>
<script>
// 중복 확인 버튼: 서버에 물어보고 결과 문장을 칸 아래에 (응답은 "Y 또는 N" + 탭 + 문장)
document.querySelectorAll('[data-check]').forEach(function (btn) {
  btn.addEventListener('click', function () {
    var field = btn.dataset.check;
    var value = field === 'email' ? emailValue() : document.querySelector('[name="' + field + '"]').value;
    var out = btn.parentNode.querySelector('.dupmsg');
    fetch('${ctx}/join/check?field=' + field + '&value=' + encodeURIComponent(value))
      .then(function (r) { return r.text(); })
      .then(function (text) {
        var tab = text.indexOf('\t');
        out.textContent = text.substring(tab + 1);
        out.className = 'dupmsg on' + (text.charAt(0) === 'Y' ? '' : ' no');
      });
  });
});
// 이메일: 아이디 칸 @ 도메인 칸 (도메인은 목록에서 고르거나 직접 입력)
var emLocal = document.querySelector('[name="emailLocal"]'), emDomain = document.querySelector('[name="emailDomain"]'),
    emPick = document.getElementById('emailPick');
function emailValue() {
  var l = emLocal.value.trim(), d = emDomain.value.trim();
  return l && d ? l + '@' + d : '';
}
function pickChanged() {
  emDomain.readOnly = emPick.value !== '';
  if (emPick.value) emDomain.value = emPick.value;
}
emPick.addEventListener('change', function () { if (!emPick.value) emDomain.value = ''; pickChanged(); emDomain.focus(); });
emLocal.addEventListener('input', function () {
  // 아이디 칸에 @를 치거나 주소를 통째로 붙여 넣으면 @ 뒤를 도메인 칸으로
  var at = emLocal.value.indexOf('@');
  if (at < 0) return;
  emDomain.value = emLocal.value.substring(at + 1).replace(/@/g, '');
  emLocal.value = emLocal.value.substring(0, at);
  emPick.value = Array.prototype.some.call(emPick.options, function (o) { return o.value === emDomain.value; }) ? emDomain.value : '';
  pickChanged();
  // @를 직접 쳤으면 이어서 치는 글자가 도메인 칸으로 가게
  if (!emPick.value) { emDomain.focus(); emDomain.setSelectionRange(emDomain.value.length, emDomain.value.length); }
});
pickChanged();
// 이메일·아이디·닉네임을 고치면 앞서 확인한 결과는 지움
document.querySelectorAll('.dup input, .dup select').forEach(function (el) {
  ['input', 'change'].forEach(function (t) {
    el.addEventListener(t, function () { var m = el.closest('.dup').querySelector('.dupmsg'); m.className = 'dupmsg'; m.textContent = ''; });
  });
});

// 비밀번호: 입력하는 동안 규칙·일치 여부를 보여 주고, 맞지 않으면 다음 단계·가입 완료로 못 넘어감
// (규칙은 서버 MemberRules.passwordProblem과 같음, 서버가 한 번 더 검사)
var pw = document.querySelector('[name="password"]'), pw2 = document.querySelector('[name="passwordConfirm"]'),
    pwRule = document.getElementById('pwRule'), pwSame = document.getElementById('pwSame'),
    memberIdInput = document.querySelector('[name="memberId"]');
function passwordProblem(p, id) {
  if (p.length < 8 || p.length > 20) return '비밀번호는 8~20자로 입력해 주세요.';
  if (/[^\x21-\x7e]/.test(p)) return '비밀번호에는 공백·한글을 쓸 수 없습니다.';
  var kinds = (/[A-Za-z]/.test(p) ? 1 : 0) + (/[0-9]/.test(p) ? 1 : 0) + (/[^A-Za-z0-9]/.test(p) ? 1 : 0);
  if (kinds < 2) return '비밀번호는 영문·숫자·특수문자 중 2종류 이상을 섞어 주세요.';
  if (id && p.toLowerCase().indexOf(id.toLowerCase()) >= 0) return '비밀번호에 아이디를 넣을 수 없습니다.';
  return null;
}
function show(el, text, ok) { el.textContent = text; el.className = 'pwmsg on' + (ok ? ' ok' : ''); }
function checkPassword() {
  var rule = pw.value ? passwordProblem(pw.value, memberIdInput.value.trim()) : null;
  if (!pw.value) { pwRule.className = 'pwmsg'; } else if (rule) { show(pwRule, rule, false); } else { show(pwRule, '사용할 수 있는 비밀번호입니다.', true); }
  if (!pw2.value) { pwSame.className = 'pwmsg'; }
  else if (pw.value === pw2.value) { show(pwSame, '비밀번호가 일치합니다.', true); }
  else { show(pwSame, '비밀번호가 서로 다릅니다.', false); }
  pw.classList.toggle('bad', !!rule);
  pw2.classList.toggle('bad', !!pw2.value && pw.value !== pw2.value);
  if (!pw.value) return pw;
  if (rule) return pw;
  if (pw.value !== pw2.value) { if (!pw2.value) show(pwSame, '비밀번호를 한 번 더 입력해 주세요.', false); return pw2; }
  return null;
}
[pw, pw2, memberIdInput].forEach(function (el) { el.addEventListener('input', checkPassword); });
// 필수 약관: 빠진 것이 있으면 정보 입력·취향 선택·가입 완료로 못 넘어감
var termsMsg = document.getElementById('termsMsg');
function missingTerm() {
  return Array.prototype.find.call(document.querySelectorAll('.jt[data-required]'), function (c) { return !c.checked; }) || null;
}

// 단계를 넘어가는 곳에서 앞 단계를 확인: 문제가 있으면 그 단계를 열고 그 칸으로
function guard(target) {
  return function (e) {
    var term = missingTerm();
    if (term) {
      e.preventDefault();
      document.getElementById('js-2').checked = true;
      termsMsg.textContent = '필수 약관에 모두 동의해 주세요.';
      termsMsg.className = 'pwmsg on';
      term.focus();
      return;
    }
    if (target < 4) return;
    var bad = checkPassword();
    if (!bad) return;
    e.preventDefault();
    document.getElementById('js-3').checked = true;
    bad.focus();
  };
}
document.querySelectorAll('label[for="js-3"]').forEach(function (l) { l.addEventListener('click', guard(3)); });
document.querySelectorAll('label[for="js-4"]').forEach(function (l) { l.addEventListener('click', guard(4)); });
document.getElementById('joinForm').addEventListener('submit', guard(4));

// 단계 표시 ✓: 약관 = 필수 약관 모두 동의, 정보 입력 = 모든 칸을 채우고 비밀번호 규칙·일치 (취향은 선택이라 표시 없음)
function stepsChanged() {
  var termsOk = !missingTerm();
  if (termsOk) termsMsg.className = 'pwmsg';
  document.getElementById('step2').classList.toggle('done', termsOk);
  var filled = ['memberId', 'emailLocal', 'emailDomain', 'nickname'].every(function (n) {
    return document.querySelector('[name="' + n + '"]').value.trim() !== '';
  });
  var pwOk = pw.value !== '' && !passwordProblem(pw.value, memberIdInput.value.trim()) && pw.value === pw2.value;
  document.getElementById('step3').classList.toggle('done', filled && pwOk);
}
document.getElementById('joinForm').addEventListener('input', stepsChanged);
document.getElementById('joinForm').addEventListener('change', stepsChanged);

// 취향: 최대 개수까지만 고를 수 있고, 다 고르면 나머지는 흐리게 (서버도 다시 검사)
var styCount = document.getElementById('styCount'), maxStyles = parseInt(styCount.dataset.max, 10),
    styBoxes = document.querySelectorAll('.sy');
function stylesChanged(e) {
  var picked = Array.prototype.filter.call(styBoxes, function (c) { return c.checked; }).length;
  if (e && e.target.checked && picked > maxStyles) {
    e.target.checked = false;
    picked--;
    styCount.textContent = '스타일은 최대 ' + maxStyles + '개까지 고를 수 있습니다. 바꾸려면 고른 것을 먼저 풀어 주세요.';
    styCount.className = 'sty-count over';
  } else {
    styCount.textContent = picked + ' / ' + maxStyles + '개 선택';
    styCount.className = 'sty-count';
  }
  styBoxes.forEach(function (c) { c.classList.toggle('full', picked >= maxStyles && !c.checked); });
}
styBoxes.forEach(function (c) { c.addEventListener('change', stylesChanged); });
stylesChanged();

// 전체 동의 ↔ 약관 체크박스
var all = document.getElementById('ta');
var items = document.querySelectorAll('.jt');
function syncAll() { all.checked = Array.prototype.every.call(items, function (c) { return c.checked; }); }
all.addEventListener('change', function () {
  items.forEach(function (c) { c.checked = all.checked; });
  if (marketing) marketingChanged();
});
items.forEach(function (c) { c.addEventListener('change', syncAll); });

// 마케팅 정보 수신 동의 ↔ 수신 채널
//  · 동의를 체크하면 문자·이메일·앱 푸시를 켜고(야간 푸시는 따로 동의해야 해서 켜지 않음), 풀면 채널을 모두 끔
//  · 채널을 하나라도 고르면 동의를 체크하고, 채널을 다 끄면 동의도 풂
//  · 야간 푸시를 켜면 앱 푸시도 켜고, 앱 푸시를 끄면 야간 푸시도 끔
var marketing = document.querySelector('.jt[data-marketing]');
var sms = document.getElementById('mk1'), email = document.getElementById('mk2'),
    push = document.getElementById('mk3'), night = document.getElementById('mk4');
function marketingChanged() {
  if (marketing.checked) {
    if (!sms.checked && !email.checked && !push.checked) { sms.checked = email.checked = push.checked = true; }
  } else {
    sms.checked = email.checked = push.checked = night.checked = false;
  }
}
function channelChanged(e) {
  if (e.target === night && night.checked) push.checked = true;
  if (e.target === push && !push.checked) night.checked = false;
  marketing.checked = sms.checked || email.checked || push.checked;
  syncAll();
}
if (marketing) {
  marketing.addEventListener('change', marketingChanged);
  [sms, email, push, night].forEach(function (c) { c.addEventListener('change', channelChanged); });
}
syncAll();
stepsChanged();
</script>
<%@ include file="/WEB-INF/views/layout/footer.jspf" %>
