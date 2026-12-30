# H MALL 서버에 올리기 (AWS Lightsail)

내 PC가 꺼져 있어도 누구나 `https://주소`로 쇼핑몰을 볼 수 있게, 클라우드 서버 한 대에 서버 프로그램·DB·화면을 함께 올린다.

```
방문자 ──https──> Caddy (인증서 자동, 443)
                   ├─ /api/*  ──> 스프링 서버 (127.0.0.1:8080, 밖에서 직접 접속 불가)
                   │                └─ MySQL 8 (fashion_mall, 앱 전용 계정 fashion_app)
                   └─ 그 외    ──> 화면 파일 (React 빌드본 /srv/hmall/www)
```

| 파일 | 어디서 | 하는 일 |
|---|---|---|
| `server-setup.sh` | 서버, 처음 한 번 | Java 21·MySQL·Caddy 설치, DB와 비밀 값 파일, 서비스 등록 |
| `deploy.sh` | 내 PC(Git Bash), 올릴 때마다 | 빌드해서 올리고 서버를 다시 켬 (`--reset-db`면 DB도 기초 데이터로, `--web`이면 화면만) |
| `server-db-reset.sh` | 서버 (`deploy.sh`가 부름) | DB를 지우고 schema·seed로 다시 만듦, 운영자 임시 비밀번호 발급 |
| `backend/src/main/resources/application-prod.properties` | 서버 프로그램 | 공개 서버 설정 (프록시 뒤 IP·https, 업로드 폴더, 연습용 기능) |

비밀 값(DB 비밀번호·개인정보 암호키·AI 키)은 git에도 jar에도 넣지 않고 서버의 `/etc/hmall/secrets.properties`에만 둔다.
이 PC의 `application-local.properties`는 jar에서 빠진다(`pom.xml`의 maven-jar-plugin).

## 1. Lightsail 서버 만들기 (AWS 콘솔, 처음 한 번)

1. https://lightsail.aws.amazon.com 에 AWS 계정으로 로그인 (없으면 가입, 카드 등록 필요)
2. **인스턴스 생성**
   - 위치: **서울 (ap-northeast-2)**. 새로 가입한 계정이 한 리전(예: 시드니)만 된다고 나오면 그대로 만듦
     (서울을 쓰려면 고급 기능을 켜야 하는데, 켜면 무료 플랜으로 돌아올 수 없고 추가 크레딧도 못 받음)
   - 플랫폼 **Linux 운영 체제** → 블루프린트 **Ubuntu 24.04 LTS**
   - SSH 키: 기본 키를 그대로 두고, 만든 뒤 **연결** 탭에서 기본 키(.pem)를 내려받아 **저장소 밖**에 둠 (`docs/`는 공개되는 폴더라 절대 안 됨)
   - 요금제: **메모리 2GB (월 12달러, IPv4 포함)**. 1GB는 스프링 + MySQL이 함께 돌기에 모자람.
     새 계정은 가입 크레딧에서 먼저 빠짐(무료 플랜은 6개월 또는 크레딧 소진까지)
   - 이름: `hmall`
3. **고정 IP**: 네트워킹 → 고정 IP 생성 → `hmall`에 연결 (안 하면 서버를 껐다 켤 때 주소가 바뀜). 인스턴스에 연결된 고정 IP는 무료
4. **방화벽**: 인스턴스 → 네트워킹 → IPv4 방화벽에 **HTTPS (443)** 추가, 소스는 모든 IPv4(`0.0.0.0/0`) (기본은 SSH 22·HTTP 80만 열려 있음)

## 2. 사이트 주소 정하기

- 도메인이 없으면: 고정 IP `3.34.12.1` → **`3-34-12-1.sslip.io`** (무료, 가입 없음. 이 주소로 https 인증서도 자동 발급)
- 도메인을 샀으면: DNS에 A 레코드(`shop.example.com` → 고정 IP)를 먼저 넣고 그 주소를 씀. 나중에 바꿔도 2번·3번만 다시 하면 됨

## 3. 서버 준비 (처음 한 번)

내 PC의 Git Bash에서 (저장소 루트):

```bash
export SSH_KEY=~/Downloads/LightsailDefaultKey-ap-northeast-2.pem   # 내려받은 키 경로
chmod 600 "$SSH_KEY"
scp -i "$SSH_KEY" deploy/server-setup.sh ubuntu@3.34.12.1:
ssh -i "$SSH_KEY" ubuntu@3.34.12.1 'sudo bash server-setup.sh 3-34-12-1.sslip.io'
```

5분쯤 걸린다. 마지막에 `준비 끝`이 나오면 된다.

## 4. 올리기

```bash
bash deploy/deploy.sh ubuntu@3.34.12.1 --reset-db --chat-key   # 처음: DB를 기초 데이터로 + AI 도우미 키
bash deploy/deploy.sh ubuntu@3.34.12.1                         # 그다음부터: 코드만 (DB·올린 사진은 그대로)
```

- 추가 예시 데이터(상품 약 200개, `docs/sql/seed-more.sql`)는 `--reset-db`에 함께 들어간다. 이미 돌고 있는 서버에는 백업한 뒤 이 파일만 한 번 실행하면 된다(있는 데이터는 지우지 않음).
- `--reset-db`는 방문자가 가입·주문한 데이터까지 모두 지우고 기초 데이터로 되돌린다.
- 처음 `--reset-db` 때 **운영자 임시 비밀번호(TMP-…)가 한 번만 화면에 나온다.** 저장소에 공개된 `admin1234!`로는 들어갈 수 없게 바꾼 것
  (공개 서버에서 남이 먼저 로그인해 자기 휴대폰에 OTP를 등록하면 계정을 빼앗김). 바로 `https://주소/admin`에서 `admin01`로 로그인해
  OTP를 등록하고 새 비밀번호를 정한다. 다른 운영자 계정도 같은 방법으로(또는 admin01의 계정 화면에서 초기화).
- `--chat-key`는 이 PC의 `application-local.properties`에 있는 `anthropic.api-key`를 서버에 넣고 도우미를 실제 AI(Claude Haiku 5.5)로 켠다.
  공개 서버라 누구나 질문할 수 있으니 [Claude 콘솔](https://platform.claude.com)의 **Limits에서 월 사용 한도**를 꼭 걸어 둔다
  (쇼핑몰 안 제한: 방문자마다 10분 20번·하루 50번, 전체 하루 500번). 빼면 요금 없는 연습용 응답.
- 테스트는 올리기 전에 따로: `cd backend && ./mvnw test`

## 5. 확인할 것

- `https://주소` 메인 → 상품 → 장바구니 → 주문서(토스 결제위젯 **테스트 모드**: 실제 돈이 나가지 않음)
- 회원가입: 연습용 기능이 켜져 있어 인증번호가 화면에 보인다
- 브랜드 관리자 `https://주소/partner/login`: `an_admin` / `partner1234!`(인증번호는 화면에). 이 안내는 내 PC의 로그인 화면에만 보이고 공개 서버에는 없음
- **실습용 공용 계정** `practice`: 같은 아이디·비밀번호로 쇼핑몰 `/login`, 브랜드 관리자 `/partner`(눈컴퍼니 대표), 운영자 `/admin`(OTP 없음).
  비밀번호는 서버마다 새로 만들어지고 `--reset-db` 끝에 보인다. 다시 보기: `sudo grep practice /etc/hmall/secrets.properties`,
  바꾸기: 그 줄을 고치고 `sudo systemctl restart hmall`(로그인해 있던 사람도 끊김). OTP가 없으니 **아는 사람에게만** 알려 준다.
- 비회원 주문 조회: 20261128000001 / `guest1234!`

## 공개 서버의 연습용 기능 (켜 둠, 2026-12-28 결정)

포트폴리오라 방문자가 가입부터 주문·브랜드 관리자 센터까지 직접 해 보게 `fashionmall.demo.enabled=true`로 둔다. 실제 문자·메일 발송이 없어서:

- 인증번호·비밀번호 재설정 링크를 화면에 보여 준다. 그래서 **남의 아이디와 이메일을 알면 그 계정의 비밀번호를 바꿀 수 있다**(연습용 소셜 로그인도 같음).
  방문자 계정은 모두 연습용이고 결제도 테스트 모드라 피해는 없지만, 방문자가 **실제 개인정보를 넣지 않게** 해야 한다.
- 실제 서비스로 쓰려면 문자·메일 발송을 붙이고 `application-prod.properties`의 `fashionmall.demo.enabled=false`.

## 운영

```bash
ssh -i "$SSH_KEY" ubuntu@3.34.12.1
sudo journalctl -u hmall -f          # 서버 로그 (오류 번호로 찾기)
sudo systemctl restart hmall         # 다시 켜기
sudo nano /etc/hmall/secrets.properties   # 비밀 값 (고친 뒤 restart)
sudo mysql fashion_mall              # DB (root는 서버 안에서만)
```

- **백업**: Lightsail 인스턴스 → 스냅샷 → 자동 스냅샷 켜기(하루 1번, 7개 보관, 용량만큼 소액). DB와 올린 사진(`/var/lib/hmall/uploads`)이 함께 백업됨
- **보안 업데이트**: Ubuntu 자동 보안 업데이트가 기본으로 켜져 있음. 가끔 `sudo apt update && sudo apt upgrade -y`
- **배치**: 주문 자동 취소·자동 구매 확정·정산·등급 등은 서버가 켜져 있는 동안 스스로 돈다
- **요금 멈추기**: 인스턴스를 **삭제**해야 요금이 멈춘다(중지만 하면 계속 나감). 고정 IP도 연결이 끊긴 채 두면 요금이 붙으니 함께 삭제
