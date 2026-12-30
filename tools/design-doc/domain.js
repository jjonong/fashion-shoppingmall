// docs/erd.dbml의 테이블을 쇼핑몰 도메인 클래스(backend/src/main/java/com/fashionmall/{영역}/domain/*.java)로 만든다.
// 테이블 = 클래스(PascalCase), 컬럼 = 필드(camelCase, 주석에 논리명), DB 기본값 = 필드 초기값.
// 사용: node domain.js <영역 패키지> <테이블> [테이블 ...]   예: node domain.js member member_login member_status_history
//       node domain.js --all   (이미 있는 도메인 클래스를 dbml 기준으로 모두 다시 만듦: 컬럼을 바꾼 뒤)
const fs = require('fs');
const path = require('path');
const { ROOT, load, logicalOf } = require('./lib');

const { tableMap } = load(path.join(ROOT, 'docs', 'erd.dbml'));
const JAVA = path.join(ROOT, 'backend', 'src', 'main', 'java', 'com', 'fashionmall');

const pascal = (s) => s.split('_').map((w) => w[0].toUpperCase() + w.slice(1)).join('');
const camel = (s) => { const p = pascal(s); return p[0].toLowerCase() + p.slice(1); };

function javaType(f) {
  const t = f.type.type_name.replace(/\(.*\)/, '').toLowerCase();
  if (['varchar', 'char', 'text', 'mediumtext'].includes(t)) return 'String';
  if (['int', 'smallint', 'tinyint'].includes(t)) return 'Integer';
  if (t === 'bigint') return 'Long';
  if (t === 'decimal') return 'BigDecimal';
  if (t === 'datetime') return 'LocalDateTime';
  if (t === 'date') return 'LocalDate';
  throw new Error(`모르는 타입 ${f.name} ${t}`);
}

function initial(f, type) {
  const d = f.dbdefault;
  if (!d || d.type === 'expression') return ''; // CURRENT_TIMESTAMP 같은 식은 DB가 채움
  const v = String(d.value);
  if (type === 'String') return ` = "${v}"`;
  if (type === 'Integer') return ` = ${v}`;
  if (type === 'Long') return ` = ${v}L`;
  if (type === 'BigDecimal') return ` = new BigDecimal("${v}")`;
  return '';
}

function build(pkg, table) {
  const t = tableMap[table];
  if (!t) throw new Error(`dbml에 없는 테이블: ${table}`);
  const cls = pascal(table);
  const fields = t.fields.map((f) => {
    const type = javaType(f);
    const init = initial(f, type);
    return { name: camel(f.name), type, init, logical: logicalOf(f.note) || f.name, isDefault: !!init };
  });
  const types = new Set(fields.map((f) => f.type));
  const imports = [
    types.has('BigDecimal') && 'java.math.BigDecimal',
    types.has('LocalDate') && 'java.time.LocalDate',
    types.has('LocalDateTime') && 'java.time.LocalDateTime',
  ].filter(Boolean);
  const out = [`package com.fashionmall.${pkg}.domain;`, ''];
  if (imports.length) out.push(...imports.map((i) => `import ${i};`), '');
  out.push(`/** [${logicalOf(t.note) || table}] ${table} 테이블 한 행 */`, `public class ${cls} {`, '');
  fields.forEach((f) => out.push(`\tprivate ${f.type} ${f.name}${f.init}; // ${f.logical}${f.isDefault ? ' (DB 기본값)' : ''}`));
  fields.forEach((f) => {
    const up = f.name[0].toUpperCase() + f.name.slice(1);
    out.push('', `\tpublic ${f.type} get${up}() {`, `\t\treturn ${f.name};`, '\t}');
    out.push('', `\tpublic void set${up}(${f.type} ${f.name}) {`, `\t\tthis.${f.name} = ${f.name};`, '\t}');
  });
  out.push('', '}', '');
  const dir = path.join(JAVA, pkg, 'domain');
  fs.mkdirSync(dir, { recursive: true });
  const file = path.join(dir, `${cls}.java`);
  fs.writeFileSync(file, out.join('\n'));
  return path.relative(ROOT, file);
}

const args = process.argv.slice(2);
if (args[0] === '--all') {
  for (const pkg of fs.readdirSync(JAVA)) {
    const dir = path.join(JAVA, pkg, 'domain');
    if (!fs.existsSync(dir)) continue;
    for (const f of fs.readdirSync(dir).filter((n) => n.endsWith('.java'))) {
      const table = f.replace(/\.java$/, '').replace(/[A-Z]/g, (c, i) => (i ? '_' : '') + c.toLowerCase());
      console.log(build(pkg, table));
    }
  }
} else if (args.length >= 2) {
  const [pkg, ...tables] = args;
  tables.forEach((t) => console.log(build(pkg, t)));
} else {
  console.error('사용: node domain.js <영역 패키지> <테이블> [테이블 ...]  또는  node domain.js --all');
  process.exit(1);
}
