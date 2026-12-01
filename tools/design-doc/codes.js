// 공통 코드(코드 사전): ERD 웹페이지(erd-page.js)와 DDL·기초 데이터 SQL(sql.js)이 함께 쓴다.
// 그룹 목록·이름은 docs/common-code.json, 코드 값은 컬럼 note의 값 목록(A/B/C)과 끝의 '공통 코드 {그룹}' 표시에서 읽는다.
// 코드 이름은 note 괄호 '(가/나/다)'에서, 없으면 json의 names. 어긋나면 오류 목록을 돌려준다.
const fs = require('fs');
const path = require('path');
const { ROOT, noteOf } = require('./lib');

const CODE_TAG = /\.?\s*공통 코드 ([A-Z0-9_]+)$/;
const CODE_LIST = /([A-Z0-9][A-Z0-9_]*(?:\/[A-Z0-9][A-Z0-9_]*)+)(?:\s*\(([^)]*)\))?/;

// note 속 첫 값 목록 'A/B/C (가/나/다)' → [{code, name}]
function parseCodeList(note) {
  const m = note.match(CODE_LIST);
  if (!m) return [];
  const codes = m[1].split('/');
  const parts = m[2] ? m[2].split(/\s*\/\s*/) : [];
  const labels = parts.length === codes.length ? parts.map((p) => p.replace(/:.*$/, '').trim()) : [];
  return codes.map((code, i) => ({ code, name: labels[i] || '' }));
}
const codeTagOf = (note) => (noteOf(note).match(CODE_TAG) || [])[1] || null;

// → { groups: [{code, name, external, codes:[{code,name}], cols:['table.col']}], errs: [] } (json이 없으면 null)
function buildCodes(S) {
  const f = path.join(ROOT, 'docs', 'common-code.json');
  if (!fs.existsSync(f)) return null;
  const def = JSON.parse(fs.readFileSync(f, 'utf8')).groups;
  const cols = {};
  S.tables.forEach((t) => t.fields.forEach((c) => {
    const g = codeTagOf(c.note);
    if (g) (cols[g] = cols[g] || []).push({ t: t.name, c: c.name, note: noteOf(c.note) });
  }));
  const errs = [];
  Object.keys(cols).forEach((g) => { if (!def.some((d) => d.code === g)) errs.push(`common-code.json에 없는 그룹: ${g}`); });
  const groups = def.map((d) => {
    const used = cols[d.code] || [];
    if (!used.length) errs.push(`어느 컬럼도 쓰지 않는 그룹: ${d.code}`);
    let codes = [];
    if (!d.external) {
      used.forEach((u) => parseCodeList(u.note).forEach((v) => {
        const o = codes.find((x) => x.code === v.code);
        if (!o) codes.push({ ...v });
        else if (!o.name && v.name) o.name = v.name;
      }));
      if (d.names) {
        const keys = Object.keys(d.names);
        const miss = codes.filter((c) => !keys.includes(c.code)).map((c) => c.code);
        const extra = keys.filter((k) => !codes.some((c) => c.code === k));
        if (miss.length || extra.length) errs.push(`${d.code}: names와 note 값 목록이 다름 (note에만 ${miss.join(',') || '-'} / names에만 ${extra.join(',') || '-'})`);
        codes = keys.map((k) => ({ code: k, name: d.names[k] }));
      }
      codes.forEach((c) => { if (!c.name) errs.push(`${d.code}.${c.code}: 코드 이름 없음 (note 괄호나 names에 추가)`); });
    }
    return { code: d.code, name: d.name, external: d.external || '', codes, cols: used.map((u) => `${u.t}.${u.c}`) };
  });
  return { groups, errs };
}

// 컬럼이 쓸 수 있는 코드 값: note에 자기 값 목록이 있으면 그것(테이블마다 좁힌 목록), 없으면 그룹 전체. 외부 표준이면 null
function allowedCodes(field, groupsByCode) {
  const g = codeTagOf(field.note);
  if (!g || !groupsByCode[g] || groupsByCode[g].external) return null;
  const own = parseCodeList(noteOf(field.note)).map((c) => c.code);
  return own.length ? own : groupsByCode[g].codes.map((c) => c.code);
}

module.exports = { CODE_TAG, parseCodeList, codeTagOf, buildCodes, allowedCodes };
