// 추가 예시 데이터: docs/sql/seed-more.sql 생성 (사용자 요청 2026-12-28: 상품 약 200개, 회원·주문·리뷰·브랜드도 함께)
// - 테스트가 기초 데이터(docs/seed)의 개수·금액에 맞춰져 있어 docs/seed에는 넣지 않고 따로 둔다: 개발 DB와 공개 서버에만 넣고 테스트 DB에는 넣지 않음
// - INSERT로만 더하므로 이미 있는 데이터(방문자가 가입·주문한 것 포함)는 지우지 않는다. 두 번 넣으면 PK 중복으로 처음부터 되돌려짐
// - 상품 원본은 docs/seed-more/products.json(사진은 docs/demo-photos.json에도 같은 코드로), 브랜드·회원·주문·리뷰는 여기서 정해진 순서의 난수로 만들어 언제 돌려도 같은 결과
// 사용: npm run sql:more
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const { ROOT, load, logicalOf } = require('./lib');
const { loadSeed, check, insertOrder } = require('./seed');

const ctx = load(path.join(ROOT, 'docs', 'erd.dbml'));
const { seed: base } = loadSeed(ctx);
const products = JSON.parse(fs.readFileSync(path.join(ROOT, 'docs', 'seed-more', 'products.json'), 'utf8'));
const { BRANDS, SELLERS, MEMBERS, REVIEW, CLAIMS } = require('./seed-more-text');

// ---------- 도구 ----------
let seedNo = 20261228;
const rnd = () => (seedNo = (seedNo * 48271) % 2147483647) / 2147483647;
const int = (a, b) => a + Math.floor(rnd() * (b - a + 1));
const pick = (a) => a[Math.floor(rnd() * a.length)];
const shuffle = (a) => { const b = a.slice(); for (let i = b.length - 1; i > 0; i--) { const j = int(0, i); [b[i], b[j]] = [b[j], b[i]]; } return b; };
const p2 = (n) => String(n).padStart(2, '0');
const T = (s) => Date.parse(s.replace(' ', 'T') + 'Z');
const fmt = (t) => new Date(t).toISOString().slice(0, 19).replace('T', ' ');
const MIN = 60000, HOUR = 60 * MIN, DAY = 24 * HOUR;
const at = (t, h, m) => T(fmt(t).slice(0, 10) + ` ${p2(h)}:${p2(m)}:00`); // 그날 h시 m분
const hash = (s) => crypto.createHash('sha256').update('seed-more:' + s).digest('hex');
const uuid = (s) => { const h = hash(s); return `${h.slice(0, 8)}-${h.slice(8, 12)}-4${h.slice(13, 16)}-a${h.slice(17, 20)}-${h.slice(20, 32)}`; };
const NOW = T('2026-12-27 15:00:00'); // 이 시각까지 일어난 일만

const out = {};
const add = (table, row, by, when, upBy = by, upAt = when) => {
  (out[table] ??= []).push({ ...row, created_by: by, updated_by: upBy, created_at: fmt(when), updated_at: fmt(upAt) });
  return row;
};
const by = (rows, k) => { const m = {}; for (const r of rows) (m[r[k]] ??= []).push(r); return m; };

// ---------- 입점사 · 브랜드 ----------
const ADMIN = 'A:admin01';
const CONTRACT = T('2026-11-10 14:00:00');
SELLERS.forEach((s, i) => {
  const t = CONTRACT + i * 5 * HOUR;
  add('seller', { seller_id: s.id, seller_name: s.name, ceo_name: s.ceo, biz_reg_no: s.biz, mail_order_no: s.mail, tax_type: 'GENERAL', biz_zipcode: s.zip, biz_address1: s.addr, biz_address2: s.addr2, cs_phone: s.phone, cs_email: `help@${s.id}.example.com`, contract_start_date: fmt(t).slice(0, 10), status: 'ACTIVE' }, ADMIN, t);
  add('seller_status_history', { seller_id: s.id, history_no: 1, status: 'ACTIVE', actor_type: 'ADMIN', reason: '입점 계약 체결' }, ADMIN, t);
  add('seller_commission', { seller_id: s.id, applied_from: fmt(t).slice(0, 10), commission_rate: s.rate, reason: '입점 계약' }, ADMIN, t);
  add('seller_settle_account', { seller_id: s.id, bank_code: s.bank, settle_account_no_enc: `ENC(AES256:${s.id}-settle)`, settle_account_holder: s.name, settle_holder_verified_at: fmt(t + DAY) }, ADMIN, t, ADMIN, t + DAY);
  // 비밀번호는 로그인할 수 없는 가짜 해시: 운영자 페이지에서 초기화하면 쓸 수 있음
  add('brand_user', { brand_user_id: s.user, seller_id: s.id, password_hash: `$2b$10$${(s.user + 'ExampleHashOnlyForSeed').replace(/_/g, '')}${'0'.repeat(60)}`.slice(0, 60), brand_user_name: s.userName, email: `cs@${s.id}.example`, brand_user_phone_enc: `ENC(AES256:${s.user}-phone)`, brand_user_phone_hash: hash(s.user + '-phone'), role_type: 'MASTER', status: 'ACTIVE', password_changed_at: fmt(t + 2 * HOUR) }, ADMIN, t + 2 * HOUR);
  add('brand_user_login', { brand_user_id: s.user, last_login_at: '2026-12-26 09:20:00', login_fail_count: 0 }, ADMIN, t + 2 * HOUR, 'SYSTEM', T('2026-12-26 09:20:00'));
});
const sellerOf = Object.fromEntries(SELLERS.map((s) => [s.id, s]));
BRANDS.forEach((b, i) => {
  const s = sellerOf[b.seller];
  const t = CONTRACT + DAY + i * 3 * HOUR;
  add('brand', { brand_id: b.id, seller_id: b.seller, brand_name_ko: b.ko, brand_name_en: b.en, brand_type: b.type || 'DESIGNER', logo_url: `/brand/${b.id}.svg`, description: b.desc, as_manager_name: `${b.ko} 고객센터`, as_phone: s.phone, quality_warranty: '소비자분쟁해결기준(공정거래위원회 고시)에 따름', status: 'ACTIVE', like_count: 0 }, ADMIN, t);
  add('brand_status_history', { brand_id: b.id, history_no: 1, status: 'ACTIVE', actor_type: 'ADMIN', reason: '브랜드 입점' }, ADMIN, t);
  add('brand_shipping_policy', { brand_id: b.id, base_shipping_fee: b.ship[0], free_shipping_min_amount: b.ship[1], jeju_extra_fee: 3000, remote_extra_fee: 5000, return_shipping_fee: 3000, exchange_shipping_fee: 6000, return_zipcode: s.zip, return_address1: s.addr, return_address2: `${b.ko} 물류` }, `B:${s.user}`, t + HOUR);
});
const brandOf = Object.fromEntries([...base.brand, ...out.brand].map((b) => [b.brand_id, b]));
const policyOf = Object.fromEntries([...base.brand_shipping_policy, ...out.brand_shipping_policy].map((b) => [b.brand_id, b]));
const actorOf = Object.fromEntries([...base.product.map((p) => [p.brand_id, p.created_by]), ...BRANDS.map((b) => [b.id, `B:${sellerOf[b.seller].user}`])]);
const rateOf = (brandId, day) => +[...base.seller_commission, ...out.seller_commission].filter((c) => c.seller_id === brandOf[brandId].seller_id && c.applied_from <= day).sort((a, b) => (a.applied_from < b.applied_from ? 1 : -1))[0].commission_rate;

// ---------- 상품 ----------
const materialName = Object.fromEntries(base.product_std_material.map((m) => [m.material_code, m.material_name]));
const careName = Object.fromEntries(base.product_std_care.map((m) => [m.care_code, [m.care_group_type, m.care_name]]));
const PART = { OUTER: '겉감', LINING: '안감', FILLING: '충전재', UPPER: '겉감', SOLE: '밑창' };
const itemType = Object.fromEntries(base.product_category.map((c) => [c.category_code, c]));
const topOf = (code) => { let c = itemType[code]; while (c.parent_code) c = itemType[c.parent_code]; return c.category_code; };
const tpl = {}; // 카테고리마다 기초 데이터의 첫 상품을 본으로
for (const p of base.product) tpl[p.category_code] ??= p.product_code;
const T1 = (t) => by(base[t], 'product_code');
const B = { size: T1('product_size'), measure: T1('product_size_measure'), material: T1('product_material'), care: T1('product_care'), notice: T1('product_notice') };
const KNITS = ['KNIT', 'CARDIGAN'];
function careFor(cat, code, tplCare) {
  if (!tplCare.length) return [];
  const outer = ['COAT', 'TRENCH_COAT', 'JACKET'].includes(cat);
  if (code === 'COW_LEATHER') return ['WASH_NO', 'BLEACH_NO', 'TUMBLE_DRY_NO', 'IRON_NO', 'DRYCLEAN_NO'];
  if (outer || (['WOOL', 'CASHMERE'].includes(code) && !KNITS.includes(cat))) return ['WASH_NO', 'BLEACH_NO', 'TUMBLE_DRY_NO', 'IRON_LOW', 'DRYCLEAN_P'];
  if (KNITS.includes(cat) || code === 'SILK') return ['WASH_HAND_AMBIENT', 'BLEACH_NO', 'TUMBLE_DRY_NO', 'FLAT_DRY_SHADE', 'IRON_LOW'];
  if (cat === 'JUMPER') return ['WASH_NO', 'BLEACH_NO', 'TUMBLE_DRY_NO', 'IRON_NO', 'DRYCLEAN_P_MILD'];
  if (code === 'NYLON') return ['WASH_30_MILD', 'BLEACH_NO', 'TUMBLE_DRY_LOW', 'IRON_NO', 'DRYCLEAN_NO'];
  if (code === 'POLYESTER') return ['WASH_30_VERY_MILD', 'BLEACH_NO', 'TUMBLE_DRY_NO', 'LINE_DRY_SHADE', 'IRON_LOW'];
  return ['WASH_30_MILD', 'BLEACH_NO', 'TUMBLE_DRY_NO', 'LINE_DRY_SHADE', 'IRON_MEDIUM'];
}
const CATCODE = { COAT: 'OU', TRENCH_COAT: 'OU', JACKET: 'OU', JUMPER: 'OU', PADDING: 'OU', VEST: 'OU' };
const catalog = []; // 주문에 쓸 상품: { code, brand, name, list, sale, start, options:[{no,color,size,stock}] }
products.forEach((p, i) => {
  const top = topOf(p.cat);
  const who = actorOf[p.brand];
  const actor = who.startsWith('A:') ? 'ADMIN' : 'BRAND';
  // 앞쪽은 11월 하순, 뒤쪽은 크리스마스 직전까지: 신상품 순에 여러 품목이 섞이게
  const start = at(T('2026-11-19 00:00:00') + Math.floor(Math.pow(i / products.length, 1.6) * 36) * DAY, 10, 0) + (i % 6) * 10 * MIN;
  const reg = at(start - 3 * DAY, 10, 0) + (i % 40) * MIN, ok = at(start - 2 * DAY, 11, 0) + (i % 40) * MIN, stockIn = at(start - DAY, 15, 0) + (i % 40) * MIN;
  const code = p.code, src = tpl[p.cat];
  const P = (table, row, t = reg) => add(table, { product_code: code, ...row }, who, t);
  P('product', { brand_id: p.brand, category_code: p.cat, style_no: `${p.brand.split('-').map((w) => w[0]).join('').toUpperCase()}-26${CATCODE[p.cat] || p.cat.slice(0, 2)}-${code.slice(-3)}`, gender: p.gender, product_name: p.name, list_price: p.list, sale_price: p.sale, is_exclusive: i % 7 === 3 ? 'Y' : 'N', inspect_status: 'APPROVED', inspect_approved_at: fmt(ok), status: 'ACTIVE', sale_started_at: fmt(start) });
  P('product_detail', { detail_html: `<h3>${p.name}</h3><p>${p.desc}</p>${p.photos.map((_, k) => `<img src="https://cdn.example.com/product/${code}/detail-0${k + 1}.jpg">`).join('')}` });
  add('product_stat', { product_code: code }, 'SYSTEM', reg);
  P('product_inspect_history', { history_no: 1, action_type: 'REQUEST', actor_type: 'BRAND' });
  add('product_inspect_history', { product_code: code, history_no: 2, action_type: 'APPROVE', actor_type: 'ADMIN' }, ADMIN, ok);
  p.colors.forEach(([name, c], k) => P('product_color', { color_no: k + 1, brand_color_name: name, color_code: c, sort_order: k + 1 }));

  // 사이즈 · 실측: 본 상품의 표를 쓰되 남성은 한 치수 크게
  let sizes = B.size[src].map((s) => s.size_label);
  const men = p.gender === 'MEN';
  if (top === 'SHOES') sizes = men ? ['250', '260', '270', '280'] : p.gender === 'UNISEX' ? ['230', '240', '250', '260', '270'] : ['225', '230', '235', '240', '245', '250'];
  else if (top === 'CLOTHING') {
    if (sizes[0] === '25' && p.gender !== 'WOMEN') sizes = ['28', '30', '32', '34'];
    else if (men) sizes = ['M', 'L', 'XL'];
    else if (sizes[0] === 'FREE') sizes = ['S', 'M', 'L'];
    else if (p.gender === 'WOMEN' && sizes[0] === 'M') sizes = ['S', 'M', 'L'];
  }
  sizes.forEach((l, k) => P('product_size', { size_no: k + 1, size_label: l, sort_order: k + 1 }));
  const mm = by(B.measure[src] || [], 'measure_item_code');
  let heel = p.heel;
  for (const [item, rows] of Object.entries(mm)) {
    const first = +rows[0].measure_value, step = rows[1] ? +rows[1].measure_value - first : top === 'CLOTHING' ? 1.5 : 0;
    const bump = top === 'CLOTHING' ? (men ? first * 0.07 : 0) + ((i * 7 + item.length) % 5 - 2) * 0.5 : top === 'BAG' ? ((i * 5 + item.length) % 7) - 3 : 0;
    sizes.forEach((_, k) => {
      let v = Math.max(2, Math.round((first + bump + step * k) * 2) / 2);
      if (item === 'HEEL_HEIGHT') v = heel ??= first;
      P('product_size_measure', { size_no: k + 1, measure_item_code: item, measure_value: v });
    });
  }

  // 옵션 · 재고
  const options = [];
  p.colors.forEach(([color], c) => sizes.forEach((size, s) => {
    const no = options.length + 1, qty = int(9, 24);
    P('product_option', { option_no: no, color_no: c + 1, size_no: s + 1 });
    const stock = add('product_option_stock', { product_code: code, option_no: no, stock_qty: qty }, who, stockIn);
    add('product_stock_history', { product_code: code, option_no: no, history_no: 1, change_type: 'INBOUND', change_qty: qty, after_stock_qty: qty, actor_type: actor }, who, stockIn);
    options.push({ no, color, size, row: out.product_option_stock.at(-1), hist: 1, stock });
  }));
  p.photos.forEach((_, k) => P('product_image', { image_no: k + 1, color_no: k ? undefined : 1, image_type: k ? 'SUB' : 'MAIN', image_url: `https://cdn.example.com/product/${code}/${k ? `sub-0${k}` : 'main'}.jpg`, sort_order: k + 1 }));

  // 소재 · 세탁 · 고시
  let mats = B.material[src].map((m) => ({ part_type: m.part_type, material_code: m.material_code, ratio: m.ratio }));
  if (p.material) {
    const main = top === 'SHOES' ? 'UPPER' : 'OUTER';
    const own = p.material.split('+').map((m) => m.split(':')).map(([m, r]) => ({ part_type: main, material_code: m, ratio: r ? +r : undefined }));
    mats = [...own, ...mats.filter((m) => m.part_type !== main)];
  }
  mats.forEach((m, k) => P('product_material', { ...m, sort_order: k + 1 }));
  const care = careFor(p.cat, mats[0].material_code, B.care[src] || []);
  care.forEach((c) => P('product_care', { care_group_type: careName[c][0], care_code: c }));
  const n = B.notice[src][0];
  const parts = by(mats, 'part_type');
  const measures = (out.product_size_measure || []).filter((m) => m.product_code === code && m.size_no === 1);
  const cm = Object.fromEntries(measures.map((m) => [m.measure_item_code, m.measure_value]));
  const range = sizes.length > 1 ? `${sizes[0]}~${sizes.at(-1)}` : sizes[0];
  const brand = brandOf[p.brand];
  P('product_notice', {
    notice_type: n.notice_type, item_kind: n.item_kind,
    material_text: Object.entries(parts).map(([k, v]) => `${PART[k]}: ${v.map((m) => materialName[m.material_code] + (m.ratio ? ` ${m.ratio}%` : '')).join(', ')}`).join(' / '),
    color_text: n.color_text ? p.colors.map((c) => c[0]).join(', ') : undefined,
    size_text: top === 'SHOES' ? `${range}mm, 굽 높이 ${heel}cm` : top === 'BAG' ? `가로 ${cm.BAG_WIDTH}cm, 세로 ${cm.BAG_HEIGHT}cm, 폭 ${cm.BAG_DEPTH}cm` : top === 'CLOTHING' ? `${sizes.join(', ')} (상세 사이즈 표 참고)` : n.size_text,
    weight_text: n.weight_text, manufacturer_name: brand.brand_type === 'IMPORT' ? `${brand.brand_name_en} (제조사)` : brand.brand_name_ko, importer_name: brand.brand_type === 'IMPORT' ? (p.brand === 'haru-bag' ? '하루트레이딩' : sellerOf[brand.seller_id].name) : undefined,
    made_in: brand.brand_type === 'IMPORT' ? '이탈리아' : '대한민국',
    care_text: care.length ? care.map((c) => careName[c][1]).join(', ') : top === 'ACC' && p.material !== undefined && mats[0].material_code !== B.material[src][0].material_code ? '물에 오래 담그지 말고 그늘에서 말려 주세요' : n.care_text,
    manufactured_ym: n.manufactured_ym ? '2026년 11월' : undefined, spec_text: n.spec_text, is_warranty_card: n.is_warranty_card,
    quality_warranty: brand.quality_warranty, as_manager_name: brand.as_manager_name, as_phone: brand.as_phone,
  });
  catalog.push({ code, cat: p.cat, top, brand: p.brand, name: p.name, list: p.list, sale: p.sale, gender: p.gender, start, options });
});

// ---------- 이미 있는 상품도 주문·리뷰를 받게: 옵션마다 겨울 추가 입고를 먼저 넣어 재고가 모자라지 않게 ----------
const statements = []; // 이미 있는 행을 고치는 SQL (지금 값에 더하고 빼기만)
const touchedBase = new Set();
const busy = new Set(['1000123', '1000126', '1000132', '1000133', '1000206', '1000302', '1000309', '1000408', '1000409', '1000410', '1000411', '1000501', '1000502', '1000612', '1000613', '1000614']); // 12월에 재고 이력이 있는 상품은 이력 순서가 섞이지 않게 뺌
const sizesOf = by(base.product_size, 'product_code'), colorsOf = by(base.product_color, 'product_code'), optionsOf = by(base.product_option, 'product_code');
for (const p of base.product) {
  if (busy.has(p.product_code) || p.status === 'ENDED' || p.status === 'PAUSED' || p.inspect_status !== 'APPROVED' || p.sale_started_at > '2026-12-01') continue;
  const opts = optionsOf[p.product_code].filter((o) => (o.status || 'ACTIVE') === 'ACTIVE' && !o.extra_price);
  if (!opts.length) continue;
  catalog.push({ code: p.product_code, cat: p.category_code, top: topOf(p.category_code), brand: p.brand_id, name: p.product_name, list: p.list_price, sale: p.sale_price, gender: p.gender, start: T('2026-12-01 00:00:00'), base: true,
    options: opts.map((o) => ({ no: o.option_no, color: colorsOf[p.product_code].find((c) => c.color_no === o.color_no).brand_color_name, size: sizesOf[p.product_code].find((s) => s.size_no === o.size_no).size_label })) });
}
const q = (v) => (v === null || v === undefined ? 'NULL' : typeof v === 'number' ? String(v) : `'${String(v).replace(/\\/g, '\\\\').replace(/'/g, "''")}'`);
function moveStock(code, no, type, qty, actor, who, when, orderNo, itemNo) {
  statements.push(`INSERT INTO product_stock_history (product_code, option_no, history_no, change_type, change_qty, after_stock_qty, order_no, item_no, actor_type, created_by, updated_by, created_at, updated_at) SELECT s.product_code, s.option_no, (SELECT MAX(h.history_no) + 1 FROM product_stock_history h WHERE h.product_code = s.product_code AND h.option_no = s.option_no), ${q(type)}, ${qty}, s.stock_qty + ${qty}, ${q(orderNo)}, ${q(itemNo)}, ${q(actor)}, ${q(who)}, ${q(who)}, ${q(fmt(when))}, ${q(fmt(when))} FROM product_option_stock s WHERE s.product_code = ${q(code)} AND s.option_no = ${no};`);
  statements.push(`UPDATE product_option_stock SET stock_qty = stock_qty + ${qty}, updated_by = ${q(who)}, updated_at = ${q(fmt(when))} WHERE product_code = ${q(code)} AND option_no = ${no};`);
}
const restocked = new Set();

// ---------- 회원 ----------
const members = MEMBERS.map((m, i) => {
  const joined = at(T('2026-09-05 00:00:00') + Math.floor((i * 83) / MEMBERS.length) * DAY, 9 + ((i * 5) % 13), (i * 17) % 60);
  const app = pick(['APP_IOS', 'APP_ANDROID', 'PC_WEB', 'MOBILE_WEB']);
  const ip = `198.51.100.${110 + i}`, last = at(T('2026-12-20 00:00:00') + int(0, 7) * DAY, int(8, 17), int(0, 59));
  const M = (t, r, when = joined) => add(t, { member_id: m.id, ...r }, m.id, when);
  const women = m.g === 'F';
  const h = women ? int(155, 172) : int(168, 185), w = Math.round((h - 100) * (women ? 0.84 : 0.95)) + int(-4, 6);
  const body = { height_cm: h, weight_kg: w, top_size: women ? (w < 52 ? 'S' : w < 59 ? 'M' : 'L') : w < 70 ? 'M' : w < 78 ? 'L' : 'XL', bottom_size: women ? String(Math.min(28, 24 + Math.floor((w - 44) / 4 + 1))) : String(28 + 2 * Math.min(3, Math.max(0, Math.floor((w - 62) / 6)))), shoe_size_mm: women ? 225 + 5 * Math.min(5, Math.max(0, Math.floor((h - 154) / 3))) : 250 + 10 * Math.min(3, Math.max(0, Math.floor((h - 167) / 5))) };
  add('member_account', { member_id: m.id, password_hash: `$2b$10$${m.id}ExampleHashOnlyForSeed${'0'.repeat(60)}`.slice(0, 60), member_name: m.name, nickname: m.nick, email: `${m.id}@example.com`, phone_enc: `ENC(AES256:${m.id}-phone)`, phone_hash: `hmac-phone-${m.id}`, birth_date: m.birth, gender: m.g, ci_hash: `hmac-ci-${m.id}`, join_channel: app, verified_at: fmt(joined), email_verified_at: fmt(joined), grade_code: 'GREEN', status: 'ACTIVE' }, m.id, joined);
  add('member_login', { member_id: m.id, last_login_at: fmt(last), login_fail_count: 0 }, m.id, joined, m.id, last);
  if (i % 8 !== 5) M('member_body', { ...body, is_review_public: i % 6 === 4 ? 'N' : 'Y' });
  M('member_address', { address_no: 1, address_name: '집', recipient_name: m.name, recipient_phone_enc: `ENC(AES256:${m.id}-phone)`, zipcode: m.zip, address1: m.addr, address2: m.addr2, is_default: 'Y', delivery_request: pick(['문 앞에 놓아 주세요', '경비실에 맡겨 주세요', undefined, '배송 전 문자 부탁드려요']) });
  shuffle(base.style.map((s) => s.style_code)).slice(0, int(1, 3)).forEach((s) => M('member_style', { style_code: s }));
  add('member_grade_history', { member_id: m.id, history_no: 1, grade_code: 'GREEN', change_type: 'JOIN', applied_at: fmt(joined) }, 'SYSTEM', joined);
  M('member_status_history', { history_no: 1, status: 'ACTIVE', actor_type: 'CUSTOMER', reason: '회원 가입' });
  const mk = i % 3 !== 0;
  ['SERVICE', 'PRIVACY', 'AGE_14', ...(mk ? ['MARKETING'] : [])].forEach((t, k) => M('member_terms_agreement', { agreement_no: k + 1, terms_type: t, version: 1, is_agreed: 'Y', ip_address: ip }));
  M('member_notification_setting', { is_sms_marketing: mk && i % 2 ? 'Y' : 'N', is_email_marketing: mk ? 'Y' : 'N', is_push_marketing: mk && app.startsWith('APP') ? 'Y' : 'N', is_night_push_marketing: 'N', marketing_agreed_at: mk ? fmt(joined) : undefined, is_like_alert: 'Y' });
  const ua = { APP_IOS: 'FashionMall/1.4.0 (iPhone; iOS 18.1)', APP_ANDROID: 'FashionMall/1.4.0 (Android 15)', PC_WEB: 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/131.0', MOBILE_WEB: 'Mozilla/5.0 (iPhone; CPU iPhone OS 18_1 like Mac OS X) Safari/604.1' }[app];
  M('member_login_history', { login_no: 1, login_method: 'PASSWORD', login_result_type: 'SUCCESS', login_channel: app, ip_address: ip, user_agent: ua }, last);
  return { ...m, app, ip, joined, body: i % 8 !== 5 ? body : null, pub: i % 6 !== 4, events: [], address: out.member_address.at(-1) };
});

// ---------- 주문 → 출고 → 구매 확정 → 리뷰 ----------
const ORDERS = 170;
const CARDS = [['SHINHAN', '5409-12'], ['KB', '4037-03'], ['SAMSUNG', '4333-27'], ['HYUNDAI', '4401-96'], ['LOTTE', '4148-12'], ['HANA', '4407-33']];
const dayNo = {}, sold = {}, usedReview = new Set(), reviews = [];
const wants = (m, c) => c.gender === 'UNISEX' || (m.g === 'F') === (c.gender === 'WOMEN');
const times = Array.from({ length: ORDERS }, (_, i) => at(T('2026-12-01 00:00:00') + Math.floor((i * 27) / ORDERS) * DAY, 0, 0) + int(8 * 60, 23 * 60) * MIN).map((t) => Math.min(t, NOW - 20 * MIN)).sort((a, b) => a - b);
const KIND = { CLOTHING: null, SHOES: 'SHOES', BAG: 'BAG', ACC: 'ACC' };
const kindOf = (c) => KIND[c.top] || ({ COAT: 'OUTER', TRENCH_COAT: 'OUTER', JACKET: 'OUTER', JUMPER: 'OUTER', PADDING: 'OUTER', VEST: 'OUTER', KNIT: 'TOP', CARDIGAN: 'TOP', SHIRT: 'TOP', T_SHIRT: 'TOP', BLOUSE: 'TOP', SWEATSHIRT: 'TOP', HOODIE: 'TOP', SLACKS: 'BOTTOM', DENIM_PANTS: 'BOTTOM', WIDE_PANTS: 'BOTTOM', SHORTS: 'BOTTOM' }[c.cat] || 'DRESS');
times.forEach((t, i) => {
  const m = members[(i * 7 + int(0, 2)) % members.length];
  const day = fmt(t).slice(0, 10);
  const no = `${day.replace(/-/g, '')}${String(100 + (dayNo[day] = (dayNo[day] || 0) + 1)).padStart(6, '0')}`;
  const pool = catalog.filter((c) => c.start < t - HOUR && wants(m, c));
  const lines = [];
  for (let k = pick([1, 1, 1, 2, 2, 3]); k > 0; k--) {
    // 적게 팔린 상품을 먼저: 여러 상품에 리뷰가 고루 생기게 (가끔은 인기 상품이 더 팔리게)
    const c = rnd() < 0.3 ? pick(pool) : pool.filter((x) => !sold[x.code]).length ? pick(pool.filter((x) => !sold[x.code])) : pick(pool);
    if (lines.some((l) => l.c === c)) continue;
    const mine = m.body && c.options.filter((o) => o.size === 'FREE' || [m.body.top_size, m.body.bottom_size, String(m.body.shoe_size_mm)].includes(o.size));
    const o = pick(mine && mine.length ? mine : c.options);
    if (!c.base && o.row.stock_qty < 4) continue;
    sold[c.code] = (sold[c.code] || 0) + 1;
    lines.push({ c, o, qty: c.sale < 60000 && rnd() < 0.15 ? 2 : 1 });
  }
  if (!lines.length) return;
  const who = m.id, paidAt = t + 40000;
  const brands = [...new Set(lines.map((l) => l.c.brand))];
  const fee = {}, amount = {};
  for (const b of brands) {
    amount[b] = lines.filter((l) => l.c.brand === b).reduce((s, l) => s + l.c.sale * l.qty, 0);
    const p = policyOf[b];
    fee[b] = p.free_shipping_min_amount != null && amount[b] >= p.free_shipping_min_amount ? 0 : p.base_shipping_fee;
  }
  const goods = Object.values(amount).reduce((a, b) => a + b, 0), ship = Object.values(fee).reduce((a, b) => a + b, 0);
  add('orders', { order_no: no, order_sheet_key: uuid(no), member_id: who, order_type: 'NORMAL', order_channel: m.app, orderer_name: m.name, orderer_phone_enc: `ENC(AES256:${who}-phone)`, orderer_phone_hash: `hmac-phone-${who}`, orderer_email: `${who}@example.com`, product_amount: goods, discount_amount: 0, point_amount: 0, shipping_fee: ship, pay_amount: goods + ship, status: 'PAID', paid_at: fmt(paidAt) }, who, t, who, paidAt);
  for (const b of brands) add('order_brand', { order_no: no, brand_id: b, brand_name_en: brandOf[b].brand_name_en, product_amount: amount[b], shipping_fee: fee[b], extra_shipping_fee: 0 }, who, t);
  const a = m.address;
  add('order_delivery', { order_no: no, recipient_name: a.recipient_name, recipient_phone_enc: a.recipient_phone_enc, zipcode: a.zipcode, address1: a.address1, address2: a.address2, delivery_request: a.delivery_request }, who, t);
  ['ORDER_PURCHASE', 'ORDER_SELLER_PRIVACY'].forEach((x) => add('order_terms_agreement', { order_no: no, terms_type: x, version: 1, ip_address: m.ip }, who, t));
  const way = pick(['CARD', 'CARD', 'CARD', 'EASY_PAY', 'EASY_PAY', 'BANK_TRANSFER', 'MOBILE']);
  add('payment', { order_no: no, payment_no: 1, tx_type: 'PAY', payment_type: 'ORDER', pay_method: way, easy_pay_provider: way === 'EASY_PAY' ? pick(['KAKAOPAY', 'NAVERPAY', 'TOSSPAY']) : undefined, pg_provider: 'TOSS', pg_tx_id: `tx${no}${hash(no).slice(0, 6)}`, amount: goods + ship, cancelled_amount: 0, status: 'COMPLETED', bank_code: way === 'BANK_TRANSFER' ? pick(['004', '088', '020']) : undefined, completed_at: fmt(paidAt) }, who, t, who, paidAt);
  if (way === 'CARD') { const [co, bin] = pick(CARDS); add('payment_card', { order_no: no, payment_no: 1, card_company_code: co, card_no_masked: `${bin}**-****-${int(1000, 9999)}`, installment_months: goods >= 200000 ? pick([0, 0, 3, 6]) : 0, approval_no: String(int(10000000, 99999999)) }, who, t); }

  // 브랜드마다 출고 1건: 다음 날 준비·송장·집하, 이틀 뒤 배송 완료
  const flow = {};
  brands.forEach((b, k) => {
    const prep = at(t + DAY, 9, 10 + ((i * 7) % 45)), inv = at(t + DAY, 13, (i * 11) % 60), out_ = at(t + DAY, 17, (i * 13) % 50), hub = at(t + 2 * DAY, 2, (i * 5) % 60), done = at(t + (2 + (i % 3 === 0 ? 1 : 0)) * DAY, 12 + (i % 6), (i * 19) % 60);
    const f = (flow[b] = { no: k + 1, prep: prep < NOW ? prep : 0, inv: inv < NOW ? inv : 0, out: out_ < NOW ? out_ : 0, done: done < NOW ? done : 0 });
    if (!f.prep) return;
    const s = f.done ? 'DELIVERED' : f.out ? 'SHIPPING' : f.inv ? 'INVOICED' : 'READY';
    add('delivery_shipment', { order_no: no, shipment_no: k + 1, brand_id: b, status: s, carrier_code: f.inv ? pick(['CJ', 'CJ', 'HANJIN', 'LOTTE', 'POST']) : undefined, invoice_no: f.inv ? `63${String(1000000000 + i * 7919 + k)}` : undefined, invoiced_at: f.inv ? fmt(inv) : undefined, shipped_at: f.out ? fmt(out_) : undefined, delivered_at: f.done ? fmt(done) : undefined }, actorOf[b], prep, f.out ? 'SYSTEM' : actorOf[b], f.done || f.out || f.inv || f.prep);
    [[f.out, 'PICKED_UP', '출고지 집배점', '상품을 인수했습니다'], [f.out && hub < NOW ? hub : 0, 'IN_TRANSIT', '곤지암 Hub', '간선 상차'], [f.done, 'DELIVERED', '도착지 집배점', '배송 완료']].filter((e) => e[0]).forEach((e, n) => add('delivery_tracking', { order_no: no, shipment_no: k + 1, tracking_no: n + 1, event_type: e[1], event_location: e[2], event_message: e[3], event_at: fmt(e[0]) }, 'SYSTEM', e[0]));
  });

  lines.forEach((l, k) => {
    const { c, o, qty } = l, f = flow[c.brand], itemNo = k + 1;
    const early = i % 5 !== 0; // 다섯에 하나는 자동 구매 확정을 기다림
    const conf = f.done ? (early ? f.done + int(1, 4) * DAY + int(1, 5) * HOUR : f.done + 7 * DAY + 10 * MIN) : 0;
    const confirmed = conf && conf < NOW ? conf : 0;
    const status = confirmed ? 'CONFIRMED' : f.done ? 'DELIVERED' : f.out ? 'SHIPPING' : f.prep ? 'PREPARING' : 'ORDERED';
    const earn = Math.floor(c.sale * qty * 0.005);
    add('order_item', { order_no: no, item_no: itemNo, brand_id: c.brand, product_code: c.code, option_no: o.no, product_name: c.name, brand_color_name: o.color, size_label: o.size, list_price: c.list, sale_price: c.sale, extra_price: 0, quantity: qty, discount_amount: 0, point_amount: 0, earn_point: earn, commission_rate: rateOf(c.brand, day), status, confirmed_at: confirmed ? fmt(confirmed) : undefined }, who, t, confirmed ? (early ? who : 'SYSTEM') : f.out ? 'SYSTEM' : f.prep ? actorOf[c.brand] : who, confirmed || f.done || f.out || f.prep || paidAt);
    const brandActor = actorOf[c.brand].startsWith('A:') ? 'ADMIN' : 'BRAND';
    let prev;
    [[paidAt, 'ORDERED', 'CUSTOMER', who], [f.prep, 'PREPARING', brandActor, actorOf[c.brand], brandActor === 'ADMIN' ? '자체 브랜드 출고 준비' : undefined], [f.out, 'SHIPPING', 'SYSTEM', 'SYSTEM'], [f.done, 'DELIVERED', 'SYSTEM', 'SYSTEM'], [confirmed, 'CONFIRMED', early ? 'CUSTOMER' : 'SYSTEM', early ? who : 'SYSTEM', early ? undefined : '배송 완료 7일 후 자동 구매 확정']].filter((e) => e[0]).forEach((e, n) => { add('order_item_history', { order_no: no, item_no: itemNo, history_no: n + 1, prev_status: prev, status: e[1], actor_type: e[2], reason: e[4] }, e[3], e[0]); prev = e[1]; });
    if (f.prep) add('delivery_shipment_item', { order_no: no, item_no: itemNo, shipment_no: f.no, brand_id: c.brand, quantity: qty }, actorOf[c.brand], f.prep);
    if (c.base) {
      const key = `${c.code}/${o.no}`;
      touchedBase.add(c.code);
      if (!restocked.has(key)) { restocked.add(key); l.restock = true; }
      l.move = () => { if (l.restock) moveStock(c.code, o.no, 'INBOUND', 10, brandActor, actorOf[c.brand], T('2026-12-01 07:00:00')); moveStock(c.code, o.no, 'ORDER', -qty, 'CUSTOMER', who, t, no, itemNo); };
      l.move();
    } else {
      o.row.stock_qty -= qty; o.row.updated_by = who; o.row.updated_at = fmt(t);
      add('product_stock_history', { product_code: c.code, option_no: o.no, history_no: ++o.hist, change_type: 'ORDER', change_qty: -qty, after_stock_qty: o.row.stock_qty, order_no: no, item_no: itemNo, actor_type: 'CUSTOMER' }, who, t);
    }
    if (confirmed && earn > 0) m.events.push({ t: confirmed, type: 'EARN_ORDER', point: earn, no, itemNo });

    // 리뷰: 구매 확정한 상품의 열에 아홉쯤
    if (confirmed && rnd() < 0.9) {
      const when = Math.min(confirmed + int(5, 40) * MIN + (rnd() < 0.4 ? int(1, 2) * DAY : 0), NOW - MIN);
      const kind = kindOf(c), pools = REVIEW[kind];
      const wear = c.top === 'CLOTHING' || c.top === 'SHOES';
      const rating = pick([5, 5, 5, 5, 5, 4, 4, 4, 4, 3]);
      const fit = !wear ? undefined : pick(['TRUE_TO_SIZE', 'TRUE_TO_SIZE', 'TRUE_TO_SIZE', 'TRUE_TO_SIZE', 'LARGE', 'SMALL']);
      let content;
      for (let n = 0; n < 60 && (!content || usedReview.has(content)); n++) {
        const size = o.size === 'FREE' ? '' : ` ${o.size}`;
        content = [pick([`${o.color}${size} 받았어요.`, `${o.color} 색으로 샀는데 화면이랑 같아요.`, '', '']), pick(rating === 5 ? pools.best : rating === 4 ? pools.good : pools.soso), wear ? pick(REVIEW.fit[c.top === 'SHOES' ? 'SHOES' : 'WEAR'][fit]) : '', rnd() < 0.7 ? pick(pools.tail) : ''].filter(Boolean).join(' ');
      }
      usedReview.add(content);
      const photo = rnd() < 0.35 ? int(1, 2) : 0;
      const body = m.body || {};
      const r = add('product_review', { order_no: no, item_no: itemNo, member_id: who, product_code: c.code, rating, content, size_fit_type: fit, width_fit_type: c.top === 'SHOES' ? pick(['NORMAL', 'NORMAL', 'NARROW', 'WIDE']) : undefined, ...body, is_body_public: m.body && m.pub ? 'Y' : 'N', is_photo_review: photo ? 'Y' : 'N', helpful_count: 0, status: 'ACTIVE' }, who, when);
      reviews.push({ row: out.product_review.at(-1), when, r });
      for (let n = 1; n <= photo; n++) add('product_review_image', { order_no: no, item_no: itemNo, image_no: n, image_url: `https://cdn.example.com/review/${no}-${itemNo}-${n}.jpg`, sort_order: n }, who, when);
      m.events.push({ t: when, type: 'EARN_REVIEW', point: photo ? 1000 : 500, no, itemNo, reason: photo ? '포토 리뷰 작성' : '리뷰 작성' });
      const replyAt = at(when + DAY, 10, (i * 3) % 60);
      if (rnd() < 0.35 && replyAt < NOW) add('product_review_reply', { order_no: no, item_no: itemNo, reply_content: pick(rating === 3 ? REVIEW.replySoso : REVIEW.reply) }, actorOf[c.brand], replyAt);
    }
  });
});
for (const { row, when } of reviews) {
  const n = pick([0, 0, 1, 1, 2, 3, 5]);
  const fans = shuffle(members.filter((x) => x.id !== row.member_id)).slice(0, n);
  let c = 0;
  for (const x of fans) { const t = when + int(2, 60) * HOUR; if (t >= NOW) continue; add('product_review_helpful', { order_no: row.order_no, item_no: row.item_no, member_id: x.id }, x.id, t); c++; }
  row.helpful_count = c;
}
// 포인트: 시간 순으로 잔액을 쌓음
for (const m of members) {
  let bal = 0;
  m.events.sort((a, b) => a.t - b.t).forEach((e, k) => { bal += e.point; add('member_point_history', { member_id: m.id, history_no: k + 1, change_type: e.type, change_point: e.point, after_point_balance: bal, remaining_point: e.point, expires_at: fmt(T(fmt(e.t).replace('2026', '2027'))), order_no: e.no, item_no: e.itemNo, reason: e.reason }, 'SYSTEM', e.t); });
  add('member_point', { member_id: m.id, point_balance: bal }, m.id, m.joined, bal ? 'SYSTEM' : m.id, bal ? m.events.at(-1).t : m.joined);
}
// 찜
const likedBrand = new Set();
for (const m of members) {
  shuffle(catalog.filter((c) => wants(m, c))).slice(0, int(4, 14)).forEach((c) => {
    const t = Math.min(Math.max(c.start, m.joined) + int(3, 200) * HOUR, NOW - int(1, 90) * MIN);
    add('product_like', { member_id: m.id, product_code: c.code, liked_price: c.sale }, m.id, t);
    if (c.base) touchedBase.add(c.code);
  });
  shuffle(Object.keys(brandOf)).slice(0, int(1, 5)).forEach((b) => { likedBrand.add(b); add('brand_like', { member_id: m.id, brand_id: b }, m.id, Math.min(Math.max(m.joined, CONTRACT + 3 * DAY) + int(1, 500) * HOUR, NOW - MIN)); });
}

// 일별 방문: 11-28 ~ 12-27 30일. 난수를 따로 써서 위에서 만든 데이터는 그대로
{
  let no = 20261128;
  const r = () => (no = (no * 48271) % 2147483647) / 2147483647;
  for (let d = 0; d < 30; d++) {
    const day = T('2026-11-28 00:00:00') + d * DAY;
    const last = Math.min(day + DAY, NOW) - MIN;
    const weekend = [0, 6].includes(new Date(day).getUTCDay());
    const n = Math.round((52 + d * 0.9 + (weekend ? 18 : 0)) * (0.85 + r() * 0.3) * ((last - day) / DAY));
    const seen = new Set();
    while (seen.size < n) seen.add(Math.floor(r() ** 1.6 * 900)); // 자주 오는 방문자가 있게
    for (const v of seen) {
      const start = Math.min(day + Math.floor((8 + r() * 16) * HOUR), last - 30 * MIN * r());
      const views = 1 + Math.floor(-Math.log(1 - r() * 0.99) * 4.2);
      add('visit_daily', { visit_date: fmt(day).slice(0, 10), visitor_key: uuid('visitor-' + v), page_view_count: views, visit_channel: v % 5 < 3 ? 'MOBILE_WEB' : 'PC_WEB' }, 'SYSTEM', start, 'SYSTEM', Math.min(start + (views - 1) * 50000, last));
    }
  }
}

// ---------- 머문 시간 (사용자 요청 2026-12-30) ----------
// 일별 방문과 같은 30일, 날마다 조회 수의 합 = 그날 페이지뷰. 난수를 따로 써서 위에서 만든 데이터는 그대로. 판매 중지한 상품은 뺌
{
  let no = 20261230;
  const r = () => (no = (no * 48271) % 2147483647) / 2147483647;
  const pickBy = (list, sum) => { let x = r() * sum; return list.find((v) => (x -= v.w) < 0) || list.at(-1); };
  // [화면 유형, 조회 비중, 평균 초]
  const PAGES = [['MAIN', 15, 32], ['LIST', 23, 54], ['PRODUCT', 34, 0], ['SEARCH', 7, 38], ['BRAND', 6, 43], ['TASTE', 2, 66], ['CART', 5, 48], ['ORDER', 2.5, 118], ['MYPAGE', 3, 41], ['LOGIN', 2, 27], ['ETC', 0.5, 12]].map(([type, w, sec]) => ({ type, w, sec }));
  const sold = {};
  for (const i of out.order_item) sold[i.product_code] = (sold[i.product_code] || 0) + 1;
  const shown = catalog.filter((c) => c.code < '1000831' || c.code > '1000842')
    .map((c) => ({ c, w: 0.6 + r() + (sold[c.code] || 0) * 1.1, sec: 34 + r() * 46 }));
  // 관심은 높은데 거의 안 팔린 상품: 한 번 이하로 팔린 상품 가운데 6개마다 1개
  shown.filter((v) => (sold[v.c.code] || 0) <= 1 && v.c.start < T('2026-12-12 00:00:00')).forEach((v, i) => { if (i % 6 === 2) { v.w = 4.5 + r() * 2.5; v.sec = 96 + r() * 60; } });
  const stay = (sec) => Math.max(1, Math.min(1800, Math.round(-Math.log(1 - r() * 0.98) * sec)));
  for (const [date, list] of Object.entries(by(out.visit_daily, 'visit_date'))) {
    const day = T(date + ' 00:00:00'), pages = {}, goods = {};
    const now = shown.filter((v) => v.c.start < day), sum = now.reduce((a, v) => a + v.w, 0), all = PAGES.reduce((a, v) => a + v.w, 0);
    for (let n = list.reduce((a, v) => a + v.page_view_count, 0); n > 0; n--) {
      let p = pickBy(PAGES, all);
      if (p.type === 'PRODUCT' && !now.length) p = PAGES[0];
      const v = p.type === 'PRODUCT' ? pickBy(now, sum) : null, sec = stay(v ? v.sec : p.sec);
      for (const [m, k] of v ? [[pages, p.type], [goods, v.c.code]] : [[pages, p.type]]) { m[k] ??= [0, 0]; m[k][0]++; m[k][1] += sec; }
    }
    const from = day + 8 * HOUR, to = Math.min(day + DAY, NOW) - MIN;
    for (const p of PAGES) if (pages[p.type]) add('visit_page_daily', { visit_date: date, page_type: p.type, view_count: pages[p.type][0], stay_seconds: pages[p.type][1] }, 'SYSTEM', from, 'SYSTEM', to);
    for (const c of Object.keys(goods).sort()) add('visit_product_daily', { visit_date: date, product_code: c, view_count: goods[c][0], stay_seconds: goods[c][1] }, 'SYSTEM', from, 'SYSTEM', to);
  }
}

// ---------- 반품 · 교환 (사용자 요청 2026-12-28) ----------
// 리뷰·적립까지 끝난 위의 주문은 그대로 두고 반품·교환용 주문을 새로 만듦. 이미 데이터를 넣은 DB에는 이 구간만 담은 docs/sql/changes/2026-12-28_claims.sql
// 금액 규칙은 서버의 ReturnRefundService·PartnerClaimService와 같게. 쿠폰·포인트를 쓰지 않은 카드·간편결제 주문만
const before = Object.fromEntries(Object.entries(out).map(([k, v]) => [k, v.length]));
const beforeStatements = statements.length;
const claimDays = {};
seedNo = 20261230;
{
  const left = {}; // 같은 옵션을 여러 번 골라도 재고가 모자라지 않게
  const stockOf = (c, o) => (left[`${c.code}/${o.no}`] ??= c.base ? (restocked.has(`${c.code}/${o.no}`) ? 6 : 0) : o.row.stock_qty);
  const free = (c) => c.options.filter((o) => stockOf(c, o) >= 3);
  const usedProduct = new Set();
  CLAIMS.forEach(([b, kind, reasonType, text, goal, dayNum, extra, rejectText], i) => {
    const ex = kind === 'E', seller = ['DEFECT', 'DAMAGED', 'WRONG_ITEM', 'DELAY'].includes(reasonType), actor = actorOf[b], p = policyOf[b];
    if (!actor.startsWith('B:')) throw new Error('브랜드 관리자가 없는 브랜드: ' + b);
    const t = T(`2026-12-${p2(dayNum)} 00:00:00`) + int(9 * 60, 22 * 60) * MIN;
    const fits = (c) => c.brand === b && c.start < t && !usedProduct.has(c.code) && free(c).length >= (ex ? 2 : 1) && (reasonType !== 'SIZE' || c.options.some((o) => o.size !== 'FREE'));
    // 교환은 같은 컬러의 다른 사이즈로 (불량이면 같은 옵션으로)
    const pairs = (c) => free(c).flatMap((o) => (ex && !seller ? free(c).filter((x) => x !== o && x.color === o.color) : [o]).map((x) => [o, x]));
    const main = pick(catalog.filter((c) => fits(c) && pairs(c).length));
    if (!main) throw new Error('반품 예시에 쓸 상품이 없음: ' + b);
    usedProduct.add(main.code);
    const [opt, swap] = pick(pairs(main));
    const lines = [{ c: main, o: opt }];
    if (extra) {
      const c = pick(catalog.filter((x) => x.brand === b && x.start < t && x.gender === main.gender && !usedProduct.has(x.code) && free(x).length));
      if (c) { usedProduct.add(c.code); lines.push({ c, o: pick(free(c)) }); }
    }
    const m = pick(members.filter((x) => wants(x, main) && x.joined < t));
    const who = m.id, day = fmt(t).slice(0, 10), paidAt = t + 40000, a = m.address;
    const no = `${day.replace(/-/g, '')}${String(500 + (claimDays[day] = (claimDays[day] || 0) + 1)).padStart(6, '0')}`;
    const goods = lines.reduce((s, l) => s + l.c.sale, 0);
    const ship = p.free_shipping_min_amount != null && goods >= p.free_shipping_min_amount ? 0 : p.base_shipping_fee;

    // 신청 흐름: 신청 → 승인 → 입고 → 검수(반품 환불 / 교환 재배송) → 재배송 완료
    const prep = at(t + DAY, 9, 10 + i), done = at(t + 2 * DAY, 12 + (i % 5), (i * 13) % 60);
    const ask = done + int(4, 20) * HOUR, ok = at(ask + DAY, 10, (i * 7) % 60), back = at(ok + 2 * DAY, 11, (i * 11) % 60), check = back + 3 * HOUR;
    const inv = at(check + DAY, 13, (i * 3) % 60), out2 = at(check + DAY, 17, (i * 5) % 60), done2 = at(check + 2 * DAY, 14, (i * 9) % 60);
    const steps = { REQUESTED: 1, WITHDRAWN: 1, COLLECTING: 2, COLLECTED: 3, REJECTED: 3, RESHIPPING: 4, COMPLETED: ex ? 5 : 4 }[goal];
    const closed = goal === 'WITHDRAWN' ? ask + 5 * HOUR : goal === 'REJECTED' ? check : goal === 'COMPLETED' ? (ex ? done2 : check) : 0;
    const shipped2 = ex && steps >= 4 && (goal === 'COMPLETED' || i % 2 === 1); // 재배송중 두 건은 송장 전 하나, 배송중 하나
    const lastAt = Math.max(ask, closed, steps >= 2 ? ok : 0, steps >= 3 ? back : 0, steps >= 4 ? check : 0, shipped2 ? out2 : 0);
    if (lastAt > NOW) throw new Error(`아직 오지 않은 시각: ${b} ${goal} ${fmt(lastAt)}`);
    const refunded = !ex && goal === 'COMPLETED';

    add('orders', { order_no: no, order_sheet_key: uuid(no), member_id: who, order_type: 'NORMAL', order_channel: m.app, orderer_name: m.name, orderer_phone_enc: `ENC(AES256:${who}-phone)`, orderer_phone_hash: `hmac-phone-${who}`, orderer_email: `${who}@example.com`, product_amount: goods, discount_amount: 0, point_amount: 0, shipping_fee: ship, pay_amount: goods + ship, status: 'PAID', paid_at: fmt(paidAt) }, who, t, who, paidAt);
    add('order_brand', { order_no: no, brand_id: b, brand_name_en: brandOf[b].brand_name_en, product_amount: goods, shipping_fee: ship, extra_shipping_fee: 0 }, who, t);
    add('order_delivery', { order_no: no, recipient_name: a.recipient_name, recipient_phone_enc: a.recipient_phone_enc, zipcode: a.zipcode, address1: a.address1, address2: a.address2, delivery_request: a.delivery_request }, who, t);
    ['ORDER_PURCHASE', 'ORDER_SELLER_PRIVACY'].forEach((x) => add('order_terms_agreement', { order_no: no, terms_type: x, version: 1, ip_address: m.ip }, who, t));

    // 결제 1 = 주문, 2 = 반품 환불 또는 교환 배송비
    const card = (payNo, when) => { const [co, bin] = pick(CARDS); add('payment_card', { order_no: no, payment_no: payNo, card_company_code: co, card_no_masked: `${bin}**-****-${int(1000, 9999)}`, installment_months: 0, approval_no: String(int(10000000, 99999999)) }, who, when); };
    const easy = i % 3 === 1 ? pick(['KAKAOPAY', 'NAVERPAY', 'TOSSPAY']) : undefined, way = easy ? 'EASY_PAY' : 'CARD';
    // 고객 귀책이면 반품 배송비와 깨진 무료 배송의 처음 배송비를 빼고, 판매자 귀책이면 모두 돌려보냈을 때 배송비도 환불
    const keep = goods - main.sale;
    const deduct = seller ? 0 : p.return_shipping_fee + (ship === 0 && p.free_shipping_min_amount != null && p.base_shipping_fee > 0 && keep < p.free_shipping_min_amount ? p.base_shipping_fee : 0);
    const shipBack = seller && keep === 0 ? ship : 0;
    const refund = main.sale + shipBack - deduct;
    if (refund <= 0) throw new Error('환불 금액이 0 이하: ' + no);
    add('payment', { order_no: no, payment_no: 1, tx_type: 'PAY', payment_type: 'ORDER', pay_method: way, easy_pay_provider: easy, pg_provider: 'TOSS', pg_tx_id: `tx${no}${hash(no).slice(0, 6)}`, amount: goods + ship, cancelled_amount: refunded ? refund : 0, status: 'COMPLETED', completed_at: fmt(paidAt) }, who, t, refunded ? actor : who, refunded ? check : paidAt);
    if (!easy) card(1, t);

    const ship1 = (n, claimNo, from, invAt, outAt, doneAt, list) => {
      const s = doneAt ? 'DELIVERED' : outAt ? 'SHIPPING' : invAt ? 'INVOICED' : 'READY';
      add('delivery_shipment', { order_no: no, shipment_no: n, brand_id: b, claim_no: claimNo, status: s, carrier_code: invAt ? 'CJ' : undefined, invoice_no: invAt ? `64${String(1000000000 + i * 7919 + n)}` : undefined, invoiced_at: invAt ? fmt(invAt) : undefined, shipped_at: outAt ? fmt(outAt) : undefined, delivered_at: doneAt ? fmt(doneAt) : undefined }, actor, from, outAt ? 'SYSTEM' : actor, doneAt || outAt || invAt || from);
      [[outAt, 'PICKED_UP', '출고지 집배점', '상품을 인수했습니다'], [doneAt, 'DELIVERED', '도착지 집배점', '배송 완료']].filter((e) => e[0]).forEach((e, k) => add('delivery_tracking', { order_no: no, shipment_no: n, tracking_no: k + 1, event_type: e[1], event_location: e[2], event_message: e[3], event_at: fmt(e[0]) }, 'SYSTEM', e[0]));
      list.forEach((itemNo) => add('delivery_shipment_item', { order_no: no, item_no: itemNo, shipment_no: n, brand_id: b, quantity: 1 }, actor, from));
    };
    ship1(1, undefined, prep, at(prep, 13, i), at(prep, 17, i), done, lines.map((_, k) => k + 1));
    lines.forEach((l, k) => {
      const back1 = refunded && k === 0;
      add('order_item', { order_no: no, item_no: k + 1, brand_id: b, product_code: l.c.code, option_no: l.o.no, product_name: l.c.name, brand_color_name: l.o.color, size_label: l.o.size, list_price: l.c.list, sale_price: l.c.sale, extra_price: 0, quantity: 1, discount_amount: 0, point_amount: 0, earn_point: back1 ? 0 : Math.floor(l.c.sale * 0.005), commission_rate: rateOf(b, day), status: back1 ? 'RETURNED' : 'DELIVERED' }, who, t, back1 ? actor : 'SYSTEM', back1 ? check : done);
      let prev;
      [[paidAt, 'ORDERED', 'CUSTOMER', who], [prep, 'PREPARING', 'BRAND', actor], [at(prep, 17, i), 'SHIPPING', 'SYSTEM', 'SYSTEM'], [done, 'DELIVERED', 'SYSTEM', 'SYSTEM'], [back1 ? check : 0, 'RETURNED', 'BRAND', actor, '반품 검수 완료']].filter((e) => e[0]).forEach((e, n) => { add('order_item_history', { order_no: no, item_no: k + 1, history_no: n + 1, prev_status: prev, status: e[1], actor_type: e[2], reason: e[4] }, e[3], e[0]); prev = e[1]; });
      left[`${l.c.code}/${l.o.no}`]--;
      moveStock(l.c.code, l.o.no, 'ORDER', -1, 'CUSTOMER', who, t, no, k + 1);
    });

    // 신청
    const fee = seller ? 0 : ex ? p.exchange_shipping_fee : p.return_shipping_fee, name = ex ? '교환' : '반품';
    add('delivery_claim', { order_no: no, claim_no: 1, brand_id: b, claim_type: ex ? 'EXCHANGE' : 'RETURN', claim_reason_type: reasonType, claim_reason: text, fault_type: seller ? 'SELLER' : 'CUSTOMER', claim_shipping_fee: fee, fee_pay_method: fee === 0 ? 'NONE' : ex ? 'PAYMENT' : 'REFUND_DEDUCT', status: goal, reject_reason: rejectText, approved_at: steps >= 2 ? fmt(ok) : undefined, collected_at: steps >= 3 ? fmt(back) : undefined, closed_at: closed ? fmt(closed) : undefined }, who, ask, goal === 'REQUESTED' || goal === 'WITHDRAWN' ? who : ex && goal === 'COMPLETED' ? 'SYSTEM' : actor, closed || (steps >= 4 ? check : steps >= 3 ? back : steps >= 2 ? ok : ask));
    add('delivery_claim_pickup', { order_no: no, claim_no: 1, pickup_method: 'PICKUP', pickup_name: a.recipient_name, pickup_phone_enc: a.recipient_phone_enc, pickup_zipcode: a.zipcode, pickup_address1: a.address1, pickup_address2: a.address2, carrier_code: steps >= 3 ? 'CJ' : undefined, invoice_no: steps >= 3 ? `65${String(1000000000 + i * 6271)}` : undefined }, who, ask, steps >= 3 ? actor : who, steps >= 3 ? ok + 4 * HOUR : ask);
    const inspected = steps >= 4, restock = seller && reasonType !== 'WRONG_ITEM' ? 0 : 1;
    add('delivery_claim_item', { order_no: no, claim_no: 1, item_no: 1, brand_id: b, product_code: ex ? main.code : undefined, exchange_option_no: ex ? swap.no : undefined, quantity: 1, accepted_quantity: inspected ? 1 : undefined, restock_qty: inspected ? restock : undefined }, who, ask, inspected ? actor : who, inspected ? check : ask);
    let was;
    const step = (when, status, type, reason, id) => { add('delivery_claim_history', { order_no: no, claim_no: 1, history_no: (step.n = (step.n || 0) + 1), prev_status: was, status, actor_type: type, reason }, id, when); was = status; };
    step(ask, 'REQUESTED', 'CUSTOMER', undefined, who);
    if (goal === 'WITHDRAWN') step(closed, 'WITHDRAWN', 'CUSTOMER', '고객 철회', who);
    if (steps >= 2) step(ok, 'COLLECTING', 'BRAND', `${name} 승인, 회수 요청`, actor);
    if (steps >= 3) step(back, 'COLLECTED', 'BRAND', '브랜드 입고 확인', actor);
    if (goal === 'REJECTED') step(closed, 'REJECTED', 'BRAND', rejectText, actor);

    // 재고 이력은 어느 신청 때문인지 함께 남김
    const claimStock = (optNo, type, qty, reason, when) => { moveStock(main.code, optNo, type, qty, 'BRAND', actor, when, no, 1); const k = statements.length - 2; statements[k] = statements[k].replace('item_no, actor_type,', 'item_no, claim_no, actor_type, reason,').replace(`, 1, 'BRAND',`, `, 1, 1, 'BRAND', ${q(reason)},`); };
    if (ex && fee > 0) {
      add('payment', { order_no: no, payment_no: 2, tx_type: 'PAY', payment_type: 'CLAIM_FEE', claim_no: 1, pay_method: 'CARD', pg_provider: 'TOSS', pg_tx_id: `tx${no}f${hash(no + 'fee').slice(0, 6)}`, amount: fee, cancelled_amount: 0, status: 'COMPLETED', completed_at: fmt(ask + MIN) }, who, ask, who, ask + MIN);
      card(2, ask);
    }
    if (ex && steps >= 2) { left[`${main.code}/${swap.no}`]--; claimStock(swap.no, 'EXCHANGE', -1, '교환 승인 재고 확보', ok); }
    if (inspected && restock) claimStock(opt.no, 'CLAIM_RESTOCK', 1, `${name} 검수 후 재입고`, check);
    if (refunded) {
      add('payment', { order_no: no, payment_no: 2, tx_type: 'CANCEL', payment_type: 'ORDER', orig_payment_no: 1, claim_no: 1, pay_method: way, easy_pay_provider: easy, pg_provider: 'TOSS', pg_tx_id: `tcan${no}${hash(no + 'cancel').slice(0, 6)}`, amount: -refund, cancelled_amount: 0, status: 'COMPLETED', cancel_reason_type: 'RETURN', cancel_reason: text, refund_method: 'PG_CANCEL', completed_at: fmt(check) }, actor, check);
      add('payment_cancel_item', { order_no: no, payment_no: 2, item_no: 1, quantity: 1, cancel_amount: refund, point_refund_amount: 0, shipping_refund_amount: shipBack, shipping_deduct_amount: deduct, coupon_deduct_amount: 0 }, actor, check);
      step(check, 'COMPLETED', 'BRAND', `검수 완료, ${refund.toLocaleString('ko-KR')}원 환불`, actor);
    }
    if (ex && inspected) {
      step(check, 'RESHIPPING', 'BRAND', '검수 완료, 재배송 준비', actor);
      ship1(2, 1, check, shipped2 ? inv : 0, shipped2 ? out2 : 0, goal === 'COMPLETED' ? done2 : 0, [1]);
      if (goal === 'COMPLETED') step(done2, 'COMPLETED', 'SYSTEM', '재배송 배송 완료', 'SYSTEM');
    }
  });
}

// ---------- 검사 (기초 데이터와 합쳐 PK·FK·필수·코드 값) ----------
const merged = {};
for (const t of new Set([...Object.keys(base), ...Object.keys(out)])) merged[t] = [...(base[t] || []), ...(out[t] || [])];
const errs = check(ctx, merged);
if (errs.length) { console.error(`추가 데이터 오류 ${errs.length}개:\n  ` + errs.slice(0, 30).join('\n  ')); process.exit(1); }
const photos = JSON.parse(fs.readFileSync(path.join(ROOT, 'docs', 'demo-photos.json'), 'utf8')).product;
const noPhoto = products.filter((p) => !photos[p.code]);
if (noPhoto.length) { console.error('사진 표에 없는 상품: ' + noPhoto.map((p) => p.code).join(', ')); process.exit(1); }

// ---------- SQL ----------
let rows = 0;
const insertSql = (from) => insertOrder(ctx, Object.keys(from).filter((k) => from[k].length)).map((tn) => {
  const list = from[tn], t = ctx.tableMap[tn];
  const cols = t.fields.map((f) => f.name).filter((c) => list.some((r) => r[c] !== undefined));
  return `-- ${logicalOf(t.note) || tn} (${list.length}행)\nINSERT INTO ${tn} (${cols.join(', ')}) VALUES\n${list.map((r) => `  (${cols.map((c) => (r[c] === undefined ? 'DEFAULT' : q(r[c]))).join(', ')})`).join(',\n')};\n`;
}).join('\n');
const inserts = insertSql(out);
for (const list of Object.values(out)) rows += list.length;
const counterSql = (rowsOf) => `INSERT INTO order_no_counter (counter_date, last_no, created_by, updated_by) VALUES
${rowsOf.map(([d, n]) => `  (${q(d)}, ${n}, 'SYSTEM', 'SYSTEM')`).join(',\n')}
AS new ON DUPLICATE KEY UPDATE last_no = GREATEST(order_no_counter.last_no, new.last_no);`;
const codes = [...new Set([...products.map((p) => p.code), ...touchedBase])];
const inList = (a) => a.map(q).join(', ');
const sql = `-- 추가 예시 데이터 (상품 ${products.length}개, 브랜드 ${BRANDS.length}개, 회원 ${members.length}명, 주문 ${out.orders.length}건, 리뷰 ${out.product_review.length}개)
-- 자동 생성: tools/design-doc/seed-more.js. 직접 고치지 말고 npm run sql:more
-- schema.sql·seed.sql 다음에 한 번만 실행. 더하기만 하고 이미 있는 행은 지우지 않음. 두 번 실행하면 PK 중복으로 모두 되돌려짐. 테스트 DB에는 넣지 않음
SET NAMES utf8mb4;
START TRANSACTION;

${inserts}
-- 주문 번호 채번: 이미 있는 날짜는 더 큰 번호로
${counterSql(Object.entries({ ...Object.fromEntries(Object.entries(dayNo).map(([d, n]) => [d, 100 + n])), ...Object.fromEntries(Object.entries(claimDays).map(([d, n]) => [d, 500 + n])) }))}

-- 이미 있던 상품의 재고: 추가 입고 후 주문만큼 차감 (지금 재고에서 더하고 뺌)
${statements.join('\n')}

-- 집계 다시 계산 (이번에 건드린 상품·브랜드만, 수정일시는 그대로)
UPDATE product_stat s
  LEFT JOIN (SELECT product_code, COUNT(*) n FROM product_like GROUP BY product_code) l ON l.product_code = s.product_code
  LEFT JOIN (SELECT product_code, COUNT(*) n, SUM(rating) r, SUM(size_fit_type = 'SMALL') a, SUM(size_fit_type = 'TRUE_TO_SIZE') b, SUM(size_fit_type = 'LARGE') c FROM product_review WHERE status = 'ACTIVE' GROUP BY product_code) v ON v.product_code = s.product_code
SET s.like_count = COALESCE(l.n, 0), s.review_count = COALESCE(v.n, 0), s.rating_sum = COALESCE(v.r, 0), s.rating_avg = COALESCE(ROUND(v.r / v.n, 1), 0),
    s.size_small_count = COALESCE(v.a, 0), s.size_true_count = COALESCE(v.b, 0), s.size_large_count = COALESCE(v.c, 0), s.updated_at = s.updated_at
WHERE s.product_code IN (${inList(codes)});
UPDATE brand b SET b.like_count = (SELECT COUNT(*) FROM brand_like l WHERE l.brand_id = b.brand_id), b.updated_at = b.updated_at WHERE b.brand_id IN (${inList([...likedBrand])});

-- 판매 중지한 상품 (주문·리뷰 기록이 있어 행은 남김)
UPDATE product SET status = 'PAUSED', updated_by = 'A:admin01' WHERE product_code BETWEEN '1000831' AND '1000842' AND status = 'ACTIVE';

COMMIT;
`;
fs.writeFileSync(path.join(ROOT, 'docs', 'sql', 'seed-more.sql'), sql);
// 이미 추가 예시 데이터를 넣은 DB(개발·공개 서버)에 반품·교환만 더할 때
const added = Object.fromEntries(Object.entries(out).map(([k, v]) => [k, v.slice(before[k] || 0)]));
fs.writeFileSync(path.join(ROOT, 'docs', 'sql', 'changes', '2026-12-28_claims.sql'), `-- 반품·교환 예시 ${added.delivery_claim.length}건 (새 주문 ${added.orders.length}건과 함께). seed-more.sql을 먼저 넣은 DB에 한 번만 실행
-- 자동 생성: tools/design-doc/seed-more.js. 더하기만 하고, 두 번 실행하면 PK 중복으로 모두 되돌려짐. 새로 만드는 DB는 seed-more.sql에 이미 들어 있어 실행하지 않음
SET NAMES utf8mb4;
START TRANSACTION;

${insertSql(added)}
${counterSql(Object.entries(claimDays).map(([d, n]) => [d, 500 + n]))}

${statements.slice(beforeStatements).join('\n')}

COMMIT;
`);
// 이미 데이터가 있는 DB(개발·공개 서버)에 머문 시간 표를 더할 때. 표와 코드는 schema.sql·seed.sql에서 그대로 옮김
{
  const read = (f) => fs.readFileSync(path.join(ROOT, 'docs', 'sql', f), 'utf8').replace(/\r\n/g, '\n');
  const schema = read('schema.sql'), seed = read('seed.sql');
  const TABLES = ['visit_page_daily', 'visit_product_daily'];
  const create = TABLES.map((t) => schema.match(new RegExp(`CREATE TABLE ${t} \\([\\s\\S]*?\\n\\) ENGINE[^;]*;`))[0]).join('\n\n');
  const fk = schema.match(/ALTER TABLE visit_product_daily[\s\S]*?;/)[0];
  const codeSql = ['common_code_group', 'common_code'].map((t) => {
    const block = seed.match(new RegExp(`INSERT INTO ${t} \\([^)]*\\) VALUES\\n[\\s\\S]*?;\\n`))[0];
    const lines = block.split('\n').filter((l) => l.includes("('VISIT_PAGE_TYPE'")).map((l) => l.replace(/[,;]$/, ''));
    return `${block.split('\n')[0]}\n${lines.join(',\n')};`;
  }).join('\n');
  fs.writeFileSync(path.join(ROOT, 'docs', 'sql', 'changes', '2026-12-30_visit_stay.sql'), `-- 이미 데이터가 있는 DB에 일별 화면 체류·일별 상품 체류 표를 더하는 변경분. 한 번만 실행
-- 자동 생성: tools/design-doc/seed-more.js. 새로 만드는 DB는 schema.sql·seed.sql·seed-more.sql에 들어 있어 필요 없음
SET NAMES utf8mb4;
${create}

${fk}

${codeSql}

-- 예시 데이터 (추가 예시 데이터가 없는 DB에서는 없는 상품의 행을 건너뜀)
${insertSql(Object.fromEntries(TABLES.map((t) => [t, out[t]]))).replaceAll('INSERT INTO', 'INSERT IGNORE INTO')}`);
}
const status = by(out.order_item, 'status');
console.log(`seed-more.sql: 테이블 ${Object.keys(out).length}, ${rows}행 / 상품 ${products.length}, 회원 ${members.length}, 주문 ${out.orders.length}(상세 ${out.order_item.length}: ${Object.entries(status).map(([k, v]) => `${k} ${v.length}`).join(', ')}), 반품·교환 ${out.delivery_claim.length}, 리뷰 ${reviews.length}(상품 ${new Set(out.product_review.map((r) => r.product_code)).size}개), 기존 상품 ${touchedBase.size}개에도 추가`);
