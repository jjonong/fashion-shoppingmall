#!/usr/bin/env bash
# H MALL 서버 처음 준비 (AWS Lightsail Ubuntu 24.04, 메모리 2GB 이상). 서버에서 한 번만 실행:
#   sudo bash server-setup.sh 사이트주소
#   예) sudo bash server-setup.sh 3-34-12-1.sslip.io      (도메인이 없으면 고정 IP의 점을 하이픈으로 바꾼 sslip.io 주소)
#       sudo bash server-setup.sh shop.example.com        (도메인을 샀으면 그 주소, DNS A 레코드를 고정 IP로 먼저 연결)
# 하는 일: 스왑 2GB · Java 21 · MySQL 8 · Caddy(https 인증서 자동) 설치, DB와 앱 전용 계정, 비밀 값 파일, 서비스 등록.
# 다시 실행해도 이미 만든 비밀 값·DB는 그대로 둠.
set -euo pipefail

SITE="${1:?사이트 주소를 넣어 주세요. 예) sudo bash server-setup.sh 3-34-12-1.sslip.io}"
[ "$(id -u)" -eq 0 ] || { echo "sudo로 실행해 주세요."; exit 1; }

echo "== 1. 스왑 2GB (메모리 2GB 서버에서 스프링 + MySQL이 함께 돌 때 여유)"
if ! swapon --show | grep -q /swapfile; then
  fallocate -l 2G /swapfile && chmod 600 /swapfile && mkswap /swapfile && swapon /swapfile
  grep -q /swapfile /etc/fstab || echo '/swapfile none swap sw 0 0' >> /etc/fstab
fi

echo "== 2. 프로그램 설치 (Java 21, MySQL 8, Caddy, 비밀번호 해시용 htpasswd)"
export DEBIAN_FRONTEND=noninteractive
apt-get update -y
apt-get install -y openjdk-21-jre-headless mysql-server apache2-utils debian-keyring debian-archive-keyring apt-transport-https curl gnupg
if ! command -v caddy >/dev/null; then
  curl -1sLf 'https://dl.cloudsmith.io/public/caddy/stable/gpg.key' | gpg --dearmor -o /usr/share/keyrings/caddy-stable-archive-keyring.gpg
  curl -1sLf 'https://dl.cloudsmith.io/public/caddy/stable/debian.deb.txt' > /etc/apt/sources.list.d/caddy-stable.list
  apt-get update -y && apt-get install -y caddy
fi
timedatectl set-timezone Asia/Seoul

echo "== 3. MySQL: 작은 서버에 맞게 메모리 줄이기"
cat > /etc/mysql/mysql.conf.d/hmall.cnf <<'EOF'
[mysqld]
innodb_buffer_pool_size = 256M
max_connections = 60
performance_schema = OFF
default-time-zone = '+09:00'
character-set-server = utf8mb4
collation-server = utf8mb4_0900_ai_ci
EOF
systemctl restart mysql

echo "== 4. 앱 계정·폴더"
id hmall >/dev/null 2>&1 || useradd --system --home /opt/hmall --shell /usr/sbin/nologin hmall
mkdir -p /opt/hmall /var/lib/hmall/uploads /srv/hmall/www /etc/hmall
chown -R hmall:hmall /opt/hmall /var/lib/hmall
chown -R "${SUDO_USER:-ubuntu}" /srv/hmall/www   # 배포 스크립트(ubuntu 계정)가 화면 파일을 바로 덮어씀

echo "== 5. 비밀 값 파일 /etc/hmall/secrets.properties (처음 한 번만 만듦, hmall 계정만 읽음)"
SECRETS=/etc/hmall/secrets.properties
if [ ! -f "$SECRETS" ]; then
  DBPW="$(openssl rand -base64 24 | tr -d '/+=' | cut -c1-24)"
  cat > "$SECRETS" <<EOF
# 이 서버에만 있는 비밀 값 (git에 올리지 않음). 바꾸면: sudo systemctl restart hmall
site.origin=https://${SITE}
spring.datasource.username=fashion_app
spring.datasource.password=${DBPW}
# 개인정보 암호키: 이 서버에서 새로 만듦. 바꾸면 그동안 암호화한 휴대폰·계좌를 못 읽으니 바꾸지 말 것
app.crypto.aes-key=$(openssl rand -base64 32)
app.crypto.hmac-key=$(openssl rand -base64 32)
# AI 쇼핑 도우미: demo(요금 없는 연습용 응답) / off / claude-haiku-5-5 (아래 키 필요, 질문마다 요금)
fashionmall.chat.model=demo
#anthropic.api-key=
EOF
  chown root:hmall "$SECRETS" && chmod 640 "$SECRETS"
  mysql <<EOF
CREATE DATABASE IF NOT EXISTS fashion_mall CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER IF NOT EXISTS 'fashion_app'@'localhost' IDENTIFIED BY '${DBPW}';
GRANT SELECT, INSERT, UPDATE, DELETE ON fashion_mall.* TO 'fashion_app'@'localhost';
FLUSH PRIVILEGES;
EOF
fi
sed -i "s#^site.origin=.*#site.origin=https://${SITE}#" "$SECRETS"
# 실습용 공용 계정(practice) 비밀번호: 서버마다 새로 만듦. 비우고 다시 켜면 그 계정으로는 못 들어옴
grep -q '^fashionmall.practice.password=' "$SECRETS" || echo "fashionmall.practice.password=hmall$(shuf -i 100000-999999 -n 1 --random-source=/dev/urandom)" >> "$SECRETS"

echo "== 6. 서비스 등록 (서버를 켜면 자동 시작, 죽으면 다시 시작)"
cat > /etc/systemd/system/hmall.service <<'EOF'
[Unit]
Description=H MALL API server
After=network.target mysql.service
Requires=mysql.service

[Service]
User=hmall
WorkingDirectory=/opt/hmall
ExecStart=/usr/bin/java -Xms256m -Xmx640m -XX:+UseSerialGC -Duser.timezone=Asia/Seoul -jar /opt/hmall/fashion-mall.jar --spring.profiles.active=prod
SuccessExitStatus=143
Restart=on-failure
RestartSec=5
NoNewPrivileges=true
ProtectSystem=full
PrivateTmp=true

[Install]
WantedBy=multi-user.target
EOF
systemctl daemon-reload
systemctl enable hmall >/dev/null

echo "== 7. Caddy: https 인증서 자동 발급, 화면 파일 + /api는 스프링으로"
cat > /etc/caddy/Caddyfile <<EOF
${SITE} {
	encode zstd gzip

	# API는 스프링 서버로 (사진 올리기 50MB까지)
	handle /api/* {
		request_body {
			max_size 60MB
		}
		reverse_proxy 127.0.0.1:8080
	}

	# 화면(React 빌드본): 없는 주소는 index.html로 (화면 주소는 React Router가 처리)
	handle {
		root * /srv/hmall/www
		@hashed path /assets/*
		header @hashed Cache-Control "public, max-age=31536000, immutable"
		@html path / /index.html
		header @html Cache-Control "no-cache"
		try_files {path} /index.html
		file_server
	}

	header {
		Strict-Transport-Security "max-age=31536000"
		X-Content-Type-Options nosniff
		Referrer-Policy strict-origin-when-cross-origin
		X-Frame-Options DENY
		-Server
	}
}
EOF
systemctl reload caddy || systemctl restart caddy

echo
echo "준비 끝. 이제 내 PC에서 deploy/deploy.sh로 프로그램과 DB를 올립니다 (deploy/README.md)."
echo "사이트 주소: https://${SITE}"
