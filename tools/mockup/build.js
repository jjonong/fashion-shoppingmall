// 화면 시안 생성 (docs/mockup): docs/seed 기초 데이터 + Unsplash 사진(핫링크) + HTML·CSS만으로 동작. 실행: node tools/mockup/build.js
const fs = require('fs');
const ROOT = require('path').join(__dirname, '../../').replace(/\\/g, '/');
const OUT = ROOT + 'docs/mockup/';
fs.mkdirSync(OUT, { recursive: true });
const T = {};
for (const f of fs.readdirSync(ROOT + 'docs/seed')) Object.assign(T, JSON.parse(fs.readFileSync(ROOT + 'docs/seed/' + f, 'utf8')).tables);

const esc = (s) => String(s ?? '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
const won = (n) => Number(n).toLocaleString('ko-KR');
const by = (t, f) => (T[t] || []).filter(f);
const one = (t, f) => (T[t] || []).find(f);
const brandOf = (id) => one('brand', (b) => b.brand_id === id);
const statOf = (pc) => one('product_stat', (s) => s.product_code === pc) || {};
const colorsOf = (pc) => by('product_color', (c) => c.product_code === pc).sort((a, b) => a.sort_order - b.sort_order);
const hexOf = (code) => (one('product_std_color', (c) => c.color_code === code) || {}).hex_code || '#cccccc';
const rate = (p) => Math.round(((p.list_price - p.sale_price) / p.list_price) * 100);
const cat = (code) => one('product_category', (c) => c.category_code === code) || {};
const TODAY = '2026-12-03', TODAY30 = '2027-01-02'; // 시안 기준일(소멸 예정 포인트 계산)
const visible = T.product.filter((p) => p.inspect_status === 'APPROVED' && p.status === 'ACTIVE');

// ---------- 사진 (Unsplash, 작가 표기) ----------
const U = (id, who) => ({ id, who });
const PHOTO = {
  '1000123': [U('1637499948395-9b4bb51c76a2', 'Adele Shafiee'), U('1762605135012-56a59a059e60', 'Mina Rad'), U('1539533113208-f6df8cc8b543', 'Bundo Kim')],
  '1000124': [U('1773747310674-b42a55d72003', 'Yuliia Pakhomova')],
  '1000125': [U('1616065297556-f05bc00c9a3e', 'Olga Zhuravleva')],
  '1000126': [U('1556630184-066f7ac4e15f', 'Vanessa Rauer')],
  '1000401': [U('1789110853687-71692f0e86be', 'engin akyurt')],
  '1000402': [U('1790502041531-5ee783ba1344', 'McFollis')],
  '1000403': [U('1780396378407-07411c56389c', 'Rodrigo Rodrigues')],
  '1000201': [U('1780824947013-dc7e01284025', 'Jordan Hou')],
  '1000202': [U('1788029011405-b7e732ed6b44', 'Maxim Tolchinskiy')],
  '1000501': [U('1788478963160-1c38139e2932', 'Lachlan Rennie')],
  '1000502': [U('1608256246200-53e635b5b65f', 'Zac Wolff')],
  '1000301': [U('1705909237050-7a7625b47fac', 'Mobina Ghazazani')],
  '1000302': [U('1677182820164-98dab74d6fa7', 'Yves Cedric Schulze')],
  '1000601': [U('1624687943971-e86af76d57de', 'Ugluk Potroshitel')],
};
const HERO = [U('1765100935321-2c85dad6b6e6', 'Navid Abedi'), U('1676716105765-e19fe6a01851', 'Amir Asghari'), U('1704967569554-d0f47e76c420', 'Samanta Sokolova')];
const BANNER = U('1770910195240-ddec777b77f6', 'Adrien Olichon');
const REVIEW = U('1608635680046-aebf91c1a9c8', 'iam_os');
const src = (u, w, h) => `https://images.unsplash.com/photo-${u.id}?auto=format&fit=crop&q=75&w=${w}${h ? `&h=${h}` : ''}`;
let credits = new Set();
const img = (u, w, h, alt, bg = '#eeeeee', cls = '') => { credits.add(u.who); return `<div class="im ${cls}" style="background:${bg}"><img src="${src(u, w, h)}" alt="${esc(alt)}" loading="lazy"></div>`; };
const pimg = (p, w = 600, h = 800, k = 0, cls = '') => img((PHOTO[p.product_code] || [])[k] || PHOTO[p.product_code][0], w, h, p.product_name, hexOf(colorsOf(p.product_code)[0]?.color_code), cls);

// 상세 본문(상품 상세 detail_html) 그리기: <img>는 그 상품 시안 사진으로 바꾸고, 글은 허용 태그(p·h3·b·strong·br)만 살림(서버 저장 때 거르는 것과 같은 기준)
const detailView = (html, pc, w) => { const ph = PHOTO[pc] || []; let k = 0; return html.split(/(<img [^>]*>)/).map((s) => (s.startsWith('<img') ? img(ph[(1 + k++) % ph.length], w, Math.round(w * 1.25), '상세 이미지', '#eee', 'det') : esc(s).replace(/&lt;(\/?)(p|h3|b|strong|br)&gt;/g, '<$1$2>'))).join(''); };

// 찜 버튼(체크박스 + 라벨, 누르면 채워진 하트)
let likeSeq = 0;
const like = (n, cls = '') => { const id = `lk${++likeSeq}`; return `<input type="checkbox" class="tg" id="${id}"><label for="${id}" class="like ${cls}" title="찜"><i></i>${n != null ? `<span>${n}</span>` : ''}</label>`; };

const card = (p, extra = '') => {
  const b = brandOf(p.brand_id), s = statOf(p.product_code), c2 = cat(cat(p.category_code).parent_code);
  const st = s.review_count ? `★ ${Number(s.rating_avg).toFixed(1)} (${s.review_count})` : '';
  const ord = { n: -Date.parse(p.sale_started_at.replace(' ', 'T')) / 1e8 | 0, l: -(s.like_count || 0) * 1000 - Math.round(p.sale_price / 1000), pa: Math.round(p.sale_price / 1000), pd: -Math.round(p.sale_price / 1000), r: -(s.review_count || 0) * 100 - (s.rating_sum || 0) };
  return `<div class="card" data-g="${p.gender}" data-c1="${cat(c2.parent_code).category_code || c2.category_code}" data-c2="${c2.category_code}" data-c3="${p.category_code}" style="--o-n:${ord.n};--o-l:${ord.l};--o-pa:${ord.pa};--o-pd:${ord.pd};--o-r:${ord.r}" ${extra}>
    <a href="product.html">${pimg(p)}</a>${like(null, 'on-img')}
    <a href="product.html"><div class="c-brand">${esc(b.brand_name_en)}</div><div class="c-name">${esc(p.product_name)}</div>
    <div class="c-price">${rate(p) ? `<b class="rate">${rate(p)}%</b>` : ''}<b>${won(p.sale_price)}</b>${p.list_price > p.sale_price ? `<s>${won(p.list_price)}</s>` : ''}</div>
    <div class="c-meta">${p.is_exclusive === 'Y' ? '<span class="tag">단독</span>' : ''}${st}${s.like_count ? `${st ? ' · ' : ''}♡ ${s.like_count}` : ''}</div></a>
  </div>`;
};
// 라디오 묶음: 숨긴 input + 보이는 label (label은 다른 곳에 둘 수 있게 따로 반환)
const radios = (name, items, checked = 0) => items.map(([v], i) => `<input type="radio" class="tg" name="${name}" id="${name}-${v}"${i === checked ? ' checked' : ''}>`).join('');
const rlabels = (name, items, cls = 'chip') => items.map(([v, label]) => `<label for="${name}-${v}" class="${cls}">${label}</label>`).join('');
// 선택된 라벨 강조 CSS
const onCss = (name, items, scope = '') => items.map(([v]) => `#${name}-${v}:checked ~ ${scope} label[for="${name}-${v}"]`).join(',\n');

const CUST = [['index.html', '메인'], ['list.html', '상품 목록'], ['product.html', '상품 상세'], ['cart.html', '장바구니'], ['order.html', '주문서'], ['complete.html', '주문 완료'], ['mypage-order.html', '주문 상세'], ['brand.html', '브랜드관'], ['login.html', '로그인'], ['join.html', '회원가입'], ['mypage-orders.html', '주문 내역'], ['claim.html', '반품 신청'], ['review-write.html', '리뷰 쓰기'], ['mypage-benefit.html', '찜·쿠폰·포인트'], ['mypage-info.html', '회원 정보'], ['brands.html', '브랜드 목록'], ['search.html', '검색']];
const PART = [['partner-index.html', '대시보드'], ['partner-products.html', '상품 관리'], ['partner-product-new.html', '상품 등록'], ['partner-product-edit.html', '상품 수정'], ['partner-orders.html', '주문·출고'], ['partner-claims.html', '반품·교환'], ['partner-reviews.html', '리뷰'], ['partner-settlement.html', '정산']];
const demoBar = (file) => `<div class="demo-bar"><div class="db-r"><b>고객 화면</b>${CUST.map(([f, n]) => `<a href="${f}"${f === file ? ' class="on"' : ''}>${n}</a>`).join('')}<span class="demo-note">HTML·CSS만(자바스크립트 없음) · 기초 데이터 그대로 · 사진 Unsplash</span></div><div class="db-r"><b>브랜드 관리자</b>${PART.map(([f, n]) => `<a href="${f}"${f === file ? ' class="on"' : ''}>${n}</a>`).join('')}</div></div>`;
const page = (file, title, body, tables, css = '') => {

  const who = [...credits];
  credits = new Set();
  fs.writeFileSync(OUT + file, `<!doctype html>
<html lang="ko"><head><meta charset="utf-8"><meta name="viewport" content="width=1920">
<title>${esc(title)} · FASHION MALL 화면 시안</title><link rel="stylesheet" href="style.css">${css ? `<style>\n${css}\n</style>` : ''}</head>
<body>
${demoBar(file)}
<header class="hd"><div class="wrap hd-in">
  <a class="logo" href="index.html">FASHION MALL</a>
  <nav class="gnb"><a href="list.html">WOMEN</a><a href="list.html">MEN</a><a href="list.html">NEW</a><a href="list.html">BEST</a><a href="brands.html">BRAND</a><a href="list.html">EXCLUSIVE</a></nav>
  <div class="hd-r"><label class="search"><input type="search" placeholder="브랜드, 상품을 검색하세요"></label><a href="search.html">검색</a><a href="login.html">로그인</a><a href="mypage-orders.html">MY</a><a href="mypage-benefit.html">찜</a><a href="cart.html">장바구니 <b>3</b></a></div>
</div></header>
<main>${body}</main>
<footer class="ft"><div class="wrap">
  <div class="ft-tables"><b>이 화면이 쓰는 테이블</b> ${tables.map((t) => `<code>${t}</code>`).join(' ')}</div>
  ${who.length ? `<p class="credit">사진: <a href="https://unsplash.com" target="_blank" rel="noopener">Unsplash</a> — ${who.map(esc).join(', ')} (Unsplash License)</p>` : ''}
  <p>(주)패션몰 · 통신판매중개자로서 상품·거래 정보와 거래에 대한 책임은 각 판매자(입점사)에게 있습니다. · 포트폴리오용 가상 쇼핑몰</p>
</div></footer>
</body></html>`);
};

// ---------- 1. 메인: 배너 슬라이드(라디오), BEST 카테고리 탭(라디오 필터) ----------
{
  const newest = [...visible].sort((a, b) => (a.sale_started_at < b.sale_started_at ? 1 : -1)).slice(0, 5);
  const best = [...visible].sort((a, b) => (statOf(b.product_code).like_count || 0) - (statOf(a.product_code).like_count || 0) || b.sale_price - a.sale_price);
  const brands = [...T.brand].sort((a, b) => b.like_count - a.like_count);
  // 메인 슬라이드 = 브랜드관 배너 이미지가 있는 브랜드(찜 수 순 3곳): 브랜드 영문명·유형·소개만 씀(배너·기획전 표는 없음)
  const slides = brands.filter((b) => b.banner_image_url).slice(0, 3).map((b, i) => [String(i + 1), { DESIGNER: 'DESIGNER BRAND', OWN: 'OWN BRAND', IMPORT: 'IMPORT BRAND' }[b.brand_type], b.brand_name_en, b.description]);
  const tabs = [['all', '전체'], ['CLOTHING', '의류'], ['SHOES', '신발'], ['BAG', '가방']];
  const css = `${slides.map(([v], i) => `#hs-${v}:checked ~ .hero .slides{transform:translateX(-${i * 100}%)}`).join('\n')}
${onCss('hs', slides, '.hero')}{background:#fff}
${onCss('bt', tabs, '.wrap')}{background:#111;color:#fff;border-color:#111}
${tabs.slice(1).map(([v]) => `#bt-${v}:checked ~ .wrap .best .card:not([data-c1="${v}"]){display:none}`).join('\n')}`;
  page('index.html', '메인', `${radios('hs', slides)}${radios('bt', tabs)}
  <section class="hero"><div class="slides">${slides.map(([v, k, h, s], i) => `<div class="slide">${img(HERO[i], 1920, 720, h, '#2b2b2b', 'hero-im')}<div class="hero-tx"><p>${k}</p><h1>${h}</h1><span>${esc(s)}</span><a href="brand.html" class="btn wht">브랜드관 보기</a></div></div>`).join('')}</div>
    <div class="dots">${rlabels('hs', slides.map(([v]) => [v, '']), 'dot')}</div></section>
  <div class="wrap">
    <section class="sec"><h2>NEW ARRIVALS <small>판매 시작일시 최신 순</small><a class="more" href="list.html">더보기 ›</a></h2><div class="grid g5">${newest.map((p) => card(p)).join('')}</div></section>
    <section class="sec best"><h2>BEST <small>찜 수 순 (상품 집계)</small></h2><div class="tabs-r">${rlabels('bt', tabs)}</div><div class="grid g5">${best.map((p, i) => card(p, `data-rank="${i + 1}"`)).join('')}</div></section>
    <section class="sec"><h2>BRANDS <small>브랜드 찜 수 순</small><a class="more" href="brands.html">전체 브랜드 ›</a></h2><div class="brands">${brands.map((b) => `<div class="brand-tile"><a href="brand.html"><b>${esc(b.brand_name_en)}</b><span>${esc(b.brand_name_ko)}</span></a>${like(b.like_count)}</div>`).join('')}</div></section>
  </div>`, ['product', 'product_stat', 'product_category', 'product_color', 'brand'], css);
}

// ---------- 2. 상품 목록: 성별·카테고리 필터, 정렬 (라디오 + CSS) ----------
{
  const leaves = new Set();
  const kids = (code) => by('product_category', (c) => (c.parent_code || null) === code);
  const walk = (code) => { const ch = kids(code); if (!ch.length) leaves.add(code); ch.forEach((c) => walk(c.category_code)); };
  walk('CLOTHING');
  const list = visible.filter((p) => leaves.has(p.category_code)).sort((a, b) => (a.sale_started_at < b.sale_started_at ? 1 : -1));
  const g = [['all', '전체'], ['WOMEN', 'WOMEN'], ['MEN', 'MEN']];
  const c2 = [['all', '전체'], ...kids('CLOTHING').map((c) => [c.category_code, c.category_name])];
  const so = [['n', '신상품순'], ['l', '인기순'], ['pa', '낮은 가격순'], ['pd', '높은 가격순'], ['r', '리뷰 많은순']];
  const css = `${onCss('g', g, '.list')},${onCss('c2', c2, '.list')}{background:#111;color:#fff;border-color:#111}
${onCss('so', so, '.list')}{color:#111;font-weight:700}
#g-WOMEN:checked ~ .list .card:not([data-g="WOMEN"]):not([data-g="UNISEX"]),#g-MEN:checked ~ .list .card:not([data-g="MEN"]):not([data-g="UNISEX"]){display:none}
${c2.slice(1).map(([v]) => `#c2-${v}:checked ~ .list .card:not([data-c2="${v}"]){display:none}`).join('\n')}
${so.map(([v]) => `#so-${v}:checked ~ .list .card{order:var(--o-${v})}`).join('\n')}`;
  const colors = T.product_std_color.slice(0, 12);
  page('list.html', '상품 목록', `${radios('g', g)}${radios('c2', c2)}${radios('so', so)}
  <div class="wrap list">
    <aside class="lnb"><h3>CATEGORY</h3><div class="chips col">${rlabels('c2', c2)}</div>
      <h3>성별</h3><div class="chips">${rlabels('g', g)}</div>
      <h3>색상</h3><div class="sw">${colors.map((c, i) => `<input type="checkbox" class="tg" id="sw${i}"><label for="sw${i}" title="${esc(c.color_name)}" style="background:${c.hex_code}"></label>`).join('')}</div>
      <h3>가격</h3><div class="chips col">${['~ 50,000', '50,000 ~ 100,000', '100,000 ~ 300,000', '300,000 ~'].map((t, i) => `<input type="checkbox" class="tg" id="pr${i}"><label for="pr${i}" class="chip">${t}</label>`).join('')}</div>
      <h3>소재</h3><div class="chips">${T.product_std_material.slice(0, 6).map((m, i) => `<input type="checkbox" class="tg" id="mt${i}"><label for="mt${i}" class="chip">${esc(m.material_name)}</label>`).join('')}</div>
      <p class="sub">색상·가격·소재는 누르면 선택만 표시(거르기는 서버 검색).</p>
    </aside>
    <section class="list-main"><div class="crumb">HOME › 의류</div>
      <h1 class="pt">의류 <small>${list.length}개 상품</small></h1>
      <div class="sortbar">${rlabels('so', so, 'srt')}</div>
      <div class="grid g4">${list.map((p) => card(p)).join('')}</div>
    </section></div>`, ['product_category', 'product', 'product_stat', 'product_color', 'product_std_color', 'product_std_material', 'brand'], css);
}

// ---------- 3. 상품 상세 ----------
const P = T.product.find((p) => p.product_code === '1000123');
{
  const b = brandOf(P.brand_id), s = statOf(P.product_code), seller = one('seller', (x) => x.seller_id === b.seller_id);
  const pol = one('brand_shipping_policy', (x) => x.brand_id === b.brand_id);
  const cols = colorsOf(P.product_code);
  const sizes = by('product_size', (x) => x.product_code === P.product_code).sort((a, c) => a.sort_order - c.sort_order);
  const opts = by('product_option', (x) => x.product_code === P.product_code);
  const stock = (cn, sn) => { const o = opts.find((x) => x.color_no === cn && x.size_no === sn); return (one('product_option_stock', (x) => x.product_code === P.product_code && x.option_no === o.option_no) || {}).stock_qty; };
  const meas = by('product_size_measure', (x) => x.product_code === P.product_code);
  const items = [...new Set(meas.map((m) => m.measure_item_code))].map((c) => one('product_measure_item', (x) => x.measure_item_code === c)).sort((a, c) => a.sort_order - c.sort_order);
  const mats = by('product_material', (x) => x.product_code === P.product_code).sort((a, c) => a.sort_order - c.sort_order);
  const part = { OUTER: '겉감', LINING: '안감', FILLING: '충전재', UPPER: '갑피', SOLE: '밑창' };
  const cares = by('product_care', (x) => x.product_code === P.product_code).map((c) => one('product_std_care', (x) => x.care_code === c.care_code));
  const nt = one('product_notice', (x) => x.product_code === P.product_code);
  const rv = by('product_review', (x) => x.product_code === P.product_code && x.status === 'ACTIVE').sort((a, c) => (a.created_at < c.created_at ? 1 : -1));
  const fit = { SMALL: '작아요', TRUE_TO_SIZE: '정사이즈', LARGE: '커요' };
  // 리뷰 거르기: 포토 리뷰 = 포토 리뷰 여부, 나와 비슷한 체형 = 로그인 회원(jiwoo01) 체형 기준 키·몸무게 ±3(앱 설정), 체형 공개 리뷰만
  const me = one('member_body', (x) => x.member_id === 'jiwoo01'), SIM = 3;
  const isSim = (r) => r.is_body_public === 'Y' && r.height_cm != null && r.weight_kg != null && Math.abs(r.height_cm - me.height_cm) <= SIM && Math.abs(r.weight_kg - me.weight_kg) <= SIM;
  const combos = [[0, 0], [1, 0], [0, 1], [1, 1]].map(([ph, sm], k) => ({ k, ph, sm, n: rv.filter((r) => (!ph || r.is_photo_review === 'Y') && (!sm || isSim(r))).length }));
  const onSel = (c) => `#rvf-ph:${c.ph ? 'checked' : 'not(:checked)'} ~ #rvf-sim:${c.sm ? 'checked' : 'not(:checked)'} ~ .wrap`;
  const RVPOOL = [REVIEW, ...PHOTO[P.product_code]];
  const total = (s.size_small_count || 0) + (s.size_true_count || 0) + (s.size_large_count || 0) || 1;
  const bizNo = seller.biz_reg_no.replace(/(\d{3})(\d{2})(\d{5})/, '$1-$2-$3');
  const ph = PHOTO[P.product_code];
  // 로그인 회원(jiwoo01) 등급 적립률, 이 상품에 쓸 수 있는 쿠폰(쿠폰 적용 대상: 카테고리 하위 포함·제외 우선)
  const g0 = one('member_grade', (g) => g.grade_code === T.member_account.find((m) => m.member_id === 'jiwoo01').grade_code);
  const anc = []; for (let c = P.category_code; c; c = cat(c).parent_code) anc.push(c);
  const hit = (t) => anc.includes(t.category_code) || t.product_code === P.product_code;
  const pcp = T.coupon.filter((c) => c.status === 'ACTIVE' && (!c.issue_start_at || c.issue_start_at <= TODAY) && (!c.issue_end_at || c.issue_end_at >= TODAY) && c.coupon_type === 'PRODUCT' && (!c.brand_id || c.brand_id === P.brand_id) && (() => { const tg = by('coupon_target', (t) => t.coupon_code === c.coupon_code); return !tg.some((t) => t.is_excluded === 'Y' && hit(t)) && (!tg.some((t) => t.is_excluded === 'N') || tg.some((t) => t.is_excluded === 'N' && hit(t))); })());
  const ccp = T.coupon.filter((c) => c.status === 'ACTIVE' && (!c.issue_start_at || c.issue_start_at <= TODAY) && (!c.issue_end_at || c.issue_end_at >= TODAY) && c.coupon_type === 'CART' && c.issue_type === 'DOWNLOAD');
  const gl = ph.map((u, i) => [String(i + 1)]);
  const cr = cols.map((c) => [String(c.color_no), c.brand_color_name]);
  const sr = sizes.map((z) => [String(z.size_no), z.size_label]);
  const css = `${gl.map(([v], i) => `#gl-${v}:checked ~ .wrap .pd-main .im:nth-child(${i + 1}){display:block}`).join('\n')}
${onCss('gl', gl, '.wrap')}{outline:2px solid #111;outline-offset:-2px}
${onCss('cl', cr, '.wrap')}{border-color:#111;box-shadow:inset 0 0 0 1px #111}
${onCss('sz', sr, '.wrap')}{background:#111;color:#fff;border-color:#111}
${cr.map(([v]) => `#cl-${v}:checked ~ .wrap .v-cl-${v}`).join(',')},${sr.map(([v]) => `#sz-${v}:checked ~ .wrap .v-sz-${v}`).join(',')}{display:inline}
${cr.map(([v]) => sr.map(([z]) => `#cl-${v}:checked ~ #sz-${z}:checked ~ .wrap .v-st-${v}-${z}`).join(',')).join(',')}{display:inline}
#rvf-ph:checked ~ .wrap label[for="rvf-ph"],#rvf-sim:checked ~ .wrap label[for="rvf-sim"]{background:#111;color:#fff;border-color:#111}
#rvf-ph:checked ~ .wrap .rv:not(.ph),#rvf-sim:checked ~ .wrap .rv:not(.sim){display:none}
#rvf-sim:checked ~ .wrap .rv-simnote{display:block}
${combos.map((c) => `${onSel(c)} .rv-c${c.k}`).join(',')}{display:inline}
${combos.some((c) => !c.n) ? `${combos.filter((c) => !c.n).map((c) => `${onSel(c)} .rv-none`).join(',')}{display:block}` : ''}`;
  page('product.html', '상품 상세', `${radios('gl', gl)}${radios('cl', cr)}${radios('sz', sr, 1)}<input type="checkbox" class="tg" id="rvf-ph"><input type="checkbox" class="tg" id="rvf-sim">
  <div class="wrap"><div class="crumb">HOME › 의류 › 아우터 › ${esc(cat(P.category_code).category_name)}</div>
    <div class="pd">
      <div class="pd-gal"><div class="thumbs">${ph.map((u, i) => `<label for="gl-${i + 1}">${img(u, 160, 213, P.product_name, '#eee')}</label>`).join('')}</div>
        <div class="pd-main">${ph.map((u) => img(u, 1000, 1333, P.product_name, '#eee')).join('')}</div></div>
      <div class="pd-info">
        <a class="pd-brand" href="brand.html">${esc(b.brand_name_en)} <small>${esc(b.brand_name_ko)} ›</small></a>
        <h1>${esc(P.product_name)}</h1>
        <div class="pd-rv">★ ${Number(s.rating_avg).toFixed(1)} <a href="#review">리뷰 ${s.review_count}</a> · 상품 코드 ${P.product_code}${P.style_no ? ` · 품번 ${esc(P.style_no)}` : ''}</div>
        <div class="pd-price"><s>${won(P.list_price)}</s><div><b class="rate">${rate(P)}%</b><b class="big">${won(P.sale_price)}</b><span>원</span></div></div>
        ${P.is_exclusive === 'Y' ? '<div class="tag-line"><span class="tag">단독</span> FASHION MALL에서만 판매</div>' : ''}
        <dl class="pd-dl"><dt>적립</dt><dd>${won(Math.floor(P.sale_price * 0.01))}P <small>${g0.grade_name} 등급 ${Number(g0.point_rate)}% · 구매 확정 때</small></dd>
          <dt>배송</dt><dd>${won(pol.base_shipping_fee)}원 · 이 브랜드 ${won(pol.free_shipping_min_amount)}원 이상 무료<br><small>제주 +${won(pol.jeju_extra_fee)}원 · 도서산간 +${won(pol.remote_extra_fee)}원</small></dd></dl>
        <div class="opt"><div class="opt-h">컬러 ${cr.map(([v, n]) => `<b class="v v-cl-${v}">${esc(n)}</b>`).join('')}</div><div class="sw big">${cols.map((c) => `<label for="cl-${c.color_no}"><i style="background:${hexOf(c.color_code)}"></i>${esc(c.brand_color_name)}</label>`).join('')}</div></div>
        <div class="opt"><div class="opt-h">사이즈 <a class="lnk" href="#size">사이즈 정보</a></div><div class="sizes">${sizes.map((z) => `<label for="sz-${z.size_no}">${esc(z.size_label)}</label>`).join('')}</div></div>
        <div class="sel"><span>${cr.map(([v, n]) => `<span class="v v-cl-${v}">${esc(n)}</span>`).join('')} / ${sr.map(([v, n]) => `<span class="v v-sz-${v}">${esc(n)}</span>`).join('')}<small class="stk">${cr.map(([v]) => sr.map(([z, n]) => `<span class="v v-st-${v}-${z}"> · 재고 ${stock(+v, +z)}개</span>`).join('')).join('')}</small></span>
          <input class="qty" type="number" min="1" max="10" value="1" aria-label="수량"><b>${won(P.sale_price)}원</b></div>
        <div class="tot">총 상품 금액 <b>${won(P.sale_price)}</b>원</div>
        <div class="btns">${like(s.like_count, 'btn-like')}<a class="btn" href="cart.html">장바구니</a><a class="btn blk" href="order.html">바로 구매</a></div>
        <details class="acc"><summary>쿠폰</summary><p>${pcp.length ? pcp.map((c) => `<b>${esc(c.coupon_name)}</b>`).join('<br>') : '이 상품에 쓸 수 있는 상품 쿠폰이 없습니다.'}${ccp.length ? `<br>장바구니 쿠폰 ${ccp.map((c) => esc(c.coupon_name)).join(', ')}은 주문서에서 적용합니다.` : ''}</p></details>
      </div>
    </div>
    <nav class="tabs"><a href="#info">상품 정보</a><a href="#size">사이즈</a><a href="#review">리뷰 (${s.review_count})</a><a href="#seller">판매자 · 배송 · 교환/반품</a></nav>
    <section class="pd-sec" id="info"><h3>상품 정보</h3><div class="detail">${detailView(one('product_detail', (x) => x.product_code === P.product_code).detail_html, P.product_code, 1100)}</div></section>
    <section class="pd-sec" id="size"><h3>사이즈 정보 <small>단위 cm</small></h3>
      <table class="tb"><tr><th>사이즈</th>${items.map((i) => `<th>${esc(i.measure_item_name)}</th>`).join('')}</tr>
      ${sizes.map((z) => `<tr><th>${esc(z.size_label)}</th>${items.map((i) => `<td>${(meas.find((m) => m.size_no === z.size_no && m.measure_item_code === i.measure_item_code) || {}).measure_value ?? '-'}</td>`).join('')}</tr>`).join('')}</table>
      <details class="acc"><summary>측정 방법</summary><p>${items.map((i) => `<b>${esc(i.measure_item_name)}</b> ${esc(i.measure_guide || '')}`).join('<br>')}</p></details></section>
    <section class="pd-sec two"><div><h3>소재</h3><table class="tb">${mats.map((m) => `<tr><th>${part[m.part_type]}</th><td>${esc(one('product_std_material', (x) => x.material_code === m.material_code).material_name)}</td><td>${m.ratio}%</td></tr>`).join('')}</table></div>
      <div><h3>세탁 방법</h3><div class="care">${cares.map((c) => `<span><i>${esc(c.care_group_type.slice(0, 2))}</i>${esc(c.care_name)}</span>`).join('')}</div></div></section>
    <section class="pd-sec"><details class="acc big" open><summary>상품정보제공 고시 <small>의류</small></summary><table class="tb kv">
      ${[['소재', nt.material_text], ['색상', nt.color_text], ['치수', nt.size_text], ['제조자', nt.manufacturer_name], ['제조국', nt.made_in], ['세탁 방법 및 취급 시 주의사항', nt.care_text], ['제조연월', nt.manufactured_ym], ['품질보증기준', nt.quality_warranty], ['A/S 책임자와 전화번호', `${nt.as_manager_name} ${nt.as_phone}`]].map(([k, v]) => `<tr><th>${k}</th><td>${esc(v)}</td></tr>`).join('')}</table></details></section>
    <section class="pd-sec" id="review"><h3>리뷰 <small>${s.review_count}개</small></h3>
      <div class="rv-sum"><div><b>★ ${Number(s.rating_avg).toFixed(1)}</b><span>${s.review_count}개 리뷰</span></div>
        <div class="fit">${[['SMALL', 'size_small_count'], ['TRUE_TO_SIZE', 'size_true_count'], ['LARGE', 'size_large_count']].map(([k, f]) => { const n = s[f] || 0; return `<div><span>${fit[k]}</span><i><em style="width:${(n / total) * 100}%"></em></i><b>${Math.round((n / total) * 100)}%</b></div>`; }).join('')}</div>
        <div class="rv-flt"><label for="rvf-ph" class="chip">포토 리뷰 ${combos[1].n}</label><label for="rvf-sim" class="chip">나와 비슷한 체형 ${combos[2].n}</label></div></div>
      <p class="rv-simnote">내 체형(키 ${me.height_cm}cm · 몸무게 ${me.weight_kg}kg, 회원 정보의 체형) 기준 키 ±${SIM}cm · 몸무게 ±${SIM}kg, 체형을 공개한 리뷰만</p>
      <div class="rv-bar"><span>${combos.map((c) => `<span class="rv-c${c.k}">${['전체', '포토 리뷰', '나와 비슷한 체형', '포토 리뷰 · 나와 비슷한 체형'][c.k]} <b>${c.n}</b>개</span>`).join('')}</span><span>최신순</span></div>
      <p class="rv-none">조건에 맞는 리뷰가 없습니다.</p>
      ${rv.map((r, ri) => { const oi = one('order_item', (x) => x.order_no === r.order_no && x.item_no === r.item_no); const rp = one('product_review_reply', (x) => x.order_no === r.order_no && x.item_no === r.item_no); const ims = by('product_review_image', (x) => x.order_no === r.order_no && x.item_no === r.item_no).sort((a, c) => a.sort_order - c.sort_order); return `<div class="rv${r.is_photo_review === 'Y' ? ' ph' : ''}${isSim(r) ? ' sim' : ''}">
        <div class="rv-h"><b>${'★'.repeat(r.rating)}</b> ${esc(r.member_id.slice(0, 3))}*** · ${r.created_at.slice(0, 10)} · 구매 옵션 ${esc(oi.brand_color_name)} / ${esc(oi.size_label)}</div>
        ${r.is_body_public === 'Y' ? `<div class="rv-body">${r.height_cm}cm · ${r.weight_kg}kg · 평소 상의 ${esc(r.top_size)} · 사이즈 <b>${fit[r.size_fit_type]}</b></div>` : `<div class="rv-body">체형 비공개 · 사이즈 <b>${fit[r.size_fit_type]}</b></div>`}
        ${ims.length ? `<div class="rv-ph">${ims.map((x, k) => img(RVPOOL[(ri + k) % RVPOOL.length], 240, 240, '리뷰 사진', '#ddd')).join('')}</div>` : ''}
        <p>${esc(r.content)}</p><div class="rv-f">${like(r.helpful_count, 'helpful')}</div>
        ${rp ? `<div class="reply"><b>${esc(b.brand_name_en)} 답글</b><p>${esc(rp.reply_content)}</p></div>` : ''}</div>`; }).join('')}</section>
    <section class="pd-sec two" id="seller"><div><h3>판매자 정보</h3><table class="tb kv">
      ${[['상호', seller.seller_name], ['대표자', seller.ceo_name], ['사업자등록번호', bizNo], ['통신판매업 신고번호', seller.mail_order_no], ['사업장 소재지', `${seller.biz_address1} ${seller.biz_address2 || ''}`], ['고객센터', `${seller.cs_phone} · ${seller.cs_email}`]].map(([k, v]) => `<tr><th>${k}</th><td>${esc(v)}</td></tr>`).join('')}</table></div>
      <div><h3>배송 · 교환/반품</h3><table class="tb kv">
      ${[['배송비', `${won(pol.base_shipping_fee)}원 (${won(pol.free_shipping_min_amount)}원 이상 무료)`], ['지역 추가 배송비', `제주 ${won(pol.jeju_extra_fee)}원 · 도서산간 ${won(pol.remote_extra_fee)}원 (무료 배송이어도 부과)`], ['반품 배송비', `${won(pol.return_shipping_fee)}원 (편도, 단순 변심)`], ['교환 배송비', `${won(pol.exchange_shipping_fee)}원 (왕복, 같은 상품 다른 옵션만)`], ['반품 주소', `(${pol.return_zipcode}) ${pol.return_address1} ${pol.return_address2 || ''}`]].map(([k, v]) => `<tr><th>${k}</th><td>${esc(v)}</td></tr>`).join('')}</table></div></section>
  </div>`, ['product', 'product_stat', 'product_detail', 'product_color', 'product_size', 'product_option', 'product_option_stock', 'product_image', 'product_size_measure', 'product_measure_item', 'product_material', 'product_care', 'product_std_care', 'product_notice', 'product_review', 'product_review_image', 'product_review_reply', 'member_body', 'brand', 'seller', 'brand_shipping_policy'], css);
}

// ---------- 주문 20261120000001 공통 ----------
const ORD = T.orders.find((o) => o.order_no === '20261120000001');
const OI = by('order_item', (x) => x.order_no === ORD.order_no);
const OB = by('order_brand', (x) => x.order_no === ORD.order_no);
const pOf = (pc) => T.product.find((p) => p.product_code === pc);
const CARD = { SHINHAN: '신한카드', KB: 'KB국민카드', HYUNDAI: '현대카드', SAMSUNG: '삼성카드', LOTTE: '롯데카드', HANA: '하나카드', BC: 'BC카드' };
const itemRow = (it, { check, qty = true, status = '', edit = false } = {}) => {
  const p = pOf(it.product_code);
  const id = `ck${it.item_no}`;
  return `<div class="row">${check ? `<input type="checkbox" class="tg ckb" id="${id}" checked><label for="${id}" class="ck"></label>` : ''}
    <a href="product.html" class="thumb">${pimg(p, 180, 240)}</a>
    <div class="row-tx"><div class="c-brand">${esc(brandOf(it.brand_id).brand_name_en)}</div><a href="product.html">${esc(it.product_name)}</a><div class="opt-tx">${esc(it.brand_color_name)} / ${esc(it.size_label)}${qty && !edit ? ` · ${it.quantity}개` : ''}</div>
      ${edit ? `<details class="acc sm"><summary>옵션 변경</summary><div class="optbox"><select>${colorsOf(p.product_code).map((c) => `<option${c.brand_color_name === it.brand_color_name ? ' selected' : ''}>${esc(c.brand_color_name)}</option>`).join('')}</select><select>${by('product_size', (z) => z.product_code === p.product_code).map((z) => `<option${z.size_label === it.size_label ? ' selected' : ''}>${esc(z.size_label)}</option>`).join('')}</select><span class="btn sm blk">변경</span></div></details>` : ''}</div>
    ${edit ? `<input class="qty" type="number" min="1" value="${it.quantity}" aria-label="수량">` : ''}
    ${status ? `<div class="row-st">${status}</div>` : ''}
    <div class="row-pr">${it.list_price > it.sale_price ? `<s>${won(it.list_price * it.quantity)}</s>` : ''}<b>${won((it.sale_price + it.extra_price) * it.quantity)}원</b></div>
    ${edit ? '<a class="x" title="삭제">×</a>' : ''}</div>`;
};
const brandGroup = (b, inner, foot) => `<div class="bgrp"><div class="bgrp-h"><a href="brand.html"><b>${esc(b.brand_name_en)}</b> <span>${esc(b.brand_name_ko)} ›</span></a></div>${inner}<div class="bgrp-f">${foot}</div></div>`;

// ---------- 4. 장바구니 ----------
{
  const groups = OB.map((ob) => {
    const b = brandOf(ob.brand_id), pol = one('brand_shipping_policy', (x) => x.brand_id === ob.brand_id);
    const its = OI.filter((i) => i.brand_id === ob.brand_id);
    const sum = its.reduce((a, i) => a + (i.sale_price + i.extra_price) * i.quantity, 0);
    const fee = pol.free_shipping_min_amount != null && sum >= pol.free_shipping_min_amount ? 0 : pol.base_shipping_fee;
    return { html: brandGroup(b, its.map((i) => itemRow(i, { check: true, edit: true })).join(''), `상품 ${won(sum)}원 + 배송비 ${fee ? won(fee) + '원' : '무료'} <small>(${won(pol.free_shipping_min_amount)}원 이상 무료)</small> = <b>${won(sum + fee)}원</b>`), sum, fee };
  });
  const sum = groups.reduce((a, g) => a + g.sum, 0), fee = groups.reduce((a, g) => a + g.fee, 0);
  const list = OI.reduce((a, i) => a + i.list_price * i.quantity, 0);
  page('cart.html', '장바구니', `<div class="wrap"><h1 class="pt">장바구니 <small>${OI.length}</small></h1>
    <div class="steps"><b>01 장바구니</b><span>02 주문서</span><span>03 주문 완료</span></div>
    <div class="two-col"><div>
      <div class="cart-bar"><input type="checkbox" class="tg ckb" id="ckall" checked><label for="ckall" class="ck"></label> 전체 선택 (${OI.length}/${OI.length}) <span class="lnk">선택 삭제</span></div>
      ${groups.map((g) => g.html).join('')}
      <p class="sub">체크·옵션 변경·수량은 화면에서 동작만 보여 줌. 선택 상태는 장바구니 상품 테이블에 저장하지 않고, 가격·배송비는 현재가로 계산.</p>
    </div>
    <aside class="sum-box"><h3>결제 예정 금액</h3>
      <dl><dt>상품 금액 (정가)</dt><dd>${won(list)}원</dd><dt>상품 할인</dt><dd>−${won(list - sum)}원</dd><dt>배송비</dt><dd>${fee ? won(fee) + '원' : '무료'}</dd></dl>
      <div class="sum-tot"><span>합계</span><b>${won(sum + fee)}원</b></div>
      <a class="btn blk full" href="order.html">선택 상품 주문하기 (${OI.length})</a><a class="btn full" href="list.html">쇼핑 계속하기</a></aside></div>
  </div>`, ['cart_item', 'product', 'product_option', 'product_color', 'product_size', 'brand', 'brand_shipping_policy']);
}

// ---------- 5. 주문서: 배송지·쿠폰·결제 수단 라디오로 화면 전환 ----------
const M = T.member_account.find((m) => m.member_id === ORD.member_id);
const OC = by('order_coupon', (x) => x.order_no === ORD.order_no);
const earn = OI.reduce((a, i) => a + i.earn_point, 0);
const card1 = one('payment_card', (x) => x.order_no === ORD.order_no);
{
  const addrs = by('member_address', (a) => a.member_id === M.member_id);
  const mcs = by('member_coupon', (x) => x.member_id === M.member_id).map((mc) => ({ mc, c: one('coupon', (c) => c.coupon_code === mc.coupon_code) }));
  const terms = Object.values(by('terms', (t) => t.agree_point_type === 'ORDER').reduce((m, t) => ((!m[t.terms_type] || m[t.terms_type].version < t.version) && (m[t.terms_type] = t), m), {}));
  const ad = addrs.map((a) => [String(a.address_no), `${a.address_name}${a.is_default === 'Y' ? ' (기본)' : ''}`]);
  const pm = [['CARD', '신용카드'], ['EASY_PAY', '간편결제'], ['VIRTUAL_ACCOUNT', '가상계좌'], ['BANK_TRANSFER', '실시간 계좌이체'], ['MOBILE', '휴대폰']];
  const css = `${onCss('ad', ad, '.wrap')},${onCss('pm', pm, '.wrap')}{background:#111;color:#fff;border-color:#111}
${ad.map(([v]) => `#ad-${v}:checked ~ .wrap .adr-${v}`).join(',')}{display:table}
${pm.map(([v]) => `#pm-${v}:checked ~ .wrap .pay-${v}`).join(',')}{display:block}
#pm-VIRTUAL_ACCOUNT:checked ~ .wrap .cash,#pm-BANK_TRANSFER:checked ~ .wrap .cash{display:block}`;
  page('order.html', '주문서', `${radios('ad', ad, ad.findIndex((x) => x[1].includes('기본')))}${radios('pm', pm)}
  <div class="wrap"><h1 class="pt">주문서</h1>
    <div class="steps"><span>01 장바구니</span><b>02 주문서</b><span>03 주문 완료</span></div>
    <div class="two-col"><div>
      <section class="box"><h3>주문자</h3><table class="tb kv"><tr><th>이름</th><td>${esc(ORD.orderer_name)}</td></tr><tr><th>휴대폰</th><td>010-****-5678 <small class="sub">회원 정보에서 복사, 주문에는 암호화 저장</small></td></tr><tr><th>이메일</th><td>${esc(ORD.orderer_email)}</td></tr></table></section>
      <section class="box"><h3>배송지</h3><div class="chips">${rlabels('ad', ad)}<span class="chip">+ 새 배송지</span></div>
        ${addrs.map((a) => `<table class="tb kv adr adr-${a.address_no}"><tr><th>받는 분</th><td>${esc(a.recipient_name)} · 010-****-5678</td></tr><tr><th>주소</th><td>(${a.zipcode}) ${esc(a.address1)} ${esc(a.address2)}</td></tr>
          <tr><th>배송 요청사항</th><td><select>${['문 앞에 놓아 주세요', '경비실에 맡겨 주세요', '배송 전 연락 바랍니다', '직접 입력'].map((r) => `<option${r === a.delivery_request ? ' selected' : ''}>${r}</option>`).join('')}</select></td></tr></table>`).join('')}</section>
      <section class="box"><h3>주문 상품 <small>${OI.length}개</small></h3>${OB.map((ob) => brandGroup(brandOf(ob.brand_id), OI.filter((i) => i.brand_id === ob.brand_id).map((i) => itemRow(i)).join(''), `배송비 ${ob.shipping_fee ? won(ob.shipping_fee) + '원' : '무료'}`)).join('')}</section>
      <section class="box"><h3>쿠폰 · 포인트</h3><table class="tb kv">
        <tr><th>장바구니 쿠폰</th><td><select class="wide">${mcs.map(({ mc, c }) => `<option${mc.member_coupon_no === OC[0].member_coupon_no ? ' selected' : ''}>${esc(c.coupon_name)} (−${won(c.discount_value)}원, ${won(c.min_order_amount)}원 이상)</option>`).join('')}<option>사용 안 함</option></select><br><small class="sub">한 주문에 장바구니 쿠폰 1장 · 할인은 상품 줄마다 금액 비율로 배분</small></td></tr>
        <tr><th>포인트</th><td><input class="num" type="number" value="${ORD.point_amount}" min="0" step="100"> P <span class="btn sm">전액 사용</span> <small class="sub">보유 ${won(one('member_point', (x) => x.member_id === M.member_id).point_balance)}P · 만료 빠른 적립분부터 차감</small></td></tr></table></section>
      <section class="box"><h3>결제 수단</h3><div class="chips">${rlabels('pm', pm)}</div>
        <div class="pay pay-CARD"><select><option${card1.card_company_code === 'SHINHAN' ? ' selected' : ''}>신한카드</option><option>KB국민카드</option><option>현대카드</option><option>삼성카드</option></select><select><option>일시불</option><option>2개월</option><option selected>3개월</option><option>6개월</option></select></div>
        <div class="pay pay-EASY_PAY"><div class="chips">${['NAVERPAY', 'KAKAOPAY', 'TOSSPAY', 'PAYCO', 'SSGPAY', 'SAMSUNGPAY', 'SMILEPAY'].map((v, i) => `<input type="radio" class="tg" name="ep" id="ep${i}"${i ? '' : ' checked'}><label for="ep${i}" class="chip">${{ NAVERPAY: '네이버페이', KAKAOPAY: '카카오페이', TOSSPAY: '토스페이', PAYCO: '페이코', SSGPAY: 'SSG페이', SAMSUNGPAY: '삼성페이', SMILEPAY: '스마일페이' }[v]}</label>`).join('')}</div></div>
        <div class="pay pay-VIRTUAL_ACCOUNT"><select><option>입금 은행 선택</option><option>국민은행</option><option>신한은행</option><option>우리은행</option></select> <small class="sub">발급 후 3일 안에 입금하지 않으면 주문이 자동 취소됩니다</small></div>
        <div class="pay pay-BANK_TRANSFER"><small class="sub">결제창에서 은행을 고릅니다. 환불은 PG가 같은 계좌로 돌려줍니다.</small></div>
        <div class="pay pay-MOBILE"><small class="sub">결제한 달이 지나면 취소가 아니라 계좌로 환불됩니다.</small></div>
        <div class="cash"><b>현금영수증</b> <input type="radio" class="tg" name="cr" id="cr1" checked><label for="cr1" class="chip">소득공제</label><input type="radio" class="tg" name="cr" id="cr2"><label for="cr2" class="chip">지출증빙</label><input type="radio" class="tg" name="cr" id="cr3"><label for="cr3" class="chip">신청 안 함(자진발급)</label></div>
        <p class="sub">주문 1건 = 결제 수단 1개. 카드 번호는 PG 결제창에서만 입력하고 우리는 마스킹 번호만 받습니다.</p></section>
      <section class="box"><h3>약관 동의</h3><input type="checkbox" class="tg ckb" id="tall" checked><label for="tall" class="ck"></label> <b>주문 내용을 확인했으며 아래 약관에 모두 동의합니다</b>
        ${terms.map((t, i) => `<details class="acc agree"><summary><input type="checkbox" class="tg ckb" id="tm${i}" checked><label for="tm${i}" class="ck"></label> [${t.is_required === 'Y' ? '필수' : '선택'}] ${esc(t.terms_name)}</summary><p>${esc((t.terms_content || '').slice(0, 300))}</p></details>`).join('')}</section>
    </div>
    <aside class="sum-box"><h3>최종 결제 금액</h3>
      <dl><dt>상품 금액</dt><dd>${won(ORD.product_amount)}원</dd><dt>쿠폰 할인</dt><dd>−${won(ORD.discount_amount)}원</dd><dt>포인트 사용</dt><dd>−${won(ORD.point_amount)}원</dd><dt>배송비</dt><dd>${ORD.shipping_fee ? won(ORD.shipping_fee) + '원' : '무료'}</dd></dl>
      <div class="sum-tot"><span>결제 금액</span><b>${won(ORD.pay_amount)}원</b></div>
      <p class="sub">적립 예정 ${won(earn)}P (${(() => { const g = one('member_grade', (x) => x.grade_code === M.grade_code); return `${g.grade_name} ${Number(g.point_rate)}%`; })()}, 구매 확정 때 지급)</p>
      <a class="btn blk full" href="complete.html">${won(ORD.pay_amount)}원 결제하기</a>
      <p class="sub">누르면 주문 번호 발급 · 재고 차감 · 쿠폰 사용 · 포인트 차감을 한 트랜잭션에서 처리하고 PG 결제창을 엽니다.</p></aside></div>
  </div>`, ['member_account', 'member_address', 'member_coupon', 'coupon', 'member_point', 'terms', 'orders', 'order_brand', 'order_item', 'order_delivery', 'order_coupon', 'order_terms_agreement', 'payment', 'payment_card', 'payment_cash_receipt'], css);
}

// ---------- 6. 주문 완료 ----------
{
  const del = one('order_delivery', (x) => x.order_no === ORD.order_no);
  page('complete.html', '주문 완료', `<div class="wrap narrow">
    <div class="steps"><span>01 장바구니</span><span>02 주문서</span><b>03 주문 완료</b></div>
    <div class="done"><h1>주문이 완료되었습니다</h1><p>주문 번호 <b>${ORD.order_no}</b></p></div>
    <div class="done-items">${OI.map((i) => `<a href="product.html">${pimg(pOf(i.product_code), 240, 320)}<span>${esc(i.product_name)}</span></a>`).join('')}</div>
    <table class="tb kv"><tr><th>주문일시</th><td>${ORD.created_at}</td></tr><tr><th>결제 금액</th><td><b>${won(ORD.pay_amount)}원</b> · ${CARD[card1.card_company_code]} ${card1.card_no_masked} · ${card1.installment_months}개월 할부 · 승인번호 ${card1.approval_no}</td></tr>
    <tr><th>할인</th><td>쿠폰 −${won(ORD.discount_amount)}원 · 포인트 −${won(ORD.point_amount)}원</td></tr>
    <tr><th>배송지</th><td>${esc(del.recipient_name)} · (${del.zipcode}) ${esc(del.address1)} ${esc(del.address2)}</td></tr>
    <tr><th>적립 예정</th><td>${won(earn)}P (구매 확정 때)</td></tr></table>
    <div class="btns c"><a class="btn" href="index.html">쇼핑 계속하기</a><a class="btn blk" href="mypage-order.html">주문 상세 보기</a></div>
  </div>`, ['orders', 'order_item', 'order_delivery', 'payment', 'payment_card']);
}

// ---------- 7. 주문 상세: 배송 조회 펼치기(details) ----------
{
  const pays = by('payment', (x) => x.order_no === ORD.order_no).sort((a, b) => a.payment_no - b.payment_no);
  const ships = by('delivery_shipment', (x) => x.order_no === ORD.order_no);
  const carrier = (c) => (one('delivery_carrier', (x) => x.carrier_code === c) || {}).carrier_name || c;
  const pci = by('payment_cancel_item', (x) => x.order_no === ORD.order_no);
  const ST = { ORDERED: '주문 접수', PREPARING: '상품 준비중', SHIPPING: '배송중', DELIVERED: '배송 완료', CONFIRMED: '구매 확정', CANCELLED: '취소 완료', RETURNED: '반품 완료' };
  const hasReview = (i) => !!one('product_review', (r) => r.order_no === i.order_no && r.item_no === i.item_no);
  const grade = one('member_grade', (g) => g.grade_code === M.grade_code);
  const remain = pays.filter((p) => p.status === 'COMPLETED').reduce((a, p) => a + p.amount, 0);
  const cancelPay = pays.find((p) => p.tx_type === 'CANCEL');
  const ET = { PICKED_UP: '집하', IN_TRANSIT: '이동중', OUT_FOR_DELIVERY: '배송 출발', DELIVERED: '배송 완료', FAILED: '배송 실패' };
  page('mypage-order.html', '주문 상세', `<div class="wrap my">
    <aside class="lnb my-lnb"><div class="me"><b>${esc(M.member_name)}님</b><span class="grade">${grade.grade_name}</span><small>${esc(grade.slogan)}</small></div>
      <dl class="my-kv"><dt>포인트</dt><dd>${won(one('member_point', (x) => x.member_id === M.member_id).point_balance)}P</dd><dt>쿠폰</dt><dd>${by('member_coupon', (x) => x.member_id === M.member_id && x.status === 'ACTIVE').length}장</dd></dl>
      <h3>쇼핑</h3><ul><li class="on"><a>주문 내역</a></li><li><a>취소 · 반품 · 교환</a></li><li><a>재입고 알림</a></li></ul><h3>관심</h3><ul><li><a>찜한 상품</a></li><li><a href="brand.html">찜한 브랜드</a></li></ul><h3>정보</h3><ul><li><a>회원 정보</a></li><li><a>배송지</a></li><li><a>환불 계좌</a></li><li><a>체형 정보</a></li></ul></aside>
    <section class="my-main"><h1 class="pt">주문 상세 <small>${ORD.order_no} · ${ORD.created_at.slice(0, 16)}</small></h1>
      ${OB.map((ob) => { const b = brandOf(ob.brand_id); const sh = ships.find((x) => x.brand_id === ob.brand_id); const tr = sh ? by('delivery_tracking', (x) => x.order_no === ORD.order_no && x.shipment_no === sh.shipment_no).sort((a, c) => (a.event_at < c.event_at ? 1 : -1)) : [];
        return brandGroup(b, OI.filter((i) => i.brand_id === ob.brand_id).map((i) => itemRow(i, { status: `<b>${ST[i.status]}</b>${i.status === 'CONFIRMED' ? `<br><a href="product.html#review" class="btn sm${hasReview(i) ? '' : ' blk'}">${hasReview(i) ? '리뷰 보기' : '리뷰 쓰기'}</a>` : ''}${i.status === 'CANCELLED' ? `<br><small>${won((pci.find((c) => c.item_no === i.item_no) || {}).cancel_amount || 0)}원 환불</small>` : ''}` })).join(''),
          sh ? `<details class="acc trk"><summary>${carrier(sh.carrier_code)} ${sh.invoice_no} · 배송 완료 ${sh.delivered_at.slice(0, 16)} <span class="lnk">배송 조회</span></summary><ol>${tr.map((t) => `<li><b>${ET[t.event_type] || t.event_type}</b> ${t.event_at.slice(5, 16)} · ${esc(t.event_location || '')}${t.event_message ? ` · ${esc(t.event_message)}` : ''}</li>`).join('')}</ol></details>` : ''); }).join('')}
      <div class="two-col eq">
        <section class="box"><h3>결제 내역 <small>결제 원장</small></h3><table class="tb">
          <tr><th>구분</th><th>일시</th><th class="r">금액</th></tr>
          ${pays.map((p) => `<tr><td>${p.tx_type === 'PAY' ? `결제 (${CARD[card1.card_company_code]} ${card1.installment_months}개월)` : `부분 취소 · ${esc(p.cancel_reason || '')}`}</td><td>${p.completed_at}</td><td class="r">${p.amount > 0 ? '' : '−'}${won(Math.abs(p.amount))}원</td></tr>`).join('')}
          <tr class="sum"><td colspan="2">남은 결제 금액 (완료 행 합계)</td><td class="r">${won(remain)}원</td></tr></table></section>
        <section class="box"><h3>취소 상세 <small>결제 취소 상세</small></h3><table class="tb kv">
          ${pci.map((c) => { const i = OI.find((x) => x.item_no === c.item_no); return `<tr><th>${esc(i.product_name)}</th><td>판매가 ${won(i.sale_price)}원 − 쿠폰 배분 ${won(i.discount_amount)}원 − 포인트 배분 ${won(i.point_amount)}원 = <b>${won(c.cancel_amount)}원</b> 카드 환불<br>포인트 ${won(c.point_refund_amount)}P 환원 · 재고 ${c.quantity}개 복원</td></tr>`; }).join('')}
          ${(() => { const cr = one('order_cancel_request', (x) => x.order_no === ORD.order_no && x.cancel_request_no === cancelPay.cancel_request_no); const RT = { CHANGE_MIND: '단순 변심', OUT_OF_STOCK: '품절', DELAY: '배송 지연', RETURN: '반품', ADMIN: '관리자 처리', ETC: '기타' }; return `<tr><th>취소 사유</th><td>${esc(cancelPay.cancel_reason)} (${RT[cancelPay.cancel_reason_type] || cancelPay.cancel_reason_type}, ${cr && cr.is_approval_required === 'N' ? '상품 준비 전이라 브랜드 승인 없이 바로 취소' : '브랜드 승인 후 취소'})</td></tr>`; })()}</table></section>
      </div>
      <section class="box"><h3>배송지</h3><table class="tb kv"><tr><th>받는 분</th><td>${esc(ORD.orderer_name)} · 010-****-5678</td></tr><tr><th>주소</th><td>${(() => { const d = one('order_delivery', (x) => x.order_no === ORD.order_no); return `(${d.zipcode}) ${esc(d.address1)} ${esc(d.address2)}`; })()}</td></tr></table></section>
    </section></div>`, ['member_account', 'member_grade', 'member_point', 'member_coupon', 'orders', 'order_brand', 'order_item', 'order_delivery', 'delivery_shipment', 'delivery_tracking', 'delivery_carrier', 'payment', 'payment_card', 'payment_cancel_item', 'product_review']);
}

// ---------- 8. 브랜드관: 카테고리 필터·정렬 라디오 ----------
{
  const b = brandOf('atelier-noon');
  const list = visible.filter((p) => p.brand_id === b.brand_id).sort((a, c) => (a.sale_started_at < c.sale_started_at ? 1 : -1));
  const cs = [['all', `전체 ${list.length}`], ...[...new Set(list.map((p) => p.category_code))].map((c) => [c, cat(c).category_name])];
  const so = [['n', '신상품순'], ['pa', '낮은 가격순'], ['pd', '높은 가격순']];
  const css = `${onCss('bc', cs, '.wrap')},${onCss('bs', so, '.wrap')}{color:#111;font-weight:700}
${cs.slice(1).map(([v]) => `#bc-${v}:checked ~ .wrap .card:not([data-c3="${v}"]){display:none}`).join('\n')}
${so.map(([v]) => `#bs-${v}:checked ~ .wrap .card{order:var(--o-${v})}`).join('\n')}`;
  page('brand.html', '브랜드관', `${radios('bc', cs)}${radios('bs', so)}
  <section class="b-banner">${img(BANNER, 1920, 480, 'brand banner', '#3d3d3d')}<div class="b-ban-tx"><b>${esc(b.brand_name_en)}</b></div></section>
  <div class="wrap"><div class="b-head"><div class="b-logo">${esc(b.brand_name_en.split(' ').map((w) => w[0]).join(''))}</div>
      <div><h1>${esc(b.brand_name_en)}</h1><p class="b-ko">${esc(b.brand_name_ko)} · ${{ DESIGNER: '디자이너 브랜드', OWN: '자체 브랜드', IMPORT: '수입 브랜드' }[b.brand_type]}</p><p>${esc(b.description)}</p></div>
      ${like(b.like_count, 'btn-like b-like')}</div>
    <div class="sortbar">${rlabels('bc', cs, 'srt')}<span class="r">${rlabels('bs', so, 'srt')}</span></div>
    <div class="grid g4">${list.map((p) => card(p)).join('')}</div></div>`, ['brand', 'brand_like', 'product', 'product_stat', 'product_color', 'product_category'], css);
}

// ===================== 추가 화면: 고객 9 + 브랜드 관리자 8 =====================
const MEM = (id) => T.member_account.find((m) => m.member_id === id);
const ptOf = (id) => (one('member_point', (x) => x.member_id === id) || {}).point_balance || 0;
const myLnb = (m, on) => {
  const grade = one('member_grade', (g) => g.grade_code === m.grade_code);
  const it = (f, n) => `<li${on === f ? ' class="on"' : ''}><a href="${f}">${n}</a></li>`;
  return `<aside class="lnb my-lnb"><div class="me"><b>${esc(m.member_name)}님</b><span class="grade">${grade.grade_name}</span><small>${esc(grade.slogan)}</small></div>
    <dl class="my-kv"><dt>포인트</dt><dd>${won(ptOf(m.member_id))}P</dd><dt>쿠폰</dt><dd>${by('member_coupon', (x) => x.member_id === m.member_id && x.status === 'ACTIVE').length}장</dd></dl>
    <h3>쇼핑</h3><ul>${it('mypage-orders.html', '주문 내역')}${it('claim.html', '취소 · 반품 · 교환')}${it('review-write.html', '리뷰 쓰기')}</ul>
    <h3>혜택 · 관심</h3><ul>${it('mypage-benefit.html', '찜 · 재입고 알림 · 쿠폰 · 포인트')}</ul>
    <h3>정보</h3><ul>${it('mypage-info.html', '회원 정보 · 배송지 · 알림')}</ul></aside>`;
};
const masked = '010-****-5678';
const ST = { ORDERED: '주문 접수', PREPARING: '상품 준비중', SHIPPING: '배송중', DELIVERED: '배송 완료', CONFIRMED: '구매 확정', CANCELLED: '취소 완료', RETURNED: '반품 완료' };

// ---------- 9. 로그인 (회원 / 비회원 주문 조회 탭) ----------
{
  const tb = [['m', '회원 로그인'], ['g', '비회원 주문 조회']];
  const css = `${onCss('lt', tb, '.wrap')}{border-bottom:2px solid #111;color:#111}
#lt-m:checked ~ .wrap .t-m,#lt-g:checked ~ .wrap .t-g{display:block}`;
  const SOC = [['KAKAO', '카카오'], ['NAVER', '네이버'], ['GOOGLE', 'Google'], ['APPLE', 'Apple'], ['FACEBOOK', 'Facebook'], ['INSTAGRAM', 'Instagram']];
  page('login.html', '로그인', `${radios('lt', tb)}<div class="wrap auth"><h1 class="pt c">LOGIN</h1>
    <div class="auth-tabs">${rlabels('lt', tb, 'at')}</div>
    <form class="t-pane t-m"><input class="in" placeholder="아이디 (영문 소문자·숫자 4~20자)" value="jiwoo01"><input class="in" type="password" placeholder="비밀번호" value="password">
      <div class="auth-row"><input type="checkbox" class="tg ckb" id="auto"><label for="auto" class="ck"></label><label for="auto">자동 로그인</label><span class="r"><a class="lnk">아이디 찾기</a> · <a class="lnk">비밀번호 재설정</a></span></div>
      <a class="btn blk full" href="mypage-orders.html">로그인</a><a class="btn full" href="join.html">회원가입</a>
      <p class="sub">5회 연속 틀리면 30분 동안 잠깁니다(회원 로그인 상태의 잠금 해제일시). 로그인 시도는 성공·실패 모두 로그인 기록에 3개월 보관합니다.</p>
      <div class="soc-h">소셜 계정으로 로그인 <small>가입 후 회원 정보에서 연동한 계정만</small></div>
      <div class="soc">${SOC.map(([k, n]) => `<span class="chip">${n}</span>`).join('')}</div></form>
    <form class="t-pane t-g"><input class="in" placeholder="주문 번호 (예: 20261128000001)"><input class="in" type="password" placeholder="주문 비밀번호">
      <a class="btn blk full">주문 조회</a><p class="sub">비회원 주문은 주문 번호 + 주문할 때 정한 비밀번호(해시로 저장)로 조회합니다. 주문할 때 휴대폰 인증을 거칩니다.</p></form>
  </div>`, ['member_account', 'member_login', 'member_login_history', 'member_session', 'member_social_account', 'orders'], css);
}

// 중복 확인 칸(아이디·이메일·닉네임은 회원 PK·UNIQUE): 다른 회원 행과 대소문자 무시로 비교한 결과를 버튼을 누르면 보여 줌
const dupField = (id, label, col, value, self, note, what) => { const taken = T.member_account.some((m) => m.member_id !== self && String(m[col]).toLowerCase() === value.toLowerCase()); return `<div class="fl">${label}<div class="dup"><input class="in" value="${esc(value)}"><input type="checkbox" class="tg" id="dup-${id}"><label for="dup-${id}" class="btn sm">중복 확인</label><small class="dupmsg">${taken ? `이미 쓰고 있는 ${what}입니다` : `사용할 수 있는 ${what}입니다`}</small></div><small>${note}</small></div>`; };

// ---------- 10. 회원가입 (단계 라디오) ----------
{
  const stp = [['1', '본인인증'], ['2', '약관 동의'], ['3', '정보 입력'], ['4', '취향 선택']];
  const terms = Object.values(by('terms', (t) => t.agree_point_type === 'JOIN').reduce((m, t) => ((!m[t.terms_type] || m[t.terms_type].version < t.version) && (m[t.terms_type] = t), m), {}));
  const css = `${onCss('js', stp, '.wrap')}{color:#111;border-color:#111}
${stp.map(([v]) => `#js-${v}:checked ~ .wrap .st-${v}`).join(',')}{display:block}`;
  const next = (n, t = '다음') => `<label for="js-${n}" class="btn blk full">${t}</label>`;
  page('join.html', '회원가입', `${radios('js', stp)}<div class="wrap auth"><h1 class="pt c">JOIN</h1>
    <div class="jsteps">${rlabels('js', stp.map(([v, n]) => [v, `<b>0${v}</b>${n}`]), 'js')}</div>
    <section class="t-pane st-1"><h3>휴대폰 본인인증</h3><p class="sub">가입은 본인인증이 필수입니다. 이름·휴대폰·생년월일·성별은 인증 결과로 채워지고 직접 고칠 수 없습니다. 만 14세 미만은 가입할 수 없습니다.</p>
      <span class="btn full">휴대폰 본인인증</span>
      <table class="tb kv"><tr><th>이름</th><td>김지우</td></tr><tr><th>휴대폰</th><td>${masked}</td></tr><tr><th>생년월일 · 성별</th><td>1998-05-14 · 여</td></tr><tr><th>중복 가입 확인</th><td>CI 검색값으로 확인 · 탈퇴 30일 안이면 재가입 제한</td></tr></table>${next(2)}</section>
    <section class="t-pane st-2"><h3>약관 동의</h3><div class="agree-all"><input type="checkbox" class="tg ckb" id="ta" checked><label for="ta" class="ck"></label><label for="ta"><b>전체 동의</b></label></div>
      ${terms.map((t, i) => `<div class="agree"><input type="checkbox" class="tg ckb" id="jt${i}"${t.is_required === 'Y' || i < 4 ? ' checked' : ''}><label for="jt${i}" class="ck"></label><label for="jt${i}">[${t.is_required === 'Y' ? '필수' : '선택'}] ${esc(t.terms_name)}</label><details class="acc sm"><summary>보기</summary><p>${esc(t.terms_content.replace(/<[^>]+>/g, ' '))}</p></details></div>`).join('')}
      <div class="sub-ch">마케팅 수신 채널 <input type="checkbox" class="tg" id="mk1" checked><label for="mk1" class="chip">문자</label><input type="checkbox" class="tg" id="mk2" checked><label for="mk2" class="chip">이메일</label><input type="checkbox" class="tg" id="mk3" checked><label for="mk3" class="chip">앱 푸시</label><input type="checkbox" class="tg" id="mk4"><label for="mk4" class="chip">야간(21~8시) 푸시</label></div>
      <p class="sub">동의·철회는 고치지 않는 기록으로 쌓습니다(회원 약관 동의: 어느 버전에 언제 동의했는지).</p>${next(3)}</section>
    <section class="t-pane st-3"><h3>정보 입력</h3>
      ${dupField('id', '아이디', 'member_id', 'jiwoo01', 'jiwoo01', '영문 소문자로 시작, 영문 소문자·숫자 4~20자. 바꿀 수 없고 탈퇴 후에도 재사용되지 않습니다(탈퇴 회원 행이 남아 같은 아이디는 중복).', '아이디')}
      <label class="fl">비밀번호<input class="in" type="password" value="password12"><small>bcrypt 해시로만 저장합니다.</small></label>
      <label class="fl">비밀번호 확인<input class="in" type="password" value="password12"></label>
      ${dupField('em', '이메일', 'email', 'jiwoo01@example.com', 'jiwoo01', '대소문자를 구분하지 않고 확인합니다. 가입 후 이메일 인증을 따로 합니다(인증 전에는 비밀번호 재설정을 휴대폰으로).', '이메일')}
      ${dupField('nk', '닉네임', 'nickname', '지우의옷장', 'jiwoo01', '2~12자 한글·영문·숫자·_. 대소문자를 구분하지 않고 확인하고, 가입 저장 때 DB(UNIQUE)가 한 번 더 막습니다. 바꾼 뒤 30일 동안 다시 바꿀 수 없습니다.', '닉네임')}${next(4)}</section>
    <section class="t-pane st-4"><h3>어떤 스타일을 좋아하세요? <small>최대 3개 · 건너뛰어도 됩니다</small></h3>
      <div class="styles">${T.style.map((s, i) => `<input type="checkbox" class="tg" id="sy${i}"${['MINIMAL', 'CLASSIC'].includes(s.style_code) ? ' checked' : ''}><label for="sy${i}" class="sty"><b>${esc(s.style_name)}</b><small>${s.style_code}</small></label>`).join('')}</div>
      <h3>체형 정보 <small>선택 · 사이즈 추천과 비슷한 체형 리뷰에 씁니다</small></h3>
      <div class="body-in"><label class="fl">키<input class="in" value="165"> cm</label><label class="fl">몸무게<input class="in" value="52"> kg</label><label class="fl">평소 상의<select><option>XS</option><option selected>S</option><option>M</option><option>L</option></select></label><label class="fl">평소 하의<select><option>25</option><option selected>26</option><option>27</option></select></label><label class="fl">신발<select><option>235</option><option selected>240</option><option>245</option></select> mm</label></div>
      <a class="btn blk full" href="index.html">가입 완료</a><label for="js-3" class="btn full">이전</label></section>
  </div>`, ['member_account', 'member_login', 'terms', 'member_terms_agreement', 'member_notification_setting', 'style', 'member_style', 'member_body', 'member_withdrawal'], css);
}

// ---------- 11. 주문 내역 (기간·상태 거르기) ----------
{
  const D = MEM('doha90');
  const orders = by('orders', (o) => o.member_id === D.member_id).sort((a, b) => (a.created_at < b.created_at ? 1 : -1));
  const sf = [['all', '전체'], ['SHIPPING', '배송중'], ['DELIVERED', '배송 완료'], ['CONFIRMED', '구매 확정'], ['CANCELLED', '취소 · 반품']];
  const pf = [['1', '1개월'], ['3', '3개월'], ['6', '6개월'], ['12', '1년']];
  const css = `${onCss('sf', sf, '.wrap')},${onCss('pf', pf, '.wrap')}{background:#111;color:#fff;border-color:#111}
${sf.slice(1).map(([v]) => `#sf-${v}:checked ~ .wrap .orow:not([data-st~="${v}"])`).join(',')}{display:none}`;
  const rows = orders.map((o) => {
    const its = by('order_item', (i) => i.order_no === o.order_no);
    const sts = [...new Set(its.map((i) => (i.status === 'RETURNED' ? 'CANCELLED' : i.status)))].join(' ');
    return `<div class="orow" data-st="${sts}"><div class="orow-h"><b>${o.created_at.slice(0, 10)}</b> <a href="mypage-order.html">${o.order_no}</a> <span class="r">결제 ${won(o.pay_amount)}원 · <a class="lnk" href="mypage-order.html">주문 상세 ›</a></span></div>
      ${its.map((i) => { const rv = one('product_review', (r) => r.order_no === i.order_no && r.item_no === i.item_no);
        const act = i.status === 'DELIVERED' ? '<span class="btn sm blk">구매 확정</span><a class="btn sm" href="claim.html">반품 · 교환 신청</a>' : i.status === 'CONFIRMED' ? `<a class="btn sm${rv ? '' : ' blk'}" href="${rv ? 'product.html#review' : 'review-write.html'}">${rv ? '리뷰 보기' : '리뷰 쓰기'}</a>` : i.status === 'SHIPPING' ? '<span class="btn sm">배송 조회</span>' : '';
        return itemRow(i, { status: `<b>${ST[i.status]}</b>${i.confirmed_at ? `<br><small>${i.confirmed_at.slice(0, 10)} 확정</small>` : ''}<div class="acts">${act}</div>` }); }).join('')}</div>`;
  }).join('');
  page('mypage-orders.html', '주문 내역', `${radios('pf', pf, 1)}${radios('sf', sf)}<div class="wrap my">${myLnb(D, 'mypage-orders.html')}
    <section class="my-main"><h1 class="pt">주문 내역 <small>${esc(D.member_name)}님 · ${orders.length}건</small></h1>
      <div class="flt"><div class="chips">${rlabels('pf', pf)}</div><div class="chips">${rlabels('sf', sf)}</div></div>
      ${rows}<p class="sub">배송 완료 7일 뒤 자동 구매 확정(진행 중인 반품·교환이 있으면 건너뜀). 구매 확정 때 적립 예정 포인트 지급.</p></section></div>`, ['orders', 'order_item', 'product_review', 'delivery_shipment', 'member_account', 'member_point', 'member_coupon'], css);
}

// ---------- 12. 반품 · 교환 신청 (기초 데이터 반품 20261125000001) ----------
{
  const Mi = MEM('minseo22');
  const o = T.orders.find((x) => x.order_no === '20261125000001');
  const it = one('order_item', (i) => i.order_no === o.order_no);
  const cl = one('delivery_claim', (c) => c.order_no === o.order_no);
  const pk = one('delivery_claim_pickup', (c) => c.order_no === o.order_no);
  const pol = one('brand_shipping_policy', (x) => x.brand_id === it.brand_id);
  const hist = by('delivery_claim_history', (h) => h.order_no === o.order_no).sort((a, b) => a.history_no - b.history_no);
  const ra = one('member_refund_account', (x) => x.member_id === Mi.member_id);
  const ty = [['RETURN', '반품'], ['EXCHANGE', '교환']];
  const rs = [['CHANGE_MIND', '단순 변심'], ['SIZE', '사이즈 안 맞음'], ['COLOR', '색상 다름'], ['DEFECT', '상품 불량'], ['DAMAGED', '배송 중 파손'], ['WRONG_ITEM', '오배송'], ['DELAY', '배송 지연'], ['ETC', '기타']];
  const seller = ['DEFECT', 'DAMAGED', 'WRONG_ITEM', 'DELAY'];
  const pm = [['PICKUP', '택배 회수 요청'], ['SELF_SEND', '직접 보내기']];
  const css = `${onCss('ct', ty, '.wrap')},${onCss('cr', rs, '.wrap')},${onCss('cp', pm, '.wrap')}{background:#111;color:#fff;border-color:#111}
#ct-EXCHANGE:checked ~ .wrap .ex,#ct-RETURN:checked ~ .wrap .re{display:block}
#cp-PICKUP:checked ~ .wrap .pk,#cp-SELF_SEND:checked ~ .wrap .ss{display:table}
${seller.map((v) => `#cr-${v}:checked ~ .wrap .fee-c`).join(',')}{display:none}
${seller.map((v) => `#cr-${v}:checked ~ .wrap .fee-s`).join(',')}{display:block}`;
  const ST2 = { REQUESTED: '신청', COLLECTING: '회수중', COLLECTED: '회수 완료', RESHIPPING: '재배송중', COMPLETED: '완료', REJECTED: '거부', WITHDRAWN: '철회' };
  page('claim.html', '반품 · 교환 신청', `${radios('ct', ty)}${radios('cr', rs)}${radios('cp', pm)}<div class="wrap my">${myLnb(Mi, 'claim.html')}
    <section class="my-main"><h1 class="pt">반품 · 교환 신청 <small>${o.order_no} · ${esc(Mi.member_name)}님</small></h1>
      ${brandGroup(brandOf(it.brand_id), itemRow(it, { status: `<b>${ST[it.status]}</b>` }), '배송 완료 후 7일 안에 신청할 수 있습니다')}
      <div class="two-col"><div>
        <section class="box"><h3>신청 유형</h3><div class="chips">${rlabels('ct', ty)}</div>
          <div class="ex"><p class="sub">교환은 같은 상품의 다른 옵션만 가능합니다(다른 상품은 반품 후 다시 주문).</p><select>${by('product_option', (o) => o.product_code === it.product_code && o.option_no !== it.option_no).map((o) => { const c = colorsOf(o.product_code).find((x) => x.color_no === o.color_no); const z = one('product_size', (x) => x.product_code === o.product_code && x.size_no === o.size_no); const q = (one('product_option_stock', (x) => x.product_code === o.product_code && x.option_no === o.option_no) || {}).stock_qty || 0; return `<option${q ? '' : ' disabled'}>${esc(c.brand_color_name)} / ${esc(z.size_label)}${q ? '' : ' (품절)'}</option>`; }).join('') || '<option>바꿀 수 있는 다른 옵션이 없습니다</option>'}</select><span class="sub">옵션 재고에 있는 옵션만 · 교환 승인 때 교환 옵션 재고 차감</span></div></section>
        <section class="box"><h3>신청 사유</h3><div class="chips">${rlabels('cr', rs)}</div>
          <textarea class="ta" rows="3">${esc(cl.claim_reason)}</textarea>
          <p class="fee fee-c">고객 사유: 반품 배송비 <b>${won(pol.return_shipping_fee)}원</b>(편도)을 환불 금액에서 차감합니다. 교환이면 왕복 <b>${won(pol.exchange_shipping_fee)}원</b>을 따로 결제합니다.</p>
          <p class="fee fee-s">판매자 사유: 반품·교환 배송비를 받지 않습니다(브랜드가 검수 후 귀책을 바꿀 수 있음).</p></section>
        <section class="box"><h3>회수 방법</h3><div class="chips">${rlabels('cp', pm)}</div>
          <table class="tb kv pk"><tr><th>회수지</th><td>${esc(pk.pickup_name)} · ${masked}<br>(${pk.pickup_zipcode}) ${esc(pk.pickup_address1)} ${esc(pk.pickup_address2)}</td></tr><tr><th>회수 택배</th><td>브랜드 지정 택배사가 방문 회수(회수 송장 자동 등록)</td></tr></table>
          <table class="tb kv ss"><tr><th>보낼 주소</th><td>(${pol.return_zipcode}) ${esc(pol.return_address1)} ${esc(pol.return_address2 || '')}</td></tr><tr><th>회수 송장</th><td><select><option>CJ대한통운</option><option>롯데택배</option></select><input class="in sm" placeholder="송장 번호"></td></tr></table></section>
        <section class="box re"><h3>환불 계좌 <small>가상계좌 결제라 계좌로 환불</small></h3><table class="tb kv"><tr><th>환불 계좌</th><td>${({ '088': '신한은행', '004': 'KB국민은행', '020': '우리은행' })[ra.bank_code] || ra.bank_code} ***-***-**1234 · ${esc(ra.account_holder)} <small>예금주 확인 ${ra.holder_verified_at.slice(0, 10)}</small></td></tr></table></section>
      </div>
      <aside class="sum-box"><h3>예상 환불 금액</h3><dl><dt>상품 금액</dt><dd>${won(it.sale_price)}원</dd><dt>반품 배송비</dt><dd class="fee-c" style="display:block">−${won(pol.return_shipping_fee)}원</dd></dl>
        <div class="sum-tot"><span>환불 예정</span><b>${won(it.sale_price - pol.return_shipping_fee)}원</b></div><p class="sub">브랜드 검수 후 승인 수량만큼 환불. 다시 팔 수 있는 수량은 재고로 되돌림(재입고 수량).</p>
        <a class="btn blk full" href="mypage-orders.html">신청하기</a>
        <div class="tl"><b>기초 데이터의 실제 진행 기록</b>${hist.map((h) => `<div><span>${h.created_at.slice(5, 16)}</span><b>${ST2[h.status]}</b><small>${{ CUSTOMER: '고객', BRAND: '브랜드', SYSTEM: '자동', ADMIN: '운영자' }[h.actor_type]}${h.reason ? ' · ' + esc(h.reason) : ''}</small></div>`).join('')}</div></aside></div>
    </section></div>`, ['order_item', 'delivery_claim', 'delivery_claim_item', 'delivery_claim_pickup', 'delivery_claim_history', 'brand_shipping_policy', 'member_refund_account', 'payment', 'payment_cancel_item'], css);
}

// ---------- 13. 리뷰 쓰기 (별점 라디오) ----------
{
  const H = MEM('hyunwoo88');
  const it = one('order_item', (i) => i.order_no === '20261009000001' && i.item_no === 2);
  const bd = one('member_body', (x) => x.member_id === H.member_id);
  const p = pOf(it.product_code);
  const star = [5, 4, 3, 2, 1];
  const css = `.stars{display:inline-flex;flex-direction:row-reverse;gap:4px}.stars label{font-size:30px;color:#ddd}.stars label::before{content:'★'}
.stars .tg:checked ~ label,.stars label:hover,.stars label:hover ~ label{color:#111}`;
  page('review-write.html', '리뷰 쓰기', `<div class="wrap my">${myLnb(H, 'review-write.html')}
    <section class="my-main"><h1 class="pt">리뷰 쓰기 <small>${it.order_no} · 배송 완료 후 90일까지</small></h1>
      ${brandGroup(brandOf(it.brand_id), itemRow(it), '구매자만, 주문 상세 1줄에 리뷰 1개')}
      <section class="box"><h3>별점</h3><div class="stars">${star.map((n) => `<input type="radio" class="tg" name="st" id="st${n}"${n === 4 ? ' checked' : ''}><label for="st${n}" title="${n}점"></label>`).join('')}</div></section>
      <section class="box"><h3>사이즈는 어땠나요?</h3><div class="chips">${[['SMALL', '작아요'], ['TRUE_TO_SIZE', '정사이즈'], ['LARGE', '커요']].map(([v, n], i) => `<input type="radio" class="tg" name="fit" id="fit${i}"${i === 1 ? ' checked' : ''}><label for="fit${i}" class="chip">${n}</label>`).join('')}</div><p class="sub">신발이면 발볼(좁아요/보통/넓어요)도 묻습니다. 상품 집계의 사이즈 평가 수에 더해집니다.</p></section>
      <section class="box"><h3>내용</h3><textarea class="ta" rows="6" placeholder="소재, 핏, 색감을 알려 주세요 (20자 이상)">허리 핏이 깔끔하고 세미 와이드라 신발 가리지 않아요. 평소 32 입는데 정사이즈입니다.</textarea></section>
      <section class="box"><h3>사진 <small>최대 5장 · 포토 리뷰</small></h3><div class="ups">${[0, 1, 2, 3, 4].map((i) => (i === 0 ? `<div class="up">${pimg(p, 200, 200)}</div>` : '<label class="up add">+<input type="file" accept="image/*" hidden></label>')).join('')}</div></section>
      <section class="box"><h3>체형 정보</h3><table class="tb kv"><tr><th>내 체형</th><td>${bd.height_cm}cm · ${bd.weight_kg}kg · 평소 상의 ${bd.top_size} · 하의 ${bd.bottom_size}</td></tr></table>
        <div class="agree"><input type="checkbox" class="tg ckb" id="bp"${bd.is_review_public === 'Y' ? ' checked' : ''}><label for="bp" class="ck"></label><label for="bp">리뷰에 체형 공개 <small>(회원 체형의 기본값, 리뷰에는 작성 당시 체형을 복사해 저장)</small></label></div></section>
      <div class="btns"><a class="btn" href="mypage-orders.html">취소</a><a class="btn blk" href="product.html#review">등록하기</a></div>
    </section></div>`, ['order_item', 'product_review', 'product_review_image', 'member_body', 'product_stat'], css);
}

// ---------- 14. 찜 · 재입고 알림 · 쿠폰 · 포인트 (탭) ----------
{
  const tb = [['lk', '찜한 상품'], ['bl', '찜한 브랜드'], ['ra', '재입고 알림'], ['cp', '쿠폰'], ['pt', '포인트']];
  const css = `${onCss('bt2', tb, '.wrap')}{border-bottom:2px solid #111;color:#111}
${tb.map(([v]) => `#bt2-${v}:checked ~ .wrap .tp-${v}`).join(',')}{display:block}`;
  const likes = by('product_like', (x) => x.member_id === M.member_id).map((l) => ({ l, p: pOf(l.product_code) }));
  const bls = by('brand_like', (x) => x.member_id === M.member_id).map((l) => brandOf(l.brand_id));
  const ras = by('product_restock_alert', (x) => x.member_id === M.member_id);
  const cps = by('member_coupon', (x) => x.member_id === M.member_id).map((mc) => ({ mc, c: one('coupon', (c) => c.coupon_code === mc.coupon_code) }));
  const ph = by('member_point_history', (x) => x.member_id === M.member_id).sort((a, b) => b.history_no - a.history_no);
  const CT = { EARN_ORDER: '구매 적립', EARN_REVIEW: '리뷰 적립', EARN_EVENT: '이벤트 적립', USE: '사용', USE_CANCEL: '사용 취소', REVOKE: '적립 회수', EXPIRE: '소멸', ADJUST: '운영자 조정' };
  const CS = { ACTIVE: '사용 가능', USED: '사용 완료', EXPIRED: '기간 만료', REVOKED: '회수' };
  page('mypage-benefit.html', '찜 · 쿠폰 · 포인트', `${radios('bt2', tb)}<div class="wrap my">${myLnb(M, 'mypage-benefit.html')}
    <section class="my-main"><h1 class="pt">찜 · 재입고 알림 · 쿠폰 · 포인트</h1><div class="auth-tabs l">${rlabels('bt2', tb, 'at')}</div>
      <div class="t-pane tp-lk"><div class="grid g4">${likes.map(({ l, p }) => card(p).replace('<div class="c-meta">', `<div class="c-meta">찜할 때 ${won(l.liked_price)}원${p.sale_price < l.liked_price ? ` → <b>${won(l.liked_price - p.sale_price)}원 내림</b>` : ' · 가격 변동 없음'} · `)).join('')}</div><p class="sub">찜 당시 판매가를 저장해 두고 가격이 내리면 알림(회원 알림 설정의 찜 알림).</p></div>
      <div class="t-pane tp-bl"><div class="brands b3">${bls.map((b) => `<div class="brand-tile"><a href="brand.html"><b>${esc(b.brand_name_en)}</b><span>${esc(b.brand_name_ko)}</span></a><input type="checkbox" class="tg" id="bl-${b.brand_id}" checked><label for="bl-${b.brand_id}" class="like"><i></i><span>${b.like_count}</span></label></div>`).join('')}</div></div>
      <div class="t-pane tp-ra">${ras.map((r) => { const p = pOf(r.product_code); const o = one('product_option', (x) => x.product_code === r.product_code && x.option_no === r.option_no); const c = colorsOf(p.product_code).find((x) => x.color_no === o.color_no); const z = one('product_size', (x) => x.product_code === p.product_code && x.size_no === o.size_no); return `<div class="row"><a href="product.html" class="thumb">${pimg(p, 180, 240)}</a><div class="row-tx"><div class="c-brand">${esc(brandOf(p.brand_id).brand_name_en)}</div><a>${esc(p.product_name)}</a><div class="opt-tx">${esc(c.brand_color_name)} / ${esc(z.size_label)} · 신청 ${r.created_at.slice(0, 10)}</div></div><div class="row-st">${r.notified_at ? `<b>알림 보냄</b><br><small>${r.notified_at.slice(0, 16)} 재입고</small><br><span class="btn sm">다시 신청</span>` : '<b>대기 중</b>'}</div></div>`; }).join('')}<p class="sub">품절 옵션에만 신청 · 재고가 0에서 다시 생기면 한 번 알림.</p></div>
      <div class="t-pane tp-cp"><div class="cps">${cps.map(({ mc, c }) => `<div class="cpn${mc.status === 'ACTIVE' ? '' : ' off'}"><b>${c.discount_type === 'AMOUNT' ? won(c.discount_value) + '원' : c.discount_value + '%'}</b><span>${esc(c.coupon_name)}</span><small>${won(c.min_order_amount)}원 이상 · ~${mc.expires_at.slice(0, 10)}</small><em>${CS[mc.status]}</em></div>`).join('')}</div>
        <div class="cp-in"><input class="in" placeholder="쿠폰 번호 입력"><span class="btn">등록</span></div></div>
      <div class="t-pane tp-pt"><div class="pt-bal"><span>사용 가능 포인트</span><b>${won(ptOf(M.member_id))}P</b><small>30일 안에 소멸 예정 ${won(ph.filter((h) => h.expires_at && h.remaining_point > 0 && h.expires_at >= TODAY && h.expires_at < TODAY30).reduce((a, h) => a + h.remaining_point, 0))}P</small></div>
        <table class="tb"><tr><th>일시</th><th>내용</th><th class="r">변경</th><th class="r">잔액</th><th>남은 포인트 · 만료</th></tr>
        ${ph.map((h) => `<tr><td>${h.created_at.slice(0, 16)}</td><td>${CT[h.change_type]}${h.reason ? ` · ${esc(h.reason)}` : ''}${h.order_no ? `<br><small>${h.order_no}</small>` : ''}</td><td class="r">${h.change_point > 0 ? '+' : ''}${won(h.change_point)}</td><td class="r">${won(h.after_point_balance)}</td><td>${h.expires_at ? `${won(h.remaining_point)}P · ${h.expires_at.slice(0, 10)}` : '-'}</td></tr>`).join('')}</table>
        <p class="sub">적립 후 1년 소멸, 만료가 빠른 적립분부터 사용.</p></div>
    </section></div>`, ['product_like', 'brand_like', 'product_restock_alert', 'member_coupon', 'coupon', 'member_point', 'member_point_history'], css);
}

// ---------- 15. 회원 정보 (탭) ----------
{
  const tb = [['me', '회원 정보'], ['ad', '배송지'], ['ra', '환불 계좌'], ['bd', '체형'], ['nt', '알림 설정'], ['sc', '소셜 연동'], ['gr', '등급']];
  const css = `${onCss('it', tb, '.wrap')}{border-bottom:2px solid #111;color:#111}
${tb.map(([v]) => `#it-${v}:checked ~ .wrap .ti-${v}`).join(',')}{display:block}`;
  const addrs = by('member_address', (a) => a.member_id === M.member_id);
  const bd = one('member_body', (x) => x.member_id === M.member_id);
  const ns = one('member_notification_setting', (x) => x.member_id === M.member_id);
  const grades = [...T.member_grade].sort((a, b) => a.grade_level - b.grade_level);
  const g = one('member_grade', (x) => x.grade_code === M.grade_code);
  const sw = (id, on, label, sub = '') => `<div class="swr"><input type="checkbox" class="tg" id="${id}"${on ? ' checked' : ''}><label for="${id}" class="sw-t"></label><label for="${id}">${label}${sub ? ` <small>${sub}</small>` : ''}</label></div>`;
  page('mypage-info.html', '회원 정보', `${radios('it', tb)}<div class="wrap my">${myLnb(M, 'mypage-info.html')}
    <section class="my-main"><h1 class="pt">회원 정보</h1><div class="auth-tabs l">${rlabels('it', tb, 'at')}</div>
      <div class="t-pane ti-me"><table class="tb kv"><tr><th>아이디</th><td>${M.member_id} <small>변경 불가</small></td></tr><tr><th>이름</th><td>${esc(M.member_name)} <small>본인인증 결과</small></td></tr><tr><th>휴대폰</th><td>${masked} <span class="btn sm">재인증</span></td></tr>
        <tr><th>이메일</th><td>${esc(M.email)} <small>인증 완료 ${M.email_verified_at.slice(0, 10)}</small> <span class="btn sm">변경</span></td></tr><tr><th>닉네임</th><td>${dupField('nk2', '', 'nickname', M.nickname, M.member_id, '바꾼 뒤 30일 재변경 불가(회원 닉네임 변경일시)', '닉네임')}</td></tr>
        <tr><th>비밀번호</th><td><span class="btn sm">비밀번호 변경</span> <small>최근 3개는 다시 쓸 수 없음 · 바꾸면 다른 기기 자동 로그인 해제</small></td></tr></table>
        <details class="acc"><summary>회원 탈퇴</summary><p>탈퇴하면 개인정보는 바로 파기되고 주문·결제 기록만 법정 기간(5년) 보관됩니다. 남은 포인트는 소멸합니다.</p><select>${['LOW_USAGE 이용 빈도 낮음', 'NO_PRODUCT 원하는 상품 없음', 'PRICE 가격 불만', 'DELIVERY 배송 불만', 'SERVICE 서비스 불만', 'PRIVACY 개인정보 우려', 'REJOIN 재가입 예정', 'ETC 기타'].map((x) => `<option>${x.split(' ').slice(1).join(' ')}</option>`).join('')}</select><span class="btn sm">탈퇴하기</span></details></div>
      <div class="t-pane ti-ad">${addrs.map((a) => `<div class="adr-card"><b>${esc(a.address_name)}</b>${a.is_default === 'Y' ? ' <span class="tag">기본</span>' : ''}<p>${esc(a.recipient_name)} · ${masked}<br>(${a.zipcode}) ${esc(a.address1)} ${esc(a.address2)}<br><small>${esc(a.delivery_request || '')}</small></p><span class="lnk">수정</span> <span class="lnk">삭제</span></div>`).join('')}<span class="btn">+ 배송지 추가 <small>(최대 20개)</small></span></div>
      <div class="t-pane ti-ra"><p class="sub">등록된 환불 계좌가 없습니다. 가상계좌 결제 취소·비회원 환불 때 씁니다(계좌번호 암호화 저장, 예금주 조회 후 등록).</p><div class="cp-in"><select><option>은행 선택</option><option>KB국민은행</option><option>신한은행</option></select><input class="in" placeholder="계좌번호"><input class="in" placeholder="예금주" value="${esc(M.member_name)}"><span class="btn">예금주 확인</span></div></div>
      <div class="t-pane ti-bd"><div class="body-in"><label class="fl">키<input class="in" value="${bd.height_cm}"> cm</label><label class="fl">몸무게<input class="in" value="${bd.weight_kg}"> kg</label><label class="fl">상의<input class="in" value="${bd.top_size}"></label><label class="fl">하의<input class="in" value="${bd.bottom_size}"></label><label class="fl">신발<input class="in" value="${bd.shoe_size_mm}"> mm</label></div>${sw('rvp', bd.is_review_public === 'Y', '리뷰 쓸 때 체형 공개를 기본으로')}</div>
      <div class="t-pane ti-nt">${sw('n1', ns.is_sms_marketing === 'Y', '문자 광고 수신')}${sw('n2', ns.is_email_marketing === 'Y', '이메일 광고 수신', '이메일 인증 회원만')}${sw('n3', ns.is_push_marketing === 'Y', '앱 푸시 광고 수신')}${sw('n4', ns.is_night_push_marketing === 'Y', '야간(21~8시) 광고 푸시', '앱 푸시 동의가 있어야 함')}${sw('n5', ns.is_like_alert === 'Y', '찜 알림', '가격 인하·재입고, 정보성')}<p class="sub">수신 동의일 ${ns.marketing_agreed_at.slice(0, 10)} · 2년마다 재확인 안내. 주문·배송 알림은 동의와 상관없이 보냅니다.</p></div>
      <div class="t-pane ti-sc">${['카카오', '네이버', 'Google', 'Apple', 'Facebook', 'Instagram'].map((n) => `<div class="swr"><b class="soc-n">${n}</b><span class="btn sm">연동하기</span></div>`).join('')}<p class="sub">가입은 아이디·비밀번호로, 소셜은 가입 후 연동만(연동한 계정으로 로그인). 비밀번호가 있어 언제든 해제할 수 있습니다.</p></div>
      <div class="t-pane ti-gr"><div class="grades">${grades.map((x) => `<div class="gd${x.grade_code === g.grade_code ? ' on' : ''}"><b>${x.grade_name}</b><small>${won(x.min_score)}점 이상</small><span>적립 ${x.point_rate}%</span><p>${esc(x.slogan)}</p></div>`).join('')}</div>
        <table class="tb kv"><tr><th>${g.grade_name} 혜택</th><td>${by('member_grade_benefit', (b) => b.grade_code === g.grade_code).map((b) => esc(b.title)).join('<br>')}</td></tr><tr><th>산정 기준</th><td>최근 6개월 배송 완료 금액 + 활동 포인트, 매월 1일 재산정</td></tr></table></div>
    </section></div>`, ['member_account', 'member_address', 'member_refund_account', 'member_body', 'member_notification_setting', 'member_social_account', 'member_grade', 'member_grade_benefit', 'member_password_history', 'member_withdrawal'], css);
}

// ---------- 16. 브랜드 목록 (유형 거르기, A~Z) ----------
{
  const tp = [['all', '전체'], ['DESIGNER', '디자이너'], ['IMPORT', '수입'], ['OWN', '자체']];
  const bs = [...T.brand].sort((a, b) => a.brand_name_en.localeCompare(b.brand_name_en));
  const css = `${onCss('bty', tp, '.wrap')}{background:#111;color:#fff;border-color:#111}
${tp.slice(1).map(([v]) => `#bty-${v}:checked ~ .wrap .brow:not([data-t="${v}"])`).join(',')}{display:none}`;
  const letters = [...new Set(bs.map((b) => b.brand_name_en[0]))];
  page('brands.html', '브랜드 목록', `${radios('bty', tp)}<div class="wrap"><h1 class="pt">BRAND <small>${bs.length}개 입점 브랜드</small></h1>
    <div class="flt"><div class="chips">${rlabels('bty', tp)}</div><div class="az">${'ABCDEFGHIJKLMNOPQRSTUVWXYZ'.split('').map((l) => (letters.includes(l) ? `<a href="#az-${l}">${l}</a>` : `<span>${l}</span>`)).join('')}</div></div>
    ${bs.map((b) => { const ps = visible.filter((p) => p.brand_id === b.brand_id); return `<div class="brow" data-t="${b.brand_type}" id="az-${b.brand_name_en[0]}"><a href="brand.html" class="brow-n"><b>${esc(b.brand_name_en)}</b><span>${esc(b.brand_name_ko)} · ${{ DESIGNER: '디자이너', OWN: '자체', IMPORT: '수입' }[b.brand_type]} · 상품 ${ps.length}</span><small>${esc(b.description)}</small></a>
      <div class="brow-p">${ps.slice(0, 4).map((p) => `<a href="product.html">${pimg(p, 240, 320)}</a>`).join('')}</div>${like(b.like_count, 'btn-like')}</div>`; }).join('')}
  </div>`, ['brand', 'brand_like', 'product'], css);
}

// ---------- 17. 검색 결과 ("울") ----------
{
  const q = '울';
  const hits = visible.filter((p) => p.product_name.includes(q) || by('product_material', (m) => m.product_code === p.product_code && m.material_code === 'WOOL').length);
  const so = [['n', '신상품순'], ['l', '인기순'], ['pa', '낮은 가격순'], ['pd', '높은 가격순']];
  const css = `${onCss('sso', so, '.wrap')}{color:#111;font-weight:700}
${so.map(([v]) => `#sso-${v}:checked ~ .wrap .card{order:var(--o-${v})}`).join('\n')}`;
  // 연관 검색어: 사용 중인 행만, 운영자 지정 먼저, 그다음 함께 검색 수 5 이상을 많은 순으로 최대 10개
  const rel = by('search_related_keyword', (r) => r.keyword === q && r.is_active === 'Y' && (r.is_pinned === 'Y' || r.co_search_count >= 5))
    .sort((a, b) => (b.is_pinned === 'Y') - (a.is_pinned === 'Y') || b.co_search_count - a.co_search_count).slice(0, 10);
  page('search.html', '검색 결과', `${radios('sso', so)}<div class="wrap"><div class="sq"><input type="search" value="${q}"><span class="btn blk">검색</span></div>
    ${rel.length ? `<div class="flt"><span class="sub">연관 검색어</span>${rel.map((r) => `<span class="chip">${esc(r.related_keyword)}</span>`).join('')}</div>` : ''}
    <h1 class="pt">'${q}' 검색 결과 <small>상품 ${hits.length}개 · 상품 이름과 소재(표준 소재 울)에서 찾음</small></h1>
    <div class="sortbar">${rlabels('sso', so, 'srt')}</div><div class="grid g5">${hits.map((p) => card(p)).join('')}</div></div>`, ['product', 'product_material', 'product_std_material', 'product_stat', 'brand', 'search_log', 'search_related_keyword'], css);
}

// ===================== 브랜드 관리자 =====================
const BU = (id) => one('brand_user', (u) => u.brand_user_id === id);
const pageP = (file, title, user, body, tables, css = '') => {
  const u = BU(user), sel = one('seller', (s) => s.seller_id === u.seller_id);
  const brands = by('brand', (b) => b.seller_id === sel.seller_id);
  const navs = [['partner-index.html', '대시보드'], ['partner-products.html', '상품 관리'], ['partner-product-new.html', '상품 등록'], ['partner-orders.html', '주문 · 출고'], ['partner-claims.html', '취소 · 반품 · 교환'], ['partner-reviews.html', '리뷰 관리'], ['partner-settlement.html', '정산']];
  const who = [...credits]; credits = new Set();
  fs.writeFileSync(OUT + file, `<!doctype html>
<html lang="ko"><head><meta charset="utf-8"><meta name="viewport" content="width=1920"><title>${esc(title)} · FASHION MALL PARTNER 시안</title><link rel="stylesheet" href="style.css">${css ? `<style>\n${css}\n</style>` : ''}</head>
<body class="pt-body">${demoBar(file)}
<div class="p-top"><a class="logo" href="partner-index.html">FASHION MALL <span>PARTNER</span></a><select class="p-brand">${brands.length > 1 ? '<option>전체 브랜드</option>' : ''}${brands.map((b) => `<option>${esc(b.brand_name_en)}</option>`).join('')}</select>
  <span class="p-who">${esc(sel.seller_name)} · <b>${esc(u.brand_user_name)}</b> (${u.role_type === 'MASTER' ? '대표 관리자' : '담당자'} · B:${u.brand_user_id})</span><a class="lnk" href="index.html">쇼핑몰 보기</a></div>
<div class="p-wrap"><nav class="p-nav">${navs.map(([f, n]) => `<a href="${f}"${f === file || (f === 'partner-products.html' && file === 'partner-product-edit.html') ? ' class="on"' : ''}>${n}</a>`).join('')}<div class="p-nav-f">고객 정보를 열면 접속 기록이 남습니다(2년 보관)</div></nav>
<main class="p-main"><h1 class="pt">${esc(title)}</h1>${body}
<div class="ft-tables p"><b>이 화면이 쓰는 테이블</b> ${tables.map((t) => `<code>${t}</code>`).join(' ')}</div>${who.length ? `<p class="credit sub">사진: Unsplash — ${who.map(esc).join(', ')}</p>` : ''}</main></div></body></html>`);
};
const NOON = by('brand', (b) => b.seller_id === 'noon-company').map((b) => b.brand_id);
const SET = (t) => `<span class="st st-${t}">`;

// ---------- P1. 대시보드 (눈컴퍼니 대표 관리자) ----------
{
  const its = by('order_item', (i) => NOON.includes(i.brand_id));
  const ps = T.product.filter((p) => NOON.includes(p.brand_id));
  const rvs = by('product_review', (r) => ps.some((p) => p.product_code === r.product_code));
  const noReply = rvs.filter((r) => !one('product_review_reply', (x) => x.order_no === r.order_no && x.item_no === r.item_no));
  const st11 = one('settlement', (s) => s.seller_id === 'noon-company' && s.settle_ym === '202611');
  const kpi = [['출고 준비', its.filter((i) => ['ORDERED', 'PREPARING'].includes(i.status)).length, 'partner-orders.html'], ['배송중', its.filter((i) => i.status === 'SHIPPING').length, 'partner-orders.html'], ['배송 완료(확정 대기)', its.filter((i) => i.status === 'DELIVERED').length, 'partner-orders.html'], ['취소 요청', by('order_cancel_request', (c) => NOON.includes(c.brand_id) && c.status === 'REQUESTED').length, 'partner-claims.html'], ['반품 · 교환 요청', by('delivery_claim', (c) => NOON.includes(c.brand_id) && c.status === 'REQUESTED').length, 'partner-claims.html'], ['검수 대기 · 반려', ps.filter((p) => p.inspect_status !== 'APPROVED').length, 'partner-products.html'], ['리뷰 미답변', noReply.length, 'partner-reviews.html'], ['11월 정산 지급 예정', won(st11.settle_amount) + '원', 'partner-settlement.html']];
  const recent = by('order_item', (i) => NOON.includes(i.brand_id)).sort((a, b) => (a.order_no < b.order_no ? 1 : -1)).slice(0, 6);
  pageP('partner-index.html', '대시보드', 'an_admin', `<div class="kpis">${kpi.map(([k, v, f]) => `<a class="kpi" href="${f}"><span>${k}</span><b>${v}</b></a>`).join('')}</div>
    <div class="two-col eq"><section class="box"><h3>최근 주문</h3><table class="tb"><tr><th>주문 번호</th><th>상품</th><th>상태</th><th class="r">금액</th></tr>${recent.map((i) => `<tr><td>${i.order_no}</td><td style="text-align:left">${esc(brandOf(i.brand_id).brand_name_en)} · ${esc(i.product_name)} (${esc(i.brand_color_name)}/${esc(i.size_label)})</td><td>${ST[i.status]}</td><td class="r">${won(i.sale_price * i.quantity)}</td></tr>`).join('')}</table></section>
      <section class="box"><h3>알림</h3><ul class="noti">${(() => {
        const SS = { CALCULATED: '집계', CONFIRMED: '확정', PAID: '지급 완료', HELD: '보류' };
        const com = by('seller_commission', (x) => x.seller_id === 'noon-company').sort((a, b) => (a.applied_from < b.applied_from ? 1 : -1));
        const rej = by('product_inspect_history', (h) => h.action_type === 'REJECT' && ps.some((p) => p.product_code === h.product_code));
        const ra = by('product_restock_alert', (r) => !r.notified_at && ps.some((p) => p.product_code === r.product_code));
        const IS = { PENDING: '검수 대기', APPROVED: '승인', REJECTED: '반려' };
        return [`<li><b>정산</b> ${+st11.settle_ym.slice(4)}월 정산 ${SS[st11.status]} · 지급 예정일 ${st11.pay_due_date}</li>`,
          com[0] ? `<li><b>수수료</b> ${com[0].applied_from} 주문부터 수수료율 ${Number(com[0].commission_rate)}%${com[1] ? ` (이전 ${Number(com[1].commission_rate)}%)` : ''} · ${esc(com[0].reason || '')}</li>` : '',
          ...rej.map((h) => { const p = pOf(h.product_code); return `<li><b>검수</b> ${esc(p.product_name)}: 반려(${esc(h.reason)}) → 지금 ${IS[p.inspect_status]}</li>`; }),
          `<li><b>재입고</b> 재입고 알림 대기 ${ra.length}건</li>`].join('');
      })()}</ul></section></div>`, ['order_item', 'order_cancel_request', 'delivery_claim', 'product', 'product_review', 'product_review_reply', 'settlement']);
}

// ---------- P2. 상품 관리 (검수 상태 거르기, 옵션 재고 펼치기) ----------
{
  const ps = T.product.filter((p) => NOON.includes(p.brand_id));
  const tf = [['all', '전체'], ['APPROVED', '승인'], ['PENDING', '검수 대기'], ['REJECTED', '반려'], ['hist', '반려 이력 있음']];
  const css = `${onCss('ins', tf, '.p-tb-w')}{background:#111;color:#fff;border-color:#111}
${['APPROVED', 'PENDING', 'REJECTED'].map((v) => `#ins-${v}:checked ~ .p-tb-w .prow:not([data-i="${v}"])`).join(',')},#ins-hist:checked ~ .p-tb-w .prow:not([data-h="Y"]){display:none}`;
  const IS = { PENDING: '검수 대기', APPROVED: '승인', REJECTED: '반려' };
  pageP('partner-products.html', '상품 관리', 'an_admin', `${radios('ins', tf)}<div class="p-tb-w"><div class="flt"><div class="chips">${rlabels('ins', tf)}</div><a class="btn blk" href="partner-product-new.html">+ 상품 등록</a></div>
    <table class="tb p-tb"><tr><th></th><th>상품 코드</th><th>상품</th><th>판매가</th><th>검수</th><th>판매 상태</th><th>재고</th><th>찜 · 리뷰</th><th></th></tr>
    ${ps.map((p) => { const ih = by('product_inspect_history', (h) => h.product_code === p.product_code).sort((a, b) => a.history_no - b.history_no); const opts = by('product_option', (o) => o.product_code === p.product_code); const stk = (o) => (one('product_option_stock', (x) => x.product_code === p.product_code && x.option_no === o.option_no) || {}).stock_qty; const tot = opts.reduce((a, o) => a + stk(o), 0); const s = statOf(p.product_code); const cols = colorsOf(p.product_code); const sizes = by('product_size', (z) => z.product_code === p.product_code).sort((a, b) => a.sort_order - b.sort_order);
      return `<tr class="prow" data-i="${p.inspect_status}" data-h="${ih.some((h) => h.action_type === 'REJECT') ? 'Y' : 'N'}"><td><div class="thumb sm">${pimg(p, 120, 160)}</div></td><td>${p.product_code}</td><td style="text-align:left"><b>${esc(brandOf(p.brand_id).brand_name_en)}</b> ${esc(p.product_name)}<br><small>${esc(cat(p.category_code).category_name)} · ${p.gender}</small>
        <details class="acc sm"><summary>옵션 재고 · 검수 이력</summary><table class="tb mini"><tr><th></th>${sizes.map((z) => `<th>${esc(z.size_label)}</th>`).join('')}</tr>${cols.map((c) => `<tr><th>${esc(c.brand_color_name)}</th>${sizes.map((z) => { const o = opts.find((x) => x.color_no === c.color_no && x.size_no === z.size_no); return `<td><input class="in xs" value="${o ? stk(o) : '-'}"></td>`; }).join('')}</tr>`).join('')}</table>
        <ol class="ih">${ih.map((h) => `<li>${h.created_at.slice(0, 16)} <b>${{ REQUEST: '검수 요청', APPROVE: '승인', REJECT: '반려' }[h.action_type]}</b> ${h.actor_type === 'ADMIN' ? '운영자' : '브랜드'}${h.reason ? ` · ${esc(h.reason)}` : ''}</li>`).join('')}</ol></details></td>
        <td>${won(p.sale_price)}<br><s class="sub">${won(p.list_price)}</s></td><td>${SET(p.inspect_status)}${IS[p.inspect_status]}</span>${p.inspect_approved_at ? `<br><small>${p.inspect_approved_at.slice(0, 10)}</small>` : ''}</td><td><select><option${p.status === 'ACTIVE' ? ' selected' : ''}>판매중</option><option${p.status === 'PAUSED' ? ' selected' : ''}>판매 중지</option><option${p.status === 'ENDED' ? ' selected' : ''}>판매 종료</option></select></td><td>${tot}${opts.some((o) => !stk(o)) ? '<br><small>품절 옵션 있음</small>' : ''}</td><td>♡ ${s.like_count || 0} · 리뷰 ${s.review_count || 0}</td><td><a class="btn sm" href="partner-product-edit.html">수정</a></td></tr>`; }).join('')}</table></div>`, ['product', 'product_inspect_history', 'product_option', 'product_option_stock', 'product_color', 'product_size', 'product_stat', 'product_category'], css);
}

// ---------- P3. 상품 등록 · P3-2. 상품 수정 (같은 입력 폼: 등록은 예시 값, 수정은 기초 데이터 1000123 그대로) ----------
{
  const nt = [['CLOTHING', '의류'], ['SHOES', '구두/신발'], ['BAG', '가방'], ['FASHION_ACC', '패션잡화'], ['JEWELRY_WATCH', '귀금속/시계']];
  const de = [['ed', '편집'], ['src', 'HTML'], ['pv', '미리보기']];
  const css = `${onCss('nt', nt, '.p-form')},\n${onCss('de', de, '.p-form')}{background:#111;color:#fff;border-color:#111}
.nf{display:none}${nt.map(([v]) => `#nt-${v}:checked ~ .p-form .nf-${v}`).join(',')}{display:table-row}
${de.map(([v]) => `#de-${v}:checked ~ .p-form .de-p-${v}`).join(',')}{display:block}`;
  const care = ['WASH', 'BLEACH', 'TUMBLE_DRY', 'NATURAL_DRY', 'IRON', 'DRYCLEAN', 'WETCLEAN'];
  const GN = { WASH: '물세탁', BLEACH: '표백', TUMBLE_DRY: '건조기', NATURAL_DRY: '자연 건조', IRON: '다림질', DRYCLEAN: '드라이클리닝', WETCLEAN: '웨트클리닝' };
  const PN = { OUTER: '겉감', LINING: '안감', FILLING: '충전재', UPPER: '갑피', SOLE: '밑창' };
  const MATS = [...T.product_std_material].sort((a, c) => a.sort_order - c.sort_order).map((m) => m.material_name);
  const row = (k, v, cls = '') => `<tr${cls ? ` class="nf ${cls}"` : ''}><th>${k}</th><td>${v}</td></tr>`;
  const inp = (v = '', ph = '') => `<input class="in" value="${esc(v)}" placeholder="${esc(ph)}">`;
  const sel = (opts, cur) => `<select>${opts.map((o) => `<option${o === cur ? ' selected' : ''}>${esc(o)}</option>`).join('')}</select>`;
  const req = (types) => types.map((t) => `nf-${t}`).join(' ');
  const chk = (id, on, label) => `<input type="checkbox" class="tg" id="${id}"${on ? ' checked' : ''}><label for="${id}" class="chip">${label}</label>`;
  const form = (V) => `${radios('nt', nt, Math.max(0, nt.findIndex(([v]) => v === V.notice.type)))}${radios('de', de)}<div class="p-form">${V.head || ''}
    <section class="box"><h3>기본 정보</h3><table class="tb kv">${row('상품 코드', V.code ? `<b>${V.code}</b> <small>변경 불가 · 상품 주소에 쓰임</small>` : '<small>저장할 때 발급(숫자, 변경 불가)</small>')}
      ${row('브랜드', V.code ? `<b>${esc(brandOf(V.brand).brand_name_en)}</b> <small>등록 뒤 변경 불가(주문·정산이 브랜드 단위)</small>` : sel(NOON.map((id) => brandOf(id).brand_name_en), brandOf(V.brand).brand_name_en))}
      ${row('카테고리', V.cats.map((c) => `<select><option>${esc(c)}</option></select>`).join('') + ' <small>말단 카테고리 1개 · 고시 유형 기본값과 실측 항목이 따라옴</small>')}
      ${row('상품 이름', inp(V.name))}${row('브랜드 품번', inp(V.styleNo) + ' <small>브랜드 안에서 중복 불가</small>')}${row('성별', ['WOMEN', 'MEN', 'UNISEX'].map((g, i) => `<input type="radio" class="tg" name="gd" id="gd${i}"${g === V.gender ? ' checked' : ''}><label for="gd${i}" class="chip">${g}</label>`).join(''))}
      ${row('가격', `정가 ${inp(V.list)} 판매가 ${inp(V.sale)} <small>판매가 ≤ 정가 · 할인율 ${Math.round(((V.list - V.sale) / V.list) * 100)}%는 계산${V.code ? ' · 판매가를 내리면 찜한 고객에게 가격 인하 알림(찜 당시 가격과 비교)' : ''}</small>`)}
      ${row('판매 시작일시', `<input class="in" type="datetime-local" value="${V.saleStart}"> <small>${V.code ? '이미 판매를 시작한 상품' : '검수 승인 후 이 시각부터 노출(예약 오픈)'}</small>`)}${row('단독', chk('ex', V.excl, 'FASHION MALL 단독'))}
      ${V.code ? row('판매 상태', sel(['판매중', '판매 중지', '판매 종료'], { ACTIVE: '판매중', PAUSED: '판매 중지', ENDED: '판매 종료' }[V.status]) + ' <small>품절은 상태가 아니라 옵션 재고 0</small>') : ''}</table></section>
    <section class="box"><h3>이미지 <small>상세페이지 맨 위 갤러리 · 첫 장이 대표 · 컬러를 지정하면 그 컬러를 고를 때 보임</small></h3><div class="ups">${V.images.map((x) => `<div class="up">${img(x.u, 200, 200, 'image', '#eee')}<span class="up-t">${x.t}</span></div>`).join('')}${Array.from({ length: Math.max(1, 5 - V.images.length) }, () => '<label class="up add">+<input type="file" accept="image/*" hidden></label>').join('')}</div>
      <p class="sub">목록 이미지: ${V.listImage ? '따로 지정함' : '지정 안 함 → 대표 이미지를 상품 목록에 씀'} <label class="btn sm">목록 이미지 따로 올리기<input type="file" accept="image/*" hidden></label></p></section>
    <section class="box"><h3>상세 설명 <small>상세페이지 '상품 정보' 영역 · 브랜드가 만든 긴 상세 이미지와 글</small></h3>
      <div class="de-tabs">${rlabels('de', de, 'de-tab')}</div>
      <div class="de-pane de-p-ed"><div class="de-bar"><label class="btn sm">이미지 넣기<input type="file" accept="image/*" multiple hidden></label><span>제목</span><span>본문</span><span><b>B</b></span><span>가운데 정렬</span><span>구분선</span><span class="sub">글은 이 칸에서 바로 고칠 수 있어요</span></div>
        <div class="de-ed detail" contenteditable="true">${detailView(V.detail, V.pc, 720)}</div></div>
      <div class="de-pane de-p-src"><textarea class="de-src" spellcheck="false">${esc(V.detail)}</textarea></div>
      <div class="de-pane de-p-pv"><div class="de-pv detail">${detailView(V.detail, V.pc, 720)}</div></div>
      <p class="sub">저장하면 상품 상세(상품 1:1)의 상세 본문에 HTML 그대로 저장. 상세 이미지는 올리면 이미지 서버 주소가 본문의 &lt;img&gt;로 들어감(이미지를 따로 행으로 두지 않음, 맨 위 갤러리만 상품 갤러리 이미지). 모델 키·착용 사이즈도 본문에. 서버가 저장할 때 허용한 태그만 남김(script·iframe·on으로 시작하는 속성 제거).</p></section>
    <section class="box"><h3>컬러 · 사이즈 · 옵션 재고 <small>옵션 = 컬러 × 사이즈</small></h3>
      <table class="tb kv">${row('컬러', `${V.colors.map((c) => `<span class="chip">${esc(c.name)} <small>표준: ${esc(c.std)}</small>${V.code ? '' : ' ×'}</span>`).join('')} <span class="btn sm">+ 컬러</span>`)}${row('사이즈', `${V.sizes.map((z) => `<span class="chip">${esc(z)}${V.code ? '' : ' ×'}</span>`).join('')} <span class="btn sm">+ 사이즈</span>`)}</table>
      <table class="tb mini"><tr><th>옵션</th><th>추가 금액</th><th>재고</th><th>판매</th></tr>${V.options.map((o, i) => `<tr><td>${esc(o.c)} / ${esc(o.z)}</td><td><input class="in xs" value="${o.extra}"></td><td><input class="in xs" value="${o.stock}"></td><td><input type="checkbox" class="tg" id="op${i}"${o.on ? ' checked' : ''}><label for="op${i}" class="sw-t"></label></td></tr>`).join('')}</table>
      ${V.code ? `<p class="sub">주문·장바구니에 쓰인 컬러·사이즈·옵션은 지우지 않고 판매를 끔(옵션 상태 판매 중지). 재고를 바꾸면 재고 이력에 입고 또는 재고 조정 1행(조정은 사유 필수).</p><p>${inp('', '재고 조정 사유 (예: 실사 결과 1개 파손)')}</p>` : ''}</section>
    <section class="box"><h3>소재 · 세탁 방법</h3><table class="tb kv">${V.mats.map((m) => row(PN[m.part], m.list.map(([n, r]) => `${sel(MATS, n)}${inp(r)}%`).join(' ') + (m.part === 'OUTER' ? ' <small>부위별 합계 100%</small>' : ''))).join('')}
      ${row('세탁 기호', care.map((g) => `<label class="fl in-l">${GN[g]}${sel(['-', ...by('product_std_care', (c) => c.care_group_type === g).map((c) => c.care_name)], V.care[g] || '-')}</label>`).join(''))}</table></section>
    <section class="box"><h3>실측 <small>cm · 카테고리 실측 항목</small></h3><table class="tb mini"><tr><th>사이즈</th>${V.mItems.map((i) => `<th>${esc(i)}</th>`).join('')}</tr>${V.mRows.map((r) => `<tr><th>${esc(r.z)}</th>${r.v.map((v) => `<td><input class="in xs" value="${v}"></td>`).join('')}</tr>`).join('')}</table></section>
    <section class="box"><h3>상품정보제공 고시</h3><div class="chips">${rlabels('nt', nt)}</div><p class="sub">카테고리의 고시 유형 기본값에서 시작, 예외 상품은 바꿈. 유형마다 필수 칸이 다름(DB CHECK).</p>
      <table class="tb kv">${row('종류', inp(V.notice.kind, '예: 숄더백'), req(['BAG', 'FASHION_ACC']))}${row('소재', inp(V.notice.material))}${row('색상', inp(V.notice.color), req(['CLOTHING', 'SHOES', 'BAG']))}${row('치수', inp(V.notice.size))}${row('중량', inp(V.notice.weight, '예: 450g'), req(['JEWELRY_WATCH']))}
        ${row('제조자 · 수입자', inp(V.notice.maker) + ' ' + inp(V.notice.importer, '수입자(수입품만)'))}${row('제조국', inp(V.notice.madeIn))}${row('취급 시 주의사항', inp(V.notice.care))}${row('제조연월', inp(V.notice.ym), req(['CLOTHING']))}${row('주요 사양 · 보증서', inp(V.notice.spec, '예: 무브먼트, 방수') + ' ' + chk('wc', V.notice.warranty, '보증서 제공'), req(['JEWELRY_WATCH']))}
        ${row('품질보증기준', inp(V.notice.quality) + (V.code ? '' : ' <small>브랜드 기본값 복사</small>'))}${row('A/S 책임자 · 전화', inp(V.notice.asName) + inp(V.notice.asPhone))}</table></section>
    <div class="btns">${V.buttons}</div><p class="sub">${V.foot}</p></div>`;
  const TB = ['product', 'product_detail', 'product_image', 'product_color', 'product_size', 'product_option', 'product_option_stock', 'product_material', 'product_care', 'product_size_measure', 'product_notice', 'product_inspect_history', 'product_category', 'product_std_color', 'product_std_material', 'product_std_care', 'product_measure_item', 'brand'];
  const catChain = (code) => { const out = []; for (let c = code; c; c = cat(c).parent_code) out.unshift(cat(c).category_name); return out; };

  // 등록: 예시 값
  const b = brandOf('atelier-noon');
  const items = by('product_measure_item', (m) => m.item_type === 'CLOTHING').sort((a, c) => a.sort_order - c.sort_order).slice(0, 4);
  pageP('partner-product-new.html', '상품 등록', 'an_admin', form({
    brand: b.brand_id, cats: catChain('COAT'), name: '캐시미어 블렌드 롱 코트', styleNo: 'AN26FW-CT02', gender: 'WOMEN', list: 458000, sale: 389000, saleStart: '2026-12-10T10:00', excl: false, pc: '1000123',
    images: [{ u: PHOTO['1000123'][1], t: '대표' }, { u: PHOTO['1000123'][2], t: '추가 · 공통' }],
    detail: '<h3>캐시미어 블렌드 롱 코트</h3><p>울 70%, 캐시미어 30% 블렌드 원단으로 가볍고 따뜻한 롱 코트입니다.</p><img src="https://cdn.example.com/upload/an_admin/detail-01.jpg"><p>모델 170cm, M 착용</p>',
    colors: [{ name: '카멜', std: '브라운' }, { name: '차콜', std: '그레이' }], sizes: ['S', 'M', 'L'],
    options: ['카멜', '차콜'].flatMap((c) => ['S', 'M', 'L'].map((z) => ({ c, z, extra: 0, stock: z === 'L' ? 5 : 10, on: true }))),
    mats: [{ part: 'OUTER', list: [['울', 70], ['캐시미어', 30]] }, { part: 'LINING', list: [['폴리에스터', 100]] }], care: {},
    mItems: items.map((i) => i.measure_item_name), mRows: ['S', 'M', 'L'].map((z, k) => ({ z, v: [108, 41, 53, 60].map((v) => v + k * 2) })),
    notice: { type: 'CLOTHING', material: '겉감: 울 70%, 캐시미어 30% / 안감: 폴리에스터 100%', color: '카멜, 차콜', size: 'S, M, L (상세 사이즈 표 참고)', maker: b.brand_name_ko, madeIn: '대한민국', care: '드라이클리닝 전용', ym: '2026년 10월', quality: b.quality_warranty, asName: b.as_manager_name, asPhone: b.as_phone },
    buttons: '<a class="btn" href="partner-products.html">취소</a><a class="btn blk" href="partner-products.html">검수 요청</a>',
    foot: "검수 요청하면 검수 상태가 '검수 대기'가 되고 상품 검수 이력에 요청 1행. 운영자 승인 전에는 고객에게 보이지 않습니다.",
  }), TB, css);

  // 수정: 기초 데이터 1000123 그대로
  const p = one('product', (x) => x.product_code === '1000123');
  const cols = colorsOf(p.product_code);
  const sizes = by('product_size', (x) => x.product_code === p.product_code).sort((a, c) => a.sort_order - c.sort_order);
  const opts = by('product_option', (x) => x.product_code === p.product_code).sort((a, c) => a.option_no - c.option_no);
  const ims = by('product_image', (x) => x.product_code === p.product_code).sort((a, c) => a.sort_order - c.sort_order);
  const meas = by('product_size_measure', (x) => x.product_code === p.product_code);
  const mi = [...new Set(meas.map((m) => m.measure_item_code))].map((c) => one('product_measure_item', (x) => x.measure_item_code === c)).sort((a, c) => a.sort_order - c.sort_order);
  const mats = by('product_material', (x) => x.product_code === p.product_code).sort((a, c) => a.sort_order - c.sort_order);
  const n = one('product_notice', (x) => x.product_code === p.product_code);
  const ih = by('product_inspect_history', (h) => h.product_code === p.product_code).sort((a, c) => a.history_no - c.history_no);
  const s = statOf(p.product_code);
  const IA = { REQUEST: '검수 요청', APPROVE: '승인', REJECT: '반려' };
  pageP('partner-product-edit.html', `상품 수정 · ${p.product_code}`, 'an_admin', form({
    code: p.product_code, brand: p.brand_id, cats: catChain(p.category_code), name: p.product_name, styleNo: p.style_no || '', gender: p.gender, list: p.list_price, sale: p.sale_price, saleStart: p.sale_started_at.slice(0, 16).replace(' ', 'T'), excl: p.is_exclusive === 'Y', status: p.status, pc: p.product_code, listImage: p.list_image_url,
    head: `<div class="p-ed-h"><div><b>${{ PENDING: '검수 대기', APPROVED: '검수 승인', REJECTED: '검수 반려' }[p.inspect_status]}</b>${p.inspect_approved_at ? ` ${p.inspect_approved_at.slice(0, 16)}` : ''} · 판매 시작 ${p.sale_started_at.slice(0, 10)} · ♡ ${s.like_count || 0} · 리뷰 ${s.review_count || 0} · 마지막 수정 ${esc(p.updated_by)}
      <ol class="ih">${ih.map((h) => `<li>${h.created_at.slice(0, 16)} <b>${IA[h.action_type]}</b> ${h.actor_type === 'ADMIN' ? '운영자' : '브랜드'}${h.reason ? ` · ${esc(h.reason)}` : ''}</li>`).join('')}</ol></div>
      <a class="btn sm" href="product.html" target="_blank" rel="noopener">상품 상세 보기 ↗</a></div>
      <p class="p-ed-n">검수 승인된 상품이라 저장하면 바로 고객 화면에 반영돼요(다시 검수하지 않음, 운영자가 사후 점검). 검수는 처음 등록할 때만.</p>`,
    images: ims.map((x, i) => ({ u: PHOTO[p.product_code][i % PHOTO[p.product_code].length], t: `${x.image_type === 'MAIN' ? '대표' : '추가'} · ${x.color_no ? esc(cols.find((c) => c.color_no === x.color_no).brand_color_name) : '공통'}` })),
    detail: one('product_detail', (x) => x.product_code === p.product_code).detail_html,
    colors: cols.map((c) => ({ name: c.brand_color_name, std: one('product_std_color', (x) => x.color_code === c.color_code).color_name })), sizes: sizes.map((z) => z.size_label),
    options: opts.map((o) => ({ c: cols.find((c) => c.color_no === o.color_no).brand_color_name, z: sizes.find((z) => z.size_no === o.size_no).size_label, extra: o.extra_price || 0, stock: (one('product_option_stock', (x) => x.product_code === p.product_code && x.option_no === o.option_no) || {}).stock_qty, on: (o.status || 'ACTIVE') === 'ACTIVE' })),
    mats: [...new Set(mats.map((m) => m.part_type))].map((part) => ({ part, list: mats.filter((m) => m.part_type === part).map((m) => [one('product_std_material', (x) => x.material_code === m.material_code).material_name, m.ratio]) })),
    care: Object.fromEntries(by('product_care', (x) => x.product_code === p.product_code).map((c) => [c.care_group_type, one('product_std_care', (x) => x.care_code === c.care_code).care_name])),
    mItems: mi.map((i) => i.measure_item_name), mRows: sizes.map((z) => ({ z: z.size_label, v: mi.map((i) => (meas.find((m) => m.size_no === z.size_no && m.measure_item_code === i.measure_item_code) || {}).measure_value ?? '') })),
    notice: { type: n.notice_type, kind: n.item_kind, material: n.material_text, color: n.color_text, size: n.size_text, weight: n.weight_text, maker: n.manufacturer_name, importer: n.importer_name, madeIn: n.made_in, care: n.care_text, ym: n.manufactured_ym, spec: n.spec_text, warranty: n.is_warranty_card === 'Y', quality: n.quality_warranty, asName: n.as_manager_name, asPhone: n.as_phone },
    buttons: '<a class="btn" href="partner-products.html">취소</a><a class="btn blk" href="partner-products.html">저장</a>',
    foot: `저장하면 바뀐 행만 고치고 수정자 B:an_admin · 수정일시 갱신(상품 · 상품 상세 · 갤러리 이미지 · 옵션 · 소재 · 세탁 방법 · 실측 · 고시). 상품 코드와 브랜드는 바꿀 수 없음.`,
  }), [...TB, 'product_stock_history', 'product_stat'], css);
}

// ---------- P4. 주문 · 출고 (모노웍스 대표 관리자: 송장 입력) ----------
{
  const MW = by('brand', (b) => b.seller_id === 'mono-works').map((b) => b.brand_id);
  const ships = by('delivery_shipment', (s) => MW.includes(s.brand_id)).sort((a, b) => (a.order_no < b.order_no ? 1 : -1));
  const sf = [['all', '전체'], ['READY', '출고 준비'], ['INVOICED', '송장 입력'], ['SHIPPING', '배송중'], ['DELIVERED', '배송 완료']];
  const SS = { READY: '출고 준비', INVOICED: '송장 입력', SHIPPING: '배송중', DELIVERED: '배송 완료' };
  const css = `${onCss('ssf', sf, '.p-tb-w')}{background:#111;color:#fff;border-color:#111}
${sf.slice(1).map(([v]) => `#ssf-${v}:checked ~ .p-tb-w .srow:not([data-s="${v}"])`).join(',')}{display:none}`;
  const carriers = T.delivery_carrier;
  pageP('partner-orders.html', '주문 · 출고', 'ms_admin', `${radios('ssf', sf)}<div class="p-tb-w"><div class="flt"><div class="chips">${rlabels('ssf', sf)}</div><span class="sub">출고 1건 = 송장 1개 · 한 주문을 나눠 출고할 수 있음(합포장 없음)</span></div>
    <table class="tb p-tb"><tr><th>주문 번호 · 출고</th><th>상품</th><th>받는 분</th><th>상태</th><th>송장</th></tr>
    ${ships.map((s) => { const sis = by('delivery_shipment_item', (x) => x.order_no === s.order_no && x.shipment_no === s.shipment_no); const o = T.orders.find((x) => x.order_no === s.order_no); const d = one('order_delivery', (x) => x.order_no === s.order_no);
      return `<tr class="srow" data-s="${s.status}"><td>${s.order_no}<br><small>출고 ${s.shipment_no} · ${o.member_id ? '회원' : '비회원'}</small></td><td style="text-align:left">${sis.map((x) => { const i = one('order_item', (y) => y.order_no === x.order_no && y.item_no === x.item_no); return `${esc(i.product_name)} (${esc(i.brand_color_name)}/${esc(i.size_label)}) × ${x.quantity}`; }).join('<br>')}</td>
        <td style="text-align:left">${esc(d.recipient_name)} · ${masked}<details class="acc sm"><summary>연락처·주소 보기</summary><p>${'010-4821-5678'} · (${d.zipcode}) ${esc(d.address1)} ${esc(d.address2)}<br><small>${esc(d.delivery_request || '')}</small><br><small>열람하면 브랜드 관리자 접속 기록(VIEW, 주문 번호) 1행</small></p></details></td>
        <td>${SET(s.status)}${SS[s.status]}</span></td>
        <td>${s.status === 'READY' ? `<select>${carriers.map((c) => `<option>${esc(c.carrier_name)}</option>`).join('')}</select><input class="in sm" placeholder="송장 번호"><span class="btn sm blk">입력</span>` : `${esc((carriers.find((c) => c.carrier_code === s.carrier_code) || {}).carrier_name || '')} ${s.invoice_no || ''}`}</td></tr>`; }).join('')}</table></div>
    <section class="box"><h3>취소 요청 <small>상품 준비중인 상품의 취소는 브랜드가 승인 · 처리 기한 1영업일</small></h3><p class="sub">처리할 취소 요청이 없습니다. (요청이 오면 승인 → 결제 취소·재고 복원 / 거부 → 사유 입력, 주문 취소 처리 이력에 기록)</p>
      <div class="acts"><span class="btn sm blk">승인</span><span class="btn sm">거부</span><select><option>거부 사유: 이미 출고됨(반품으로 안내)</option></select></div></section>`, ['delivery_shipment', 'delivery_shipment_item', 'delivery_carrier', 'orders', 'order_item', 'order_delivery', 'order_cancel_request', 'brand_user_access_log'], css);
}

// ---------- P5. 반품 · 교환 처리 (하루트레이딩: 검수 입력) ----------
{
  const cl = one('delivery_claim', (c) => c.brand_id === 'haru-bag');
  const ci = one('delivery_claim_item', (x) => x.order_no === cl.order_no && x.claim_no === cl.claim_no);
  const it = one('order_item', (i) => i.order_no === ci.order_no && i.item_no === ci.item_no);
  const pk = one('delivery_claim_pickup', (x) => x.order_no === cl.order_no);
  const hist = by('delivery_claim_history', (h) => h.order_no === cl.order_no).sort((a, b) => a.history_no - b.history_no);
  const RS = { CHANGE_MIND: '단순 변심', SIZE: '사이즈 안 맞음', COLOR: '색상 다름', DEFECT: '상품 불량', DAMAGED: '배송 중 파손', WRONG_ITEM: '오배송', DELAY: '배송 지연', ETC: '기타' };
  const ST2 = { REQUESTED: '신청', COLLECTING: '회수중', COLLECTED: '회수 완료', RESHIPPING: '재배송중', COMPLETED: '완료', REJECTED: '거부', WITHDRAWN: '철회' };
  const fl = [['all', '전체'], ['RETURN', '반품'], ['EXCHANGE', '교환']];
  pageP('partner-claims.html', '취소 · 반품 · 교환', 'hb_admin', `<div class="flt"><div class="chips">${fl.map(([v, n], i) => `<input type="radio" class="tg" name="clf" id="clf${i}"${i ? '' : ' checked'}><label for="clf${i}" class="chip">${n}</label>`).join('')}</div><span class="sub">반품관리 / 교환관리는 같은 테이블(신청 유형)로 나눠 보여 줌</span></div>
    <table class="tb p-tb"><tr><th>신청</th><th>상품</th><th>유형 · 사유</th><th>귀책 · 배송비</th><th>상태</th></tr>
      <tr><td>${cl.order_no}-${cl.claim_no}<br><small>${cl.created_at.slice(0, 16)}</small></td><td style="text-align:left">${esc(it.product_name)} (${esc(it.brand_color_name)}/${esc(it.size_label)}) × ${ci.quantity}</td><td>${cl.claim_type === 'RETURN' ? '반품' : '교환'} · ${RS[cl.claim_reason_type]}<br><small>${esc(cl.claim_reason)}</small></td><td>${cl.fault_type === 'CUSTOMER' ? '고객' : '판매자'} · ${won(cl.claim_shipping_fee)}원 환불 차감</td><td>${SET(cl.status)}${ST2[cl.status]}</span></td></tr></table>
    <div class="two-col eq"><section class="box"><h3>회수 · 검수</h3><table class="tb kv"><tr><th>회수</th><td>${pk.pickup_method === 'PICKUP' ? '택배 회수' : '고객 직접 발송'} · ${esc((one('delivery_carrier', (c) => c.carrier_code === pk.carrier_code) || {}).carrier_name || '')} ${pk.invoice_no || ''}<br>${esc(pk.pickup_name)} · ${masked} · ${esc(pk.pickup_address1)}</td></tr>
      <tr><th>승인 수량</th><td><input class="in xs" value="${ci.accepted_quantity}"> / 신청 ${ci.quantity} <small>일부만 승인 가능 · 환불 기준</small></td></tr>
      <tr><th>재입고 수량</th><td><input class="in xs" value="${ci.restock_qty}"> <small>검수 후 다시 팔 수 있는 수량 → 옵션 재고로 되돌림(재고 이력 CLAIM_RESTOCK)</small></td></tr>
      <tr><th>귀책 변경</th><td><input type="radio" class="tg" name="ft" id="ft1" checked><label for="ft1" class="chip">고객</label><input type="radio" class="tg" name="ft" id="ft2"><label for="ft2" class="chip">판매자 (배송비 받지 않음)</label></td></tr></table>
      <div class="acts"><span class="btn sm blk">검수 완료 · 환불</span><span class="btn sm">거부</span></div></section>
      <section class="box"><h3>처리 이력</h3><div class="tl">${hist.map((h) => `<div><span>${h.created_at.slice(5, 16)}</span><b>${ST2[h.status]}</b><small>${{ CUSTOMER: '고객', BRAND: '브랜드', SYSTEM: '자동', ADMIN: '운영자' }[h.actor_type]}${h.reason ? ' · ' + esc(h.reason) : ''}</small></div>`).join('')}</div></section></div>`, ['delivery_claim', 'delivery_claim_item', 'delivery_claim_pickup', 'delivery_claim_history', 'order_item', 'product_stock_history', 'payment', 'payment_cancel_item'], '');
}

// ---------- P6. 리뷰 관리 (미답변 거르기, 답글 쓰기) ----------
{
  const ps = T.product.filter((p) => NOON.includes(p.brand_id));
  const rvs = by('product_review', (r) => ps.some((p) => p.product_code === r.product_code)).sort((a, b) => (a.created_at < b.created_at ? 1 : -1));
  const fl = [['all', '전체'], ['no', '미답변']];
  const css = `${onCss('rf', fl, '.p-tb-w')}{background:#111;color:#fff;border-color:#111}#rf-no:checked ~ .p-tb-w .rrow[data-r="Y"]{display:none}`;
  const fit = { SMALL: '작아요', TRUE_TO_SIZE: '정사이즈', LARGE: '커요' };
  pageP('partner-reviews.html', '리뷰 관리', 'an_admin', `${radios('rf', fl)}<div class="p-tb-w"><div class="flt"><div class="chips">${rlabels('rf', fl)}</div></div>
    ${rvs.map((r) => { const p = pOf(r.product_code); const rp = one('product_review_reply', (x) => x.order_no === r.order_no && x.item_no === r.item_no); return `<div class="rv rrow" data-r="${rp ? 'Y' : 'N'}"><div class="rv-h"><b>${'★'.repeat(r.rating)}</b> ${esc(brandOf(p.brand_id).brand_name_en)} · ${esc(p.product_name)} · ${esc(r.member_id.slice(0, 3))}*** · ${r.created_at.slice(0, 10)}${r.size_fit_type ? ` · ${fit[r.size_fit_type]}` : ''}</div><p>${esc(r.content)}</p>
      ${rp ? `<div class="reply"><b>답글</b><p>${esc(rp.reply_content)}</p></div>` : `<details class="acc sm" open><summary>답글 쓰기</summary><textarea class="ta" rows="2" placeholder="고객에게 보이는 답글"></textarea><span class="btn sm blk">등록</span></details>`}</div>`; }).join('')}</div>`, ['product_review', 'product_review_reply', 'product'], css);
}

// ---------- P7. 정산 (월 탭, 정산 상세 줄) ----------
{
  const sts = by('settlement', (s) => s.seller_id === 'noon-company').sort((a, b) => (a.settle_ym < b.settle_ym ? 1 : -1));
  const mt = sts.map((s) => [s.settle_ym, `${s.settle_ym.slice(0, 4)}년 ${+s.settle_ym.slice(4)}월`]);
  const css = `${onCss('sm', mt, '.p-tb-w')}{border-bottom:2px solid #111;color:#111}${mt.map(([v]) => `#sm-${v}:checked ~ .p-tb-w .sm-${v}`).join(',')}{display:block}`;
  const SS = { CALCULATED: '집계', CONFIRMED: '확정', PAID: '지급 완료', HELD: '보류' };
  const IT = { SALE: '판매', REFUND: '정산 후 환불', SHIPPING: '배송비', CLAIM_FEE: '반품·교환 배송비', ADJUST: '조정' };
  const acct = one('seller_settle_account', (x) => x.seller_id === 'noon-company');
  const com = by('seller_commission', (x) => x.seller_id === 'noon-company').sort((a, b) => (a.applied_from < b.applied_from ? 1 : -1));
  pageP('partner-settlement.html', '정산', 'an_admin', `${radios('sm', mt)}<div class="p-tb-w"><div class="auth-tabs l">${rlabels('sm', mt, 'at')}</div>
    ${sts.map((s) => { const its = by('settlement_item', (x) => x.seller_id === s.seller_id && x.settle_ym === s.settle_ym).sort((a, b) => a.settle_item_no - b.settle_item_no);
      return `<div class="t-pane sm-${s.settle_ym}"><div class="kpis st">${[['상품 금액', s.product_amount], ['브랜드 부담 할인', -s.brand_burden_amount], ['수수료', -s.commission_amount], ['수수료 부가세', -s.commission_vat_amount], ['배송비', s.shipping_fee], ['조정', s.adjust_amount]].map(([k, v]) => `<div class="kpi"><span>${k}</span><b>${v < 0 ? '−' : ''}${won(Math.abs(v))}</b></div>`).join('')}<div class="kpi tot"><span>정산 금액</span><b>${won(s.settle_amount)}원</b></div></div>
        <table class="tb kv"><tr><th>상태</th><td>${SET(s.status)}${SS[s.status]}</span>${s.settle_confirmed_at ? ` · 확정 ${s.settle_confirmed_at.slice(0, 16)}` : ''}${s.payout_at ? ` · 지급 ${s.payout_at.slice(0, 16)}` : ''} ${s.status === 'CALCULATED' ? '<span class="btn sm blk">정산서 확정</span>' : ''}</td></tr><tr><th>지급 예정일</th><td>${s.pay_due_date} <small>월 마감 + 40일 법정 기한 안</small></td></tr><tr><th>세금계산서</th><td>${s.tax_invoice_no || '확정 후 발행(수수료 + 부가세)'}</td></tr></table>
        <table class="tb"><tr><th>#</th><th>유형</th><th>브랜드</th><th>주문</th><th class="r">상품 금액</th><th>수수료율</th><th class="r">수수료</th><th class="r">부가세</th><th class="r">배송비</th><th class="r">정산 금액</th></tr>
        ${its.map((x) => `<tr><td>${x.settle_item_no}</td><td>${IT[x.settle_item_type]}</td><td>${esc(brandOf(x.brand_id).brand_name_en)}</td><td>${x.order_no || ''}${x.item_no ? '-' + x.item_no : ''}</td><td class="r">${won(x.product_amount || 0)}</td><td>${x.commission_rate ? x.commission_rate + '%' : ''}</td><td class="r">${won(x.commission_amount || 0)}</td><td class="r">${won(x.commission_vat_amount || 0)}</td><td class="r">${won(x.shipping_fee || 0)}</td><td class="r"><b>${won(x.settle_amount)}</b></td></tr>`).join('')}
        <tr class="sum"><td colspan="9">합계</td><td class="r">${won(s.settle_amount)}</td></tr></table></div>`; }).join('')}
    <div class="two-col eq"><section class="box"><h3>정산 계좌</h3><table class="tb kv"><tr><th>계좌</th><td>${({ '088': '신한은행', '004': 'KB국민은행', '020': '우리은행' })[acct.bank_code]} ***-***-**4521 · ${esc(acct.settle_account_holder)}</td></tr><tr><th>예금주 확인</th><td>${acct.settle_holder_verified_at ? acct.settle_holder_verified_at.slice(0, 10) : '확인 전(정산 보류)'}</td></tr></table><p class="sub">예금주 확인 전이면 정산을 보류합니다(지급하지 않음).</p></section>
      <section class="box"><h3>수수료율</h3><table class="tb"><tr><th>적용 시작일</th><th>수수료율</th><th>사유</th></tr>${com.map((c) => `<tr><td>${c.applied_from}</td><td>${c.commission_rate}%</td><td>${esc(c.reason || '')}</td></tr>`).join('')}</table><p class="sub">주문할 때 그날의 수수료율을 주문 상세에 고정 → 10월 30일 주문은 11월에 확정돼도 25%.</p></section></div></div>`, ['settlement', 'settlement_item', 'seller_settle_account', 'seller_commission', 'order_item'], css);
}

// ---------- CSS ----------
fs.writeFileSync(OUT + 'style.css', `/* 화면 시안 공통: 모노톤(흰 바탕·검정 글자·가는 회색 선, 모서리 0, 그림자 없음), PC 1920 캔버스 · 콘텐츠 1440. 자바스크립트 없이 :checked·details·anchor로 동작 */
*{box-sizing:border-box;margin:0;padding:0}
html{scroll-behavior:smooth}
body{min-width:1920px;font-family:Pretendard,'Malgun Gothic','Apple SD Gothic Neo',sans-serif;color:#111;font-size:14px;line-height:1.5;background:#fff}
a{color:inherit;text-decoration:none;cursor:pointer}label{cursor:pointer}
input,select{font:inherit;color:inherit}
select{border:1px solid #ccc;padding:8px 10px;background:#fff;border-radius:0;margin-right:6px}select.wide{min-width:420px}
.wrap{width:1440px;margin:0 auto}.wrap.narrow{width:760px}
small{font-size:12px;color:#888;font-weight:400}
.tg{position:absolute;opacity:0;pointer-events:none;width:0;height:0}
.demo-bar{background:#111;color:#bbb;font-size:12px;padding:8px 24px;display:flex;gap:16px;align-items:center}
.demo-bar b{color:#fff}.demo-bar a{color:#bbb}.demo-bar a:hover,.demo-bar a.on{color:#fff;text-decoration:underline}.demo-note{margin-left:auto;color:#777}
.hd{border-bottom:1px solid #111;background:#fff;position:sticky;top:0;z-index:10}.hd-in{display:flex;align-items:center;height:84px;gap:48px}
.logo{font-size:26px;font-weight:800;letter-spacing:.04em}
.gnb{display:flex;gap:32px;font-weight:700;font-size:15px}.gnb a:hover{text-decoration:underline;text-underline-offset:6px}
.hd-r{margin-left:auto;display:flex;gap:20px;align-items:center;font-size:13px}.hd-r a:hover{text-decoration:underline}
.search input{width:280px;border:0;border-bottom:1px solid #111;padding:6px 0;outline:0}
.ft{margin-top:120px;border-top:1px solid #ddd;padding:32px 0 48px;color:#888;font-size:12px}
.ft p{margin-top:6px}.ft-tables{margin-bottom:12px;color:#555}.ft-tables code{display:inline-block;border:1px solid #ddd;padding:0 6px;margin:2px;font-size:11px;color:#333}.credit a{text-decoration:underline}
.im{position:relative;overflow:hidden;aspect-ratio:3/4}.im img{width:100%;height:100%;object-fit:cover;display:block;transition:transform .4s}
.card a:hover .im img{transform:scale(1.04)}
.crumb{font-size:12px;color:#888;margin:28px 0 12px}
.pt{font-size:28px;font-weight:800;margin:8px 0 20px}.pt small{font-size:14px;margin-left:6px}
.sec{margin-top:72px}.sec h2{font-size:22px;font-weight:800;margin-bottom:20px;letter-spacing:.02em;display:flex;align-items:baseline;gap:8px}.sec h2 .more{margin-left:auto;font-size:13px;font-weight:400}
.grid{display:grid;gap:44px 20px}.g5{grid-template-columns:repeat(5,1fr)}.g4{grid-template-columns:repeat(4,1fr)}
.card{position:relative}.card[data-rank]::before{content:attr(data-rank);position:absolute;top:0;left:0;background:#111;color:#fff;font-weight:800;padding:4px 10px;z-index:2}
.c-brand{font-weight:800;font-size:13px;margin-top:12px;letter-spacing:.02em}.c-name{color:#444;font-size:13px;margin-top:2px}
.c-price{margin-top:6px;display:flex;gap:6px;align-items:baseline}.c-price s{color:#aaa;font-size:12px}
.c-meta{font-size:12px;color:#888;margin-top:4px}
.tag{display:inline-block;border:1px solid #111;font-size:11px;padding:0 5px;margin-right:6px;font-weight:700;color:#111}
/* 찜: 체크하면 채워진 하트 */
.like{display:inline-flex;align-items:center;gap:6px;font-size:13px;user-select:none}
.like i::before{content:'♡';font-style:normal;font-size:18px;line-height:1}
.tg:checked + .like i::before{content:'♥'}
.like.on-img{position:absolute;top:10px;right:10px;z-index:2;color:#fff;text-shadow:0 0 2px #0006}.like.on-img i::before{font-size:22px}
.btn-like{border:1px solid #111;padding:13px 18px;font-weight:700}.tg:checked + .btn-like{background:#111;color:#fff}
.helpful::after{content:'도움돼요';margin-left:2px}.helpful i::before{content:'👍';font-size:13px;filter:grayscale(1)}.tg:checked + .helpful{font-weight:700}
/* 메인 배너 */
.hero{position:relative;overflow:hidden;height:720px;background:#2b2b2b}.slides{display:flex;height:100%;transition:transform .6s}
.slide{position:relative;min-width:100%;height:100%}.hero-im{aspect-ratio:auto;height:100%}.hero-im img{filter:brightness(.72)}
.hero-tx{position:absolute;left:calc(50% - 720px);bottom:96px;color:#fff}
.hero-tx p{letter-spacing:.2em;font-size:13px}.hero-tx h1{font-size:46px;font-weight:800;margin:8px 0}.hero-tx span{font-size:15px;display:block;margin-bottom:24px}
.dots{position:absolute;bottom:40px;left:calc(50% - 720px);display:flex;gap:8px}.dot{width:40px;height:3px;background:#ffffff66;display:block}
.tabs-r{display:flex;gap:6px;margin-bottom:24px}
.brands{display:grid;grid-template-columns:repeat(6,1fr);border-top:1px solid #111;border-left:1px solid #ddd}
.brand-tile{border-right:1px solid #ddd;border-bottom:1px solid #ddd;padding:28px 20px;display:flex;flex-direction:column;gap:10px}.brand-tile a{display:flex;flex-direction:column}.brand-tile b{font-size:16px}.brand-tile span{color:#666;font-size:13px}.brand-tile:hover{background:#fafafa}
/* 칩·정렬 */
.chip{display:inline-block;border:1px solid #ddd;padding:5px 12px;font-size:12px;background:#fff}.chip:hover{border-color:#111}
.tg:checked + .chip{background:#111;color:#fff;border-color:#111}
.chips{display:flex;flex-wrap:wrap;gap:6px}.chips.col{flex-direction:column;align-items:flex-start}
.srt{font-size:13px;color:#888;padding:2px 0}.srt:hover{color:#111}
.list{display:flex;gap:56px}.lnb{width:220px;flex:none;padding-top:28px}.lnb h3{font-size:13px;font-weight:800;margin:28px 0 10px;border-top:1px solid #111;padding-top:10px}
.sw{display:flex;flex-wrap:wrap;gap:6px}.sw label{width:24px;height:24px;border:1px solid #ccc;display:inline-block}.sw .tg:checked + label{outline:2px solid #111;outline-offset:2px}
.list-main{flex:1}.sortbar{display:flex;gap:20px;border-bottom:1px solid #111;padding:10px 0;margin-bottom:28px;align-items:center}.sortbar .r{margin-left:auto;display:flex;gap:16px}
.list-main .grid,.wrap > .grid{grid-auto-flow:row}
/* 상품 상세 */
.pd{display:flex;gap:64px;margin-top:8px}.pd-gal{flex:1;display:flex;gap:12px}
.thumbs{display:flex;flex-direction:column;gap:8px;width:96px}.thumbs .im{width:96px}
.pd-main{flex:1}.pd-main .im{display:none;aspect-ratio:3/4}
.pd-info{width:520px;flex:none;position:sticky;top:100px;align-self:flex-start}
.pd-brand{font-weight:800;font-size:15px;display:inline-block;border-bottom:1px solid #111}.pd-brand small{margin-left:4px}
.pd-info h1{font-size:24px;font-weight:700;margin:10px 0 6px}.pd-rv{font-size:12px;color:#888}.pd-rv a{text-decoration:underline}
.pd-price{margin:20px 0;border-top:1px solid #111;padding-top:16px}.pd-price s{color:#aaa}.pd-price div{display:flex;gap:10px;align-items:baseline}.pd-price .big{font-size:28px}.pd-price .rate{font-size:24px}
.tag-line{font-size:12px;margin-bottom:12px}
.pd-dl{display:grid;grid-template-columns:64px 1fr;gap:10px;font-size:13px;border-top:1px solid #eee;border-bottom:1px solid #eee;padding:14px 0}.pd-dl dt{color:#888}
.opt{margin-top:18px}.opt-h{font-size:13px;color:#888;margin-bottom:8px;display:flex;gap:8px;align-items:baseline}.opt-h .lnk{margin-left:auto}
.v{display:none;color:#111;font-weight:700}
.sw.big{gap:6px}.sw.big label{width:auto;height:auto;display:flex;align-items:center;gap:6px;border:1px solid #ddd;padding:7px 12px;font-size:13px}.sw.big i{width:16px;height:16px;border:1px solid #ccc}
.sizes{display:flex;gap:6px;flex-wrap:wrap}.sizes label{border:1px solid #ddd;min-width:72px;text-align:center;padding:10px;font-size:13px}.sizes label:hover{border-color:#111}
.sel{display:flex;gap:16px;align-items:center;background:#f6f6f6;padding:14px;margin-top:18px;font-size:13px}.sel .v{font-weight:400}.stk .v{color:#888}
.qty{margin-left:auto;width:64px;border:1px solid #ccc;padding:4px 6px;text-align:center}
.tot{text-align:right;margin-top:14px;font-size:13px}.tot b{font-size:22px}
.btns{display:flex;gap:6px;margin-top:16px}.btns.c{justify-content:center;margin-top:40px}
.btn{display:inline-flex;align-items:center;justify-content:center;border:1px solid #111;padding:14px 28px;font-weight:700;font-size:14px;background:#fff}.btns .btn{flex:1}.btn:hover{background:#f2f2f2}
.btn.blk{background:#111;color:#fff}.btn.blk:hover{background:#333}.btn.wht{background:transparent;color:#fff;border-color:#fff}.btn.wht:hover{background:#fff;color:#111}
.btn.full{width:100%;margin-top:10px}.btn.sm{padding:4px 10px;font-size:12px;margin-top:6px}
.acc{border-top:1px solid #eee;margin-top:14px}.acc summary{padding:12px 0;font-size:13px;font-weight:700;cursor:pointer;list-style:none;display:flex;align-items:center;gap:8px}
.acc summary::-webkit-details-marker{display:none}.acc summary::after{content:'+';margin-left:auto;font-weight:400}.acc[open] summary::after{content:'−'}
.acc p,.acc ol{font-size:13px;color:#555;padding:0 0 12px}.acc.big summary{font-size:18px;font-weight:800}.acc.sm{border:0;margin:4px 0 0}.acc.sm summary{padding:2px 0;font-weight:400;color:#888;font-size:12px}.acc.sm summary::after{content:''}
.optbox{display:flex;gap:4px;align-items:center;padding:6px 0}
.tabs{display:flex;border-top:1px solid #111;border-bottom:1px solid #ddd;margin-top:80px;position:sticky;top:85px;background:#fff;z-index:5}.tabs a{flex:1;text-align:center;padding:16px;font-weight:700;color:#888}.tabs a:hover{color:#111;box-shadow:inset 0 -2px 0 #111}
.pd-sec{margin-top:56px;max-width:1100px;scroll-margin-top:150px}.pd-sec h3{font-size:18px;font-weight:800;margin-bottom:14px}.pd-sec h3 small{margin-left:6px}.pd-sec.two{display:grid;grid-template-columns:1fr 1fr;gap:40px;max-width:1440px}
.detail .det{aspect-ratio:auto;height:900px;max-width:720px}.detail p{margin-top:12px;color:#555}.sub{font-size:12px;color:#888;margin-top:8px}
.tb{width:100%;border-collapse:collapse;border-top:1px solid #111;font-size:13px}.tb th,.tb td{border-bottom:1px solid #e5e5e5;padding:10px 12px;text-align:center}.tb th{background:#fafafa;font-weight:700}
.tb.kv th{width:180px;text-align:left}.tb.kv td{text-align:left}.tb .r{text-align:right}.tb tr.sum td{font-weight:800;border-top:1px solid #111}
.care{display:flex;flex-wrap:wrap;gap:10px}.care span{display:flex;align-items:center;gap:8px;border:1px solid #ddd;padding:8px 12px;font-size:12px}.care i{font-style:normal;width:26px;height:26px;border:1px solid #111;display:flex;align-items:center;justify-content:center;font-size:9px;font-weight:700}
.rv-sum{display:flex;gap:60px;border-top:1px solid #111;border-bottom:1px solid #ddd;padding:24px 0;align-items:center}.rv-sum>div:first-child b{font-size:32px;display:block}.rv-sum>div:first-child span{color:#888;font-size:12px}
.fit{flex:1;max-width:420px}.fit div{display:grid;grid-template-columns:64px 1fr 40px;gap:10px;align-items:center;font-size:12px;margin:4px 0}.fit i{height:6px;background:#eee;display:block}.fit em{display:block;height:6px;background:#111}
.rv-flt{display:flex;gap:6px;margin-left:auto}
.rv-simnote{display:none;font-size:12px;color:#666;padding:12px 0 0}.rv-bar{display:flex;justify-content:space-between;font-size:12px;color:#888;padding:14px 0;border-bottom:1px solid #eee}.rv-bar b{color:#111}.rv-c0,.rv-c1,.rv-c2,.rv-c3{display:none}.rv-none{display:none;padding:40px 0;text-align:center;color:#888;font-size:13px}.rv-ph{display:flex;gap:6px}
.rv{border-bottom:1px solid #eee;padding:20px 0}.rv-h{font-size:12px;color:#888}.rv-h b{color:#111;letter-spacing:2px}.rv-body{font-size:12px;background:#f6f6f6;display:inline-block;padding:4px 10px;margin:8px 0}.rv-ph .im{width:120px;aspect-ratio:1;margin:6px 0}.rv p{margin-top:6px}.rv-f{font-size:12px;color:#555;margin-top:8px}.rv-f .helpful{border:1px solid #ddd;padding:3px 10px}
.reply{background:#f6f6f6;padding:12px 16px;margin-top:10px;font-size:13px}.reply p{margin-top:4px}
/* 장바구니·주문 */
.steps{display:flex;gap:28px;font-size:13px;color:#aaa;margin-bottom:24px}.steps b{color:#111}
.two-col{display:grid;grid-template-columns:1fr 400px;gap:40px;align-items:start}.two-col.eq{grid-template-columns:1fr 1fr;margin-top:24px}
.cart-bar{display:flex;align-items:center;gap:8px;border-bottom:1px solid #111;padding:12px 0;font-size:13px}.cart-bar .lnk{margin-left:auto}
.lnk{font-size:12px;color:#888;text-decoration:underline;font-weight:400}
.ck{width:18px;height:18px;border:1px solid #111;display:inline-block;flex:none;background:#fff;position:relative}.tg:checked + .ck{background:#111}.tg:checked + .ck::after{content:'';position:absolute;left:5px;top:1px;width:5px;height:10px;border:solid #fff;border-width:0 2px 2px 0;transform:rotate(45deg)}
.bgrp{border-bottom:1px solid #ddd;margin-top:16px}.bgrp-h{padding:12px 0;border-bottom:1px solid #eee}.bgrp-h span{color:#888;font-size:12px;margin-left:6px}
.row{display:flex;gap:16px;align-items:center;padding:14px 0;border-bottom:1px solid #f1f1f1;position:relative}.thumb{width:90px;flex:none}.row-tx{flex:1;font-size:13px}.row-tx>a{font-size:14px}.row-tx>a:hover{text-decoration:underline}.opt-tx{color:#888;font-size:12px;margin-top:2px}
.row .qty{margin:0}.row-st{width:160px;text-align:center;font-size:13px}.row-pr{width:140px;text-align:right}.row-pr s{display:block;color:#aaa;font-size:12px}.x{font-size:20px;color:#aaa;padding:0 6px}.x:hover{color:#111}
.bgrp-f{text-align:right;font-size:13px;padding:12px 0;color:#555}.bgrp-f b{color:#111}
.sum-box{border:1px solid #111;padding:24px;position:sticky;top:110px}.sum-box h3{font-size:16px;font-weight:800;margin-bottom:14px}
.sum-box dl{display:grid;grid-template-columns:1fr auto;gap:8px;font-size:13px}.sum-box dt{color:#666}
.sum-tot{display:flex;justify-content:space-between;align-items:baseline;border-top:1px solid #111;margin-top:16px;padding-top:14px}.sum-tot b{font-size:24px}
.box{margin-top:28px}.box h3{font-size:16px;font-weight:800;margin-bottom:10px;display:flex;gap:10px;align-items:baseline}.box>.chips{margin-bottom:10px}
.adr,.pay,.cash{display:none}.pay{padding:12px 0}.cash{padding:4px 0 8px;font-size:13px}.cash .chip{margin-left:4px}
.num{width:120px;border:1px solid #111;padding:6px 8px;text-align:right}
.agree{margin-top:0}.agree summary{font-weight:400}
.done{text-align:center;padding:60px 0 32px}.done h1{font-size:30px;font-weight:800}.done p{margin-top:10px;font-size:15px}
.done-items{display:flex;gap:12px;justify-content:center;margin-bottom:32px}.done-items a{width:140px;font-size:12px;color:#555}.done-items span{display:block;margin-top:6px}
.my{display:flex;gap:56px}.my-lnb ul{list-style:none}.my-lnb li{font-size:13px;padding:4px 0;color:#555}.my-lnb li:hover{color:#111}.my-lnb li.on{color:#111;font-weight:700}
.me{border:1px solid #111;padding:18px;margin-top:28px}.me b{display:block;font-size:16px}.grade{display:inline-block;background:#111;color:#fff;font-size:11px;font-weight:800;padding:1px 8px;margin:6px 0}.me small{display:block}
.my-kv{display:grid;grid-template-columns:1fr auto;font-size:13px;gap:6px;padding:14px 0}.my-kv dt{color:#888}
.my-main{flex:1;padding-top:20px}
.trk{border:0;margin:0}.trk summary{justify-content:flex-end;font-weight:400;color:#555;padding:0}.trk summary::after{content:''}.trk ol{list-style:none;text-align:left;border-left:1px solid #111;margin:12px 0 4px auto;width:480px;padding:0 0 0 16px}.trk li{padding:3px 0}
/* 브랜드관 */
.b-banner{position:relative;height:480px;overflow:hidden}.b-banner .im{aspect-ratio:auto;height:100%}.b-banner img{filter:brightness(.6)}
.b-ban-tx{position:absolute;left:calc(50% - 720px);bottom:48px;color:#fff;font-size:40px;letter-spacing:.08em}
.b-head{display:flex;gap:28px;align-items:center;padding:36px 0;border-bottom:1px solid #ddd;margin-bottom:24px}.b-head h1{font-size:30px;font-weight:800;letter-spacing:.03em}.b-like{margin-left:auto}
.b-logo{width:96px;height:96px;border:1px solid #111;display:flex;align-items:center;justify-content:center;font-weight:800;font-size:28px;flex:none}.b-ko{color:#888;font-size:13px;margin:2px 0 8px}
`);
console.log('ok', fs.readdirSync(OUT).join(', '));

fs.appendFileSync(OUT + 'style.css', `
/* ---------- 추가 화면 ---------- */
.demo-bar{flex-direction:column;align-items:stretch;gap:4px}.db-r{display:flex;gap:14px;align-items:center;flex-wrap:wrap}.db-r b{width:92px;flex:none}
.t-pane{display:none}
.auth{width:480px}.pt.c{text-align:center;letter-spacing:.1em;margin-top:56px}
.auth-tabs{display:flex;border-bottom:1px solid #ddd;margin-bottom:24px}.auth-tabs .at{flex:1;text-align:center;padding:12px;color:#888;font-weight:700}.auth-tabs.l .at{flex:none;padding:12px 20px}
.in{border:1px solid #ccc;padding:12px;width:100%;margin-bottom:8px;outline:0}.in:focus{border-color:#111}.in.sm{width:160px;padding:6px 8px;margin:0 4px}.in.xs{width:64px;padding:4px 6px;margin:0;text-align:center}
.auth-row{display:flex;align-items:center;gap:6px;font-size:13px;margin:4px 0 12px}.auth-row .r{margin-left:auto}
.soc-h{margin-top:28px;font-size:13px;font-weight:700;border-top:1px solid #eee;padding-top:16px}.soc{display:grid;grid-template-columns:repeat(3,1fr);gap:6px;margin-top:10px}.soc .chip{text-align:center;padding:10px}
.jsteps{display:flex;gap:6px;margin-bottom:28px}.js{flex:1;border-top:2px solid #ddd;padding-top:8px;font-size:13px;color:#aaa}.js b{display:block;font-size:11px}
.auth section h3{font-size:16px;font-weight:800;margin:20px 0 8px}.auth .tb{margin:12px 0}
.agree-all{display:flex;gap:8px;align-items:center;border:1px solid #111;padding:12px;margin-bottom:8px}.agree{display:flex;gap:8px;align-items:center;font-size:13px;padding:6px 0;flex-wrap:wrap}.agree .acc.sm{margin-left:auto}
.sub-ch{font-size:12px;color:#555;padding:8px 0 0 26px;display:flex;gap:6px;align-items:center;flex-wrap:wrap}
.fl{display:block;font-size:13px;font-weight:700;margin-bottom:10px}.dup{display:flex;gap:6px;align-items:center;flex-wrap:wrap;margin-top:4px}.dup .in{flex:1;margin-top:0}.fl .dup .dupmsg{display:none;width:100%;color:#111;font-weight:700}.fl .dup .tg:checked ~ .dupmsg{display:block}.fl .in{margin-top:4px;font-weight:400}.fl small{display:block;font-weight:400}
.styles{display:grid;grid-template-columns:repeat(3,1fr);gap:6px}.sty{border:1px solid #ddd;padding:18px;text-align:center}.sty b{display:block}.tg:checked + .sty{background:#111;color:#fff;border-color:#111}.tg:checked + .sty small{color:#bbb}
.body-in{display:flex;gap:10px;flex-wrap:wrap;align-items:flex-end}.body-in .fl{width:auto}.body-in .in{width:90px;margin:0}
.flt{display:flex;gap:16px;align-items:center;flex-wrap:wrap;margin-bottom:16px}
.orow{border-top:1px solid #111;margin-bottom:24px}.orow-h{display:flex;gap:12px;align-items:baseline;padding:12px 0;font-size:13px}.orow-h .r{margin-left:auto}
.acts{display:flex;gap:4px;justify-content:center;flex-wrap:wrap;margin-top:4px}
.ta{width:100%;border:1px solid #ccc;padding:12px;font:inherit;margin-top:10px;outline:0;resize:vertical}
.ex,.re,.pk,.ss,.fee-s{display:none}.fee{font-size:13px;margin-top:8px;padding:10px 12px;background:#f6f6f6}.fee-c{display:block}
.tl{border-top:1px solid #111;margin-top:20px;padding-top:10px;font-size:12px}.tl>b{display:block;margin-bottom:6px}.tl div{display:grid;grid-template-columns:90px 70px 1fr;gap:6px;padding:4px 0;border-left:2px solid #111;padding-left:10px}.tl span{color:#888}
.ups{display:flex;gap:8px}.up{position:relative}.up-t{position:absolute;left:0;bottom:0;background:#111;color:#fff;font-size:11px;padding:2px 6px}
.de-tabs{display:flex;margin-bottom:-1px}.de-tab{padding:8px 20px;font-size:13px;border:1px solid #ddd;margin-right:-1px;background:#fff;cursor:pointer}.de-pane{display:none;border:1px solid #ddd}.de-bar{display:flex;gap:4px;align-items:center;padding:8px;border-bottom:1px solid #eee;background:#fafafa}.de-bar>span:not(.sub){border:1px solid #ddd;background:#fff;padding:4px 10px;font-size:12px}.de-bar .sub{margin:0 0 0 auto}
.de-ed,.de-pv{max-height:760px;overflow:auto;padding:28px;text-align:center}.de-ed{outline:none}.de-ed:focus{box-shadow:inset 0 0 0 2px #111}.de-src{display:block;width:100%;min-height:280px;border:0;padding:16px;font:12px/1.6 Consolas,monospace;resize:vertical}
.detail h3,.box .detail h3,.pd-sec .detail h3{display:block;font-size:22px;font-weight:800;margin:24px 0 12px;text-align:center}.detail p{text-align:center}.detail .det{margin:16px auto}.p-ed-h{display:flex;justify-content:space-between;align-items:flex-start;gap:20px;border:1px solid #111;padding:14px 18px;font-size:13px}.p-ed-h .ih{margin-top:8px}.p-ed-n{margin-top:8px;font-size:12px;background:#f6f6f6;padding:10px 14px}.up{width:110px;height:110px;border:1px solid #ddd;overflow:hidden}.up .im{aspect-ratio:1;height:100%}.up.add{display:flex;align-items:center;justify-content:center;font-size:28px;color:#aaa}.up.add:hover{border-color:#111;color:#111}
.cps{display:grid;grid-template-columns:repeat(2,1fr);gap:12px}.cpn{border:1px solid #111;padding:20px;display:flex;flex-direction:column;gap:4px;position:relative}.cpn b{font-size:24px}.cpn em{position:absolute;top:20px;right:20px;font-style:normal;font-size:12px;font-weight:700}.cpn.off{border-color:#ddd;color:#aaa}
.cp-in{display:flex;gap:6px;margin-top:16px;align-items:center}.cp-in .in{margin:0;width:240px}
.pt-bal{border:1px solid #111;padding:20px;display:flex;gap:20px;align-items:baseline;margin-bottom:16px}.pt-bal b{font-size:28px}
.adr-card{border:1px solid #ddd;padding:16px;margin-bottom:10px;font-size:13px}.adr-card p{margin:6px 0}
.swr{display:flex;gap:10px;align-items:center;padding:10px 0;border-bottom:1px solid #f1f1f1;font-size:13px}.soc-n{width:120px}
.sw-t{width:40px;height:22px;background:#ccc;position:relative;display:inline-block;flex:none;transition:background .2s}.sw-t::after{content:'';position:absolute;left:3px;top:3px;width:16px;height:16px;background:#fff;transition:left .2s}.tg:checked + .sw-t{background:#111}.tg:checked + .sw-t::after{left:21px}
.grades{display:grid;grid-template-columns:repeat(4,1fr);border:1px solid #ddd;margin-bottom:16px}.gd{padding:18px;border-right:1px solid #ddd;font-size:13px}.gd b{display:block;font-size:18px}.gd p{color:#888;margin-top:6px}.gd.on{background:#111;color:#fff}.gd.on small,.gd.on p{color:#bbb}
.brands.b3{grid-template-columns:repeat(3,1fr)}
.az{display:flex;gap:6px;font-size:13px;font-weight:700}.az span{color:#ccc}.az a{text-decoration:underline}
.brow{display:flex;gap:24px;align-items:center;border-top:1px solid #ddd;padding:20px 0;scroll-margin-top:100px}.brow-n{width:340px;display:flex;flex-direction:column;gap:4px}.brow-n b{font-size:18px}.brow-n span{font-size:13px;color:#555}
.brow-p{display:flex;gap:8px;flex:1}.brow-p a{width:110px}
.sq{display:flex;gap:6px;margin:36px 0 16px}.sq input{flex:1;border:0;border-bottom:2px solid #111;font-size:24px;padding:6px 0;outline:0}
/* 브랜드 관리자 */
.pt-body{min-width:1920px;background:#f7f7f7}
.p-top{display:flex;gap:20px;align-items:center;height:60px;padding:0 24px;background:#fff;border-bottom:1px solid #111}.p-top .logo{font-size:18px}.p-top .logo span{font-weight:400;font-size:13px;letter-spacing:.1em;margin-left:4px}.p-who{margin-left:auto;font-size:13px}
.p-wrap{display:flex;min-height:calc(100vh - 120px)}.p-nav{width:220px;background:#fff;border-right:1px solid #ddd;padding:16px 0;display:flex;flex-direction:column}.p-nav a{padding:12px 24px;font-size:14px;color:#555}.p-nav a:hover{background:#f2f2f2;color:#111}.p-nav a.on{background:#111;color:#fff;font-weight:700}.p-nav-f{margin-top:auto;padding:16px 24px;font-size:11px;color:#999}
.p-main{flex:1;padding:24px 40px;max-width:1600px}.p-main .box{background:#fff;border:1px solid #e5e5e5;padding:20px;margin-top:20px}
.kpis{display:grid;grid-template-columns:repeat(4,1fr);gap:12px;margin-bottom:8px}.kpi{background:#fff;border:1px solid #e5e5e5;padding:18px;display:flex;flex-direction:column;gap:4px}.kpi:hover{border-color:#111}.kpi span{font-size:12px;color:#888}.kpi b{font-size:26px}
.kpis.st{grid-template-columns:repeat(7,1fr)}.kpis.st b{font-size:18px}.kpi.tot{background:#111;color:#fff;border-color:#111}.kpi.tot span{color:#bbb}
.p-tb{background:#fff}.p-tb td{vertical-align:middle}.thumb.sm{width:56px}.tb.mini{width:auto;margin:8px 0}.tb.mini td,.tb.mini th{padding:4px 8px}
.ih{font-size:12px;color:#555;padding-left:16px;margin:6px 0}.noti{list-style:none;font-size:13px}.noti li{padding:8px 0;border-bottom:1px solid #f1f1f1}.noti b{display:inline-block;width:60px}
.st{display:inline-block;border:1px solid #111;padding:1px 8px;font-size:12px;font-weight:700}.st-APPROVED,.st-DELIVERED,.st-COMPLETED,.st-PAID,.st-CONFIRMED{background:#111;color:#fff}.st-REJECTED,.st-HELD{border-style:dashed}.st-PENDING,.st-READY,.st-CALCULATED{background:#fff}
.in-l{display:inline-flex;flex-direction:column;margin:0 8px 8px 0;font-weight:400;font-size:12px}.in-l select{margin:2px 0 0}
.p-form .tb.kv th{width:200px}.p-form .in{width:auto;min-width:200px;margin:0 4px 0 0;padding:8px}
.ft-tables.p{margin-top:40px;font-size:12px}
`);
