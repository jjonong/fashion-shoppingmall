// DBML 문법 검증 (dbdiagram.io와 같은 파서). 사용: npm run check  또는  node check.js <in.dbml>
// 문법 외에: 모든 테이블 끝 네 컬럼이 created_by·updated_by·created_at·updated_at인지 (사용자 결정 2026-12-01, 예외 없음)
const fs = require('fs');
const path = require('path');
const { Parser } = require('@dbml/core');

const TAIL = ['created_by', 'updated_by', 'created_at', 'updated_at'];
const src = process.argv[2] || path.resolve(__dirname, '..', '..', 'docs', 'erd.dbml');
let s;
try {
  s = new Parser().parse(fs.readFileSync(src, 'utf8'), 'dbmlv2').schemas[0];
} catch (e) {
  console.error('ERROR');
  console.error(JSON.stringify(e.diags ? e.diags.map((d) => ({ msg: d.message, loc: d.location })) : String(e), null, 1));
  process.exit(1);
}
const bad = s.tables.filter((t) => t.fields.slice(-4).map((f) => f.name).join() !== TAIL.join()
  || t.fields.slice(-4, -1).some((f) => !f.not_null));
if (bad.length) {
  console.error(`ERROR 끝 네 컬럼은 ${TAIL.join('·')}(updated_at 말고 NOT NULL)여야 합니다: ${bad.map((t) => t.name).join(', ')}`);
  process.exit(1);
}
console.log(`OK tables=${s.tables.length} refs=${s.refs.length} groups=${s.tableGroups.length}`);
