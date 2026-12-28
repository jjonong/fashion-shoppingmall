#!/usr/bin/env bash
# 서버의 쇼핑몰 DB(fashion_mall)를 schema.sql·seed.sql로 지우고 다시 만듦 (deploy.sh --reset-db가 부름).
#   sudo bash server-db-reset.sh /tmp/hmall-sql
# 방문자가 가입·주문한 데이터도 모두 사라지므로 처음 올릴 때나 예시 데이터로 되돌릴 때만.
# 운영자 계정 비밀번호는 저장소에 공개된 연습용(admin1234!) 대신 임시 비밀번호(TMP-…)로 바꾸고 화면에 한 번만 보여 줌:
# 공개 서버에서 남이 먼저 로그인해 OTP를 자기 휴대폰에 등록하면 계정을 빼앗기기 때문 (첫 로그인 때 OTP 등록 + 새 비밀번호)
set -euo pipefail

DIR="${1:?SQL 폴더를 넣어 주세요}"
[ "$(id -u)" -eq 0 ] || { echo "sudo로 실행해 주세요."; exit 1; }
[ -f "$DIR/schema.sql" ] && [ -f "$DIR/seed.sql" ] || { echo "$DIR에 schema.sql·seed.sql이 없습니다."; exit 1; }

systemctl stop hmall || true
mysql -e "DROP DATABASE IF EXISTS fashion_mall; CREATE DATABASE fashion_mall CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;"
mysql fashion_mall < "$DIR/schema.sql"
mysql fashion_mall < "$DIR/seed.sql"
if [ -f "$DIR/seed-more.sql" ]; then mysql fashion_mall < "$DIR/seed-more.sql"; fi   # 추가 예시 데이터 (상품 약 200개)
mysql -N -e "SELECT CONCAT('테이블 ', COUNT(*), '개') FROM information_schema.tables WHERE table_schema = 'fashion_mall'"

CHARS='ABCDEFGHJKMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789'
echo
echo "== 운영자 임시 비밀번호 (지금 한 번만 보임, 첫 로그인 때 OTP 등록 후 새 비밀번호를 정함)"
for id in $(mysql -N -e "SELECT admin_id FROM fashion_mall.admin_user WHERE status = 'ACTIVE' ORDER BY admin_id"); do
  raw="$(head -c 2048 /dev/urandom | LC_ALL=C tr -dc "$CHARS")"   # urandom을 끝없이 읽다 끊기면 pipefail에 걸려 멈춤
  pw="TMP-${raw:0:12}"
  hash="$(htpasswd -bnBC 12 "" "$pw" | tr -d ':\n')"
  mysql fashion_mall -e "UPDATE admin_user SET password_hash = '${hash}', otp_secret_enc = NULL WHERE admin_id = '${id}'"
  printf '  %-10s %s\n' "$id" "$pw"
done
echo
echo "== 실습용 공용 계정 (쇼핑몰·브랜드 관리자·운영자 공용, 아는 사람에게만): practice / $(sed -n 's/^fashionmall.practice.password=//p' /etc/hmall/secrets.properties)"
echo

mkdir -p /var/lib/hmall/uploads && chown -R hmall:hmall /var/lib/hmall
systemctl start hmall
echo "DB를 다시 만들고 서버를 켰습니다."
