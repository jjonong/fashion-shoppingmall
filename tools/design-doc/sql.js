// docs/erd.dbml → MySQL 8.0 DDL(docs/sql/schema.sql) + 기초 데이터 INSERT(docs/sql/seed.sql)
// - CHECK: 컬럼·테이블 note 속 'CHECK (...)' 식 + 코드 컬럼의 허용 값(공통 코드, 자기 note 목록) + Y/N 컬럼
// - FK: 테이블을 모두 만든 뒤 ALTER TABLE로 (순서 무관), note의 [delete: cascade]만 ON DELETE CASCADE
// - updated_at은 NOT NULL DEFAULT CURRENT_TIMESTAMP + ON UPDATE CURRENT_TIMESTAMP (ON UPDATE는 DBML로 표현 불가해서 여기서)
// 사용: npm run sql   → 검증 후 두 파일 생성. 실행: mysql -u <user> -p <db> < docs/sql/schema.sql, 그다음 seed.sql
const fs = require('fs');
const path = require('path');
const { ROOT, noteOf, logicalOf, load } = require('./lib');
const { buildCodes, allowedCodes, codeTagOf } = require('./codes');
const { loadSeed, check, insertOrder } = require('./seed');

const ctx = load(path.join(ROOT, 'docs', 'erd.dbml'));
const { S, refs, compositePk } = ctx;
const OUT = path.join(ROOT, 'docs', 'sql');

const codes = buildCodes(S);
if (codes && codes.errs.length) { console.error('공통 코드 오류:\n  ' + codes.errs.join('\n  ')); process.exit(1); }
const byCode = codes ? Object.fromEntries(codes.groups.map((g) => [g.code, g])) : {};

const sq = (s) => `'${String(s).replace(/\\/g, '\\\\').replace(/'/g, "''")}'`;
const short = (name, max = 64) => (name.length <= max ? name : name.slice(0, max - 7) + '_' + require('crypto').createHash('md5').update(name).digest('hex').slice(0, 6));

// note 속 CHECK (...) 식: 괄호 짝을 맞춰 뽑는다
function checksIn(note) {
  const out = [];
  let i = 0;
  while ((i = note.indexOf('CHECK (', i)) >= 0) {
    let d = 0, j = i + 6;
    for (; j < note.length; j++) { if (note[j] === '(') d++; else if (note[j] === ')') { d--; if (d === 0) break; } }
    out.push(note.slice(i + 6, j + 1));
    i = j;
  }
  return out;
}
const defaultSql = (d) => (!d ? '' : d.type === 'expression' ? d.value : d.type === 'string' ? sq(d.value) : d.type === 'boolean' ? (d.value ? 'TRUE' : 'FALSE') : String(d.value));

function tableDdl(t) {
  const lines = [];
  const cpk = compositePk(t);
  const pk = cpk.length ? cpk : t.fields.filter((f) => f.pk).map((f) => f.name);
  const checks = [];
  const usedNames = new Set();
  const ckName = (col, suffix) => {
    let n = short(`ck_${t.name}_${col}${suffix || ''}`);
    let k = 2;
    while (usedNames.has(n)) n = short(`ck_${t.name}_${col}${suffix || ''}_${k++}`);
    usedNames.add(n);
    return n;
  };
  t.fields.forEach((f) => {
    const nn = f.not_null || pk.includes(f.name) ? ' NOT NULL' : ' NULL';
    let def = f.dbdefault ? ` DEFAULT ${defaultSql(f.dbdefault)}` : '';
    if (f.name === 'updated_at') def = ' DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP';
    lines.push(`  ${f.name} ${f.type.type_name}${nn}${def} COMMENT ${sq(logicalOf(f.note) || f.name)}`);
    // 코드 컬럼: 허용 값 / Y·N 컬럼
    const allowed = allowedCodes(f, byCode);
    if (allowed) checks.push(`CONSTRAINT ${ckName(f.name, '_in')} CHECK (${f.name} IN (${allowed.map(sq).join(', ')}))`);
    else if (/^char\(1\)$/.test(f.type.type_name) && /(^|[^A-Z])Y\/N([^A-Z]|$)/.test(noteOf(f.note)) && !codeTagOf(f.note)) checks.push(`CONSTRAINT ${ckName(f.name, '_yn')} CHECK (${f.name} IN ('Y', 'N'))`);
    checksIn(noteOf(f.note)).forEach((c) => checks.push(`CONSTRAINT ${ckName(f.name)} CHECK ${c}`));
  });
  checksIn(noteOf(t.note)).forEach((c) => checks.push(`CONSTRAINT ${ckName('t')} CHECK ${c}`));
  lines.push(`  PRIMARY KEY (${pk.join(', ')})`);
  t.fields.filter((f) => f.unique).forEach((f) => lines.push(`  UNIQUE KEY ${short(`uk_${t.name}_${f.name}`)} (${f.name})`));
  (t.indexes || []).filter((i) => !i.pk).forEach((i) => {
    const cols = i.columns.map((c) => (c.type === 'expression' ? `(${c.value})` : c.value)).join(', ');
    const name = i.name || short(`ix_${t.name}_${i.columns.map((c) => c.value).join('_')}`);
    lines.push(`  ${i.unique ? 'UNIQUE KEY' : 'KEY'} ${name} (${cols})`);
  });
  checks.forEach((c) => lines.push(`  ${c}`));
  return `-- ${logicalOf(t.note) || t.name}\nCREATE TABLE ${t.name} (\n${lines.join(',\n')}\n) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT=${sq(logicalOf(t.note) || t.name)};\n`;
}

function fkDdl() {
  const used = {};
  return refs.map((r, i) => {
    const raw = S.refs[i];
    let n = short(`fk_${r.child}_${r.parent}`);
    used[n] = (used[n] || 0) + 1;
    if (used[n] > 1) n = short(`fk_${r.child}_${r.parent}_${used[n]}`);
    const del = raw.onDelete ? ` ON DELETE ${raw.onDelete.toUpperCase()}` : '';
    return `ALTER TABLE ${r.child} ADD CONSTRAINT ${n} FOREIGN KEY (${r.ccols.join(', ')}) REFERENCES ${r.parent} (${r.pcols.join(', ')})${del};`;
  }).join('\n');
}

const head = (title) => `-- ${title}
-- 자동 생성: tools/design-doc/sql.js (원본 docs/erd.dbml${title.includes('기초') ? ', docs/seed/*.json, docs/common-code.json' : ''}). 직접 고치지 말고 npm run sql
-- MySQL 8.0.16 이상 (CHECK 제약), utf8mb4 / utf8mb4_0900_ai_ci
SET NAMES utf8mb4;
`;

// ---------- schema.sql ----------
const names = S.tables.map((t) => t.name);
const schema = head('패션 브랜드 입점형 쇼핑몰 DDL') + `SET FOREIGN_KEY_CHECKS = 0;
${names.slice().reverse().map((n) => `DROP TABLE IF EXISTS ${n};`).join('\n')}
SET FOREIGN_KEY_CHECKS = 1;

${S.tables.map(tableDdl).join('\n')}
-- 외래 키
${fkDdl()}
`;

// ---------- seed.sql ----------
const { seed, errs: loadErrs } = loadSeed(ctx);
const errs = [...loadErrs, ...check(ctx, seed)];
if (errs.length) { console.error(`기초 데이터 오류 ${errs.length}개:\n  ` + errs.join('\n  ')); process.exit(1); }
const val = (v) => (v === null || v === undefined ? 'NULL' : typeof v === 'number' ? String(v) : typeof v === 'boolean' ? (v ? '1' : '0') : sq(v));
const order = insertOrder(ctx, Object.keys(seed));
let rowsTotal = 0;
const inserts = order.map((tn) => {
  const rows = seed[tn];
  if (!rows.length) return '';
  rowsTotal += rows.length;
  const t = ctx.tableMap[tn];
  const cols = t.fields.map((f) => f.name).filter((c) => rows.some((r) => r[c] !== undefined));
  return `-- ${logicalOf(t.note) || tn} (${rows.length}행)\nINSERT INTO ${tn} (${cols.join(', ')}) VALUES\n${rows.map((r) => `  (${cols.map((c) => (r[c] === undefined ? 'DEFAULT' : val(r[c]))).join(', ')})`).join(',\n')};\n`;
}).filter(Boolean).join('\n');
const seedSql = head('패션 브랜드 입점형 쇼핑몰 기초 데이터 (기준표 + 예시 데이터)') + `-- schema.sql 다음에 실행. FK 순서대로 넣음
START TRANSACTION;

${inserts}
COMMIT;
`;

fs.mkdirSync(OUT, { recursive: true });
fs.writeFileSync(path.join(OUT, 'schema.sql'), schema);
fs.writeFileSync(path.join(OUT, 'seed.sql'), seedSql);
const nCheck = (schema.match(/ CHECK \(/g) || []).length;
console.log(`schema.sql: 테이블 ${names.length}, FK ${refs.length}, CHECK ${nCheck} / seed.sql: 테이블 ${order.length}, ${rowsTotal}행`);
