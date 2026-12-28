// docs/sql/schema.sql + seed.sql을 로컬 MySQL의 테스트 DB(fashion_mall_test)에 넣어 실제로 검증한다.
// 접속은 mysql_config_editor 로그인 경로 'fm'(비밀번호는 암호화 파일에만, 사용자가 직접 등록):
//   & "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql_config_editor.exe" set --login-path=fm --host=localhost --user=root --password
// 사용: npm run sql:test   (테스트 DB를 지우고 다시 만듦. 다른 DB는 건드리지 않음)
//       npm run db:dev     (쇼핑몰 개발 DB fashion_mall을 같은 방식으로 다시 만듦: 실제 데이터가 쌓이기 전까지)
const fs = require('fs');
const path = require('path');
const { spawnSync } = require('child_process');
const { ROOT } = require('./lib');

const DB = process.argv[2] || 'fashion_mall_test';
if (!/^fashion_mall(_test)?$/.test(DB)) { console.error(`지울 수 있는 DB는 fashion_mall, fashion_mall_test뿐: ${DB}`); process.exit(1); }
const LOGIN = process.env.MYSQL_LOGIN_PATH || 'fm';
const MYSQL = process.env.MYSQL_BIN || ['C:/Program Files/MySQL/MySQL Server 8.0/bin/mysql.exe', '/usr/bin/mysql', '/usr/local/bin/mysql'].find((p) => fs.existsSync(p)) || 'mysql';

function run(args, input) {
  const r = spawnSync(MYSQL, [`--login-path=${LOGIN}`, '--default-character-set=utf8mb4', ...args], { input, encoding: 'utf8' });
  if (r.error) { console.error(`mysql 실행 실패: ${r.error.message}`); process.exit(1); }
  if (r.status !== 0) { console.error(r.stderr.trim()); process.exit(1); }
  return r.stdout;
}
const read = (f) => fs.readFileSync(path.join(ROOT, 'docs', 'sql', f), 'utf8');

run(['-e', `DROP DATABASE IF EXISTS ${DB}; CREATE DATABASE ${DB} DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;`]);
run([DB], read('schema.sql'));
run([DB], read('seed.sql'));
// 추가 예시 데이터(상품 약 200개)는 개발 DB에만: 테스트는 기초 데이터의 개수·금액에 맞춰져 있음
if (DB === 'fashion_mall') run([DB], read('seed-more.sql'));
const count = (sql) => run([DB, '-N', '-e', sql]).trim();
const t = count(`SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='${DB}'`);
const ck = count(`SELECT COUNT(*) FROM information_schema.table_constraints WHERE constraint_schema='${DB}' AND constraint_type='CHECK'`);
const fk = count(`SELECT COUNT(*) FROM information_schema.table_constraints WHERE constraint_schema='${DB}' AND constraint_type='FOREIGN KEY'`);
const sumSql = run([DB, '-N', '-e', `SET SESSION group_concat_max_len = 100000; SELECT GROUP_CONCAT(CONCAT('(SELECT COUNT(*) FROM ', table_name, ')') SEPARATOR ' + ') FROM information_schema.tables WHERE table_schema='${DB}'`]).trim();
const rows = count(`SELECT ${sumSql}`);
console.log(`MySQL ${count('SELECT VERSION()')} ${DB}: 테이블 ${t}, CHECK ${ck}, FK ${fk}, 행 ${rows} — schema.sql·seed.sql 오류 없음`);
