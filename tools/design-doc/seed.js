// 기초 데이터(docs/seed/*.json): ERD 웹페이지 [기초 데이터] 화면과 INSERT SQL(sql.js)이 함께 쓴다.
// - 파일마다 { "tables": { "테이블": [ {컬럼: 값}, ... ] } }. 빠진 컬럼은 기본값 또는 NULL
// - 수정일시를 비우면 등록일시와 행 안의 처리 시각(결제·배송·완료·사용일시 등) 중 가장 늦은 값. 등록일시도 비면 둘 다 입력 시각
// - 공통 코드 그룹·공통 코드 행은 코드 사전(codes.js)에서 만들어 넣는다(직접 쓰지 않음)
// - check()가 컬럼 이름·NOT NULL·PK 중복·FK 대상·코드 값·Y/N을 검사 (CHECK 식은 MySQL에 넣어 확인)
const fs = require('fs');
const path = require('path');
const { ROOT, noteOf } = require('./lib');
const { buildCodes, allowedCodes } = require('./codes');

const SEED_DIR = path.join(ROOT, 'docs', 'seed');
const SYS = ['created_by', 'updated_by', 'created_at', 'updated_at'];
// 행을 고친 시각이 되는 컬럼 (기한·예정 시각은 제외)
const CHANGE_AT = ['withdrawn_at', 'last_login_at', 'email_verified_at', 'holder_verified_at', 'last_used_at', 'used_at', 'marketing_agreed_at', 'paid_at', 'confirmed_at', 'closed_at', 'completed_at', 'failed_at', 'issued_at', 'invoiced_at', 'shipped_at', 'delivered_at', 'approved_at', 'collected_at', 'hidden_at', 'deleted_at', 'revoked_at', 'cancelled_at'];
function fillUpdatedAt(rows) {
  for (const r of rows) {
    if (r.updated_at !== undefined || !r.created_at) continue;
    r.updated_at = CHANGE_AT.map((k) => r[k]).filter((v) => typeof v === 'string' && v > r.created_at).sort().pop() || r.created_at;
  }
  return rows;
}

function loadSeed(ctx) {
  const seed = {};
  const files = fs.existsSync(SEED_DIR) ? fs.readdirSync(SEED_DIR).filter((f) => f.endsWith('.json')).sort() : [];
  const errs = [];
  for (const f of files) {
    let j;
    try { j = JSON.parse(fs.readFileSync(path.join(SEED_DIR, f), 'utf8')); } catch (e) { errs.push(`${f}: JSON 오류 ${e.message}`); continue; }
    for (const [t, rows] of Object.entries(j.tables || {})) {
      if (seed[t]) errs.push(`${f}: ${t}가 다른 파일에도 있음`);
      seed[t] = fillUpdatedAt(rows);
    }
  }
  // 공통 코드: 코드 사전 그대로 (외부 표준 그룹은 코드 행 없음)
  const codes = buildCodes(ctx.S);
  if (codes) {
    seed.common_code_group = codes.groups.map((g) => ({ group_code: g.code, group_name: g.name, description: g.cols.join(', ').slice(0, 200), is_active: 'Y', created_by: 'A:admin01', updated_by: 'A:admin01' }));
    seed.common_code = codes.groups.flatMap((g) => g.codes.map((c, i) => ({ group_code: g.code, code: c.code, code_name: c.name, sort_order: i + 1, is_active: 'Y', created_by: 'A:admin01', updated_by: 'A:admin01' })));
  }
  return { seed, files, errs };
}

function check(ctx, seed) {
  const { S, tableMap, compositePk } = ctx;
  const errs = [];
  const codes = buildCodes(S);
  const byCode = codes ? Object.fromEntries(codes.groups.map((g) => [g.code, g])) : {};
  const pkOf = (t) => { const c = compositePk(t); return c.length ? c : t.fields.filter((f) => f.pk).map((f) => f.name); };
  for (const [tn, rows] of Object.entries(seed)) {
    const t = tableMap[tn];
    if (!t) { errs.push(`없는 테이블: ${tn}`); continue; }
    const names = new Set(t.fields.map((f) => f.name));
    const pk = pkOf(t);
    const seen = new Set();
    rows.forEach((r, i) => {
      const at = `${tn}[${i + 1}]`;
      Object.keys(r).forEach((c) => { if (!names.has(c)) errs.push(`${at}: 없는 컬럼 ${c}`); });
      t.fields.forEach((f) => {
        const v = r[f.name];
        const required = (f.not_null || f.pk || pk.includes(f.name)) && !f.dbdefault;
        if (required && (v === undefined || v === null)) errs.push(`${at}: ${f.name} 필수`);
        if (v === undefined || v === null) return;
        const allowed = allowedCodes(f, byCode);
        if (allowed && !allowed.includes(v)) errs.push(`${at}: ${f.name} = '${v}'는 허용 값(${allowed.join('/')})이 아님`);
        if (/^char\(1\)$/.test(f.type.type_name) && /Y\/N/.test(noteOf(f.note)) && !['Y', 'N'].includes(v)) errs.push(`${at}: ${f.name}는 Y/N`);
        const len = (f.type.type_name.match(/^(?:var)?char\((\d+)\)$/) || [])[1];
        if (len && String(v).length > +len) errs.push(`${at}: ${f.name} 길이 ${String(v).length} > ${len}`);
      });
      const key = pk.map((c) => r[c]).join('|');
      if (seen.has(key)) errs.push(`${at}: PK 중복 (${pk.join(', ')}) = ${key}`);
      seen.add(key);
    });
  }
  // FK: 자식 컬럼이 모두 값이 있으면 부모 행이 있어야 함
  for (const r of ctx.refs) {
    const rows = seed[r.child] || [];
    const parents = seed[r.parent] || [];
    rows.forEach((row, i) => {
      const vals = r.ccols.map((c) => row[c]);
      if (vals.some((v) => v === undefined || v === null)) return;
      const ok = parents.some((p) => r.pcols.every((pc, k) => p[pc] === vals[k]));
      if (!ok) errs.push(`${r.child}[${i + 1}]: FK (${r.ccols.join(', ')}) = (${vals.join(', ')}) → ${r.parent}에 없음`);
    });
  }
  return errs;
}

// FK 순서대로 테이블 정렬(부모 먼저, 자기 참조 무시)
function insertOrder(ctx, tables) {
  const deps = {};
  tables.forEach((t) => (deps[t] = new Set()));
  ctx.refs.forEach((r) => { if (deps[r.child] && deps[r.parent] && r.child !== r.parent) deps[r.child].add(r.parent); });
  const out = [], done = new Set(), visiting = new Set();
  const visit = (t) => {
    if (done.has(t)) return;
    if (visiting.has(t)) throw new Error(`FK 순환: ${t}`);
    visiting.add(t);
    deps[t].forEach(visit);
    visiting.delete(t);
    done.add(t);
    out.push(t);
  };
  // dbml 순서를 기본으로
  ctx.S.tables.map((t) => t.name).filter((t) => deps[t]).forEach(visit);
  return out;
}

module.exports = { loadSeed, check, insertOrder, SYS };
