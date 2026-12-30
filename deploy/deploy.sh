#!/usr/bin/env bash
# 내 PC(Git Bash)에서 서버로 쇼핑몰을 빌드해 올림. 저장소 루트에서:
#   bash deploy/deploy.sh ubuntu@고정IP --reset-db      처음 올릴 때 (DB를 기초 데이터로 만들고 운영자 임시 비밀번호를 보여 줌)
#   bash deploy/deploy.sh ubuntu@고정IP                 코드만 바꿨을 때 (DB·올린 사진은 그대로)
#   bash deploy/deploy.sh ubuntu@고정IP --web           화면(frontend/)만 바꿨을 때 (95MB 서버 프로그램을 올리지 않고 다시 켜지도 않음)
#   bash deploy/deploy.sh ubuntu@고정IP --chat-key      이 PC의 application-local.properties에 있는 AI 도우미 키를 서버에도 넣음
# SSH 키: Lightsail에서 받은 .pem 파일 경로를 SSH_KEY에 (예: export SSH_KEY=~/LightsailDefaultKey-ap-northeast-2.pem)
# 서버는 먼저 deploy/server-setup.sh로 준비되어 있어야 함 (deploy/README.md)
set -euo pipefail

HOST="${1:?서버를 넣어 주세요. 예) bash deploy/deploy.sh ubuntu@3.34.12.1 --reset-db}"
shift
RESET=0; CHAT=0; WEB=0
for a in "$@"; do
  case "$a" in
    --reset-db) RESET=1 ;;
    --chat-key) CHAT=1 ;;
    --web) WEB=1 ;;
    *) echo "모르는 옵션: $a"; exit 1 ;;
  esac
done
if [ "$WEB" -eq 1 ] && [ $((RESET + CHAT)) -gt 0 ]; then echo "--web은 다른 옵션과 함께 쓸 수 없습니다."; exit 1; fi

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SSH_OPTS=(-o StrictHostKeyChecking=accept-new)
[ -n "${SSH_KEY:-}" ] && SSH_OPTS+=(-i "$SSH_KEY")
remote() { ssh "${SSH_OPTS[@]}" "$HOST" "$@"; }
upload() { scp "${SSH_OPTS[@]}" "$@"; }

if [ "$WEB" -eq 0 ]; then
  echo "== 1. 서버 프로그램 빌드 (테스트는 따로: cd backend && ./mvnw test)"
  (cd "$ROOT/backend" && ./mvnw -q -DskipTests package)
  JAR="$(ls "$ROOT"/backend/target/fashion-mall-*.jar | head -1)"
fi

echo "== 2. 화면 빌드"
# 링크 공유 미리보기 이미지는 전체 주소여야 해서 사이트 주소를 넘김 (frontend/vite.config.js)
SITE="$(remote "sudo sed -n 's#^site.origin=##p' /etc/hmall/secrets.properties")"
(cd "$ROOT/frontend" && SITE_ORIGIN="$SITE" npm run build >/dev/null)

echo "== 3. 올리기"
[ "$WEB" -eq 1 ] || upload "$JAR" "$HOST:/tmp/fashion-mall.jar"
tar -C "$ROOT/frontend/dist" -czf - . | remote 'find /srv/hmall/www -mindepth 1 -delete && tar -C /srv/hmall/www -xzf -'
[ "$WEB" -eq 1 ] && { echo "올리기 끝: $SITE"; exit 0; }
remote 'sudo install -o hmall -g hmall -m 644 /tmp/fashion-mall.jar /opt/hmall/fashion-mall.jar && rm -f /tmp/fashion-mall.jar'

if [ "$CHAT" -eq 1 ]; then
  echo "== AI 도우미 키를 서버 비밀 값 파일에 (명령줄·로그에 남지 않게 표준 입력으로 보냄)"
  KEYLINE="$(grep -E '^anthropic\.api-key=.+' "$ROOT/backend/src/main/resources/application-local.properties" || true)"
  [ -n "$KEYLINE" ] || { echo "application-local.properties에 anthropic.api-key가 없습니다."; exit 1; }
  printf '%s\n' "$KEYLINE" | remote 'sudo bash -c '"'"'read -r line; f=/etc/hmall/secrets.properties; sed -i -e "/^#\?anthropic\.api-key=/d" -e "s/^fashionmall\.chat\.model=.*/fashionmall.chat.model=claude-haiku-5-5/" "$f"; printf "%s\n" "$line" >> "$f"'"'"''
fi

if [ "$RESET" -eq 1 ]; then
  echo "== 4. DB를 기초 데이터로 다시 만들기"
  remote 'rm -rf /tmp/hmall-sql && mkdir -p /tmp/hmall-sql'
  upload "$ROOT/docs/sql/schema.sql" "$ROOT/docs/sql/seed.sql" "$ROOT/docs/sql/seed-more.sql" "$ROOT/deploy/server-db-reset.sh" "$HOST:/tmp/hmall-sql/"
  remote 'sudo bash /tmp/hmall-sql/server-db-reset.sh /tmp/hmall-sql && rm -rf /tmp/hmall-sql'
else
  echo "== 4. 서버 다시 켜기"
  remote 'sudo systemctl restart hmall'
fi

echo "== 5. 켜질 때까지 기다림"
for i in $(seq 1 45); do
  if remote 'curl -sf -o /dev/null http://127.0.0.1:8080/api/me'; then
    echo "올리기 끝: $SITE"
    exit 0
  fi
  sleep 2
done
echo "90초 안에 켜지지 않았습니다. 서버에서 로그 확인: sudo journalctl -u hmall -n 100"
exit 1
