# 쇼핑몰 서버 (backend)

서버: Spring Boot 4.2 + MyBatis, MySQL 8.0, Java 17 이상, Maven(래퍼 `mvnw` 포함, 따로 설치하지 않아도 됨). JSON API(`/api/...`)만 만든다.
화면: React (저장소의 `frontend` 폴더, Vite·React Router, JavaScript, Node 필요).

진행 순서: 기능마다 **백엔드(매퍼 SQL → 서비스 → 테스트) 먼저, 그다음 프론트(API 컨트롤러 → React 화면)**.

## 처음 한 번: DB 준비

1. 개발 DB·테스트 DB 만들기 (`docs/sql/schema.sql`·`seed.sql`을 넣음, 기존 DB는 지우고 다시 만듦)
   ```
   cd tools/design-doc
   npm run db:dev      # 개발 DB fashion_mall
   npm run sql:test    # 테스트 DB fashion_mall_test
   ```
   MySQL 접속은 `mysql_config_editor` 로그인 경로 `fm`(root).
2. 앱 전용 계정 만들기 (root로, 비밀번호는 아무 값)
   ```sql
   CREATE USER 'fashion_app'@'localhost' IDENTIFIED BY '비밀번호';
   GRANT SELECT, INSERT, UPDATE, DELETE ON fashion_mall.* TO 'fashion_app'@'localhost';
   GRANT SELECT, INSERT, UPDATE, DELETE ON fashion_mall_test.* TO 'fashion_app'@'localhost';
   ```
3. `src/main/resources/application-local.properties` 만들기 (**git에 올리지 않음**, `.gitignore`)
   ```
   spring.datasource.username=fashion_app
   spring.datasource.password=비밀번호
   # 개인정보 암호화 키 (Base64 32바이트, node -e "console.log(require('crypto').randomBytes(32).toString('base64'))")
   # 바꾸면 이미 저장한 휴대폰 번호 암호문·검색값을 읽을 수 없으니 PC마다 같은 값을 쓴다
   app.crypto.aes-key=...
   app.crypto.hmac-key=...
   ```

## 실행·테스트

- 저장소 루트의 `쇼핑몰.bat` 더블클릭: 서버(새 창, 8080)와 화면(5173)을 함께 띄우고 http://localhost:5173 을 엶
- 따로 띄우려면: `backend` 폴더에서 `mvnw spring-boot:run`(API 8080) + `frontend` 폴더에서 `npm install`(처음 한 번) → `npm run dev`(화면 5173, `/api`는 8080으로 넘김)
- `mvnw test`: 테스트 DB `fashion_mall_test`로 실행(`@ActiveProfiles("test")`, `src/test/resources/application-test.properties`)

## 지금 있는 기능 (백엔드)

| 기능 | 서비스 | 테스트 |
|---|---|---|
| 회원가입 (본인인증 결과·약관·정보·취향 → 회원·로그인 상태·상태 이력·등급 이력·약관 동의·알림 설정·선호 스타일·포인트를 한 트랜잭션에) | `MemberJoinService.join` | `MemberJoinServiceTest` |
| 아이디·이메일·닉네임 중복 확인, 가입 약관 목록 | `MemberJoinService.check*`·`joinTerms` | 같음 |
| 로그인 (5회 실패 30분 잠금, 로그인 기록, 휴면·정지 안내) | `MemberLoginService.login` | `MemberLoginServiceTest` |

## 구조

```
com.fashionmall.common       설정(AppConfig: bcrypt·시계), 개인정보 암호화(PersonalDataCrypto: AES-256-GCM·HMAC-SHA256)
com.fashionmall.{영역}            영역: member · brand · product · order · payment · delivery · benefit · community · common
├─ domain     테이블 = 클래스 (tools/design-doc에서 node domain.js <영역> <테이블>로 erd.dbml에서 생성)
├─ mapper     MyBatis 매퍼 인터페이스 (@Mapper)
├─ service    업무 규칙·트랜잭션
├─ dto        서비스 요청·결과 (record)
└─ web        API 컨트롤러 (@RestController, /api/..., JSON)
src/main/resources/mapper/{영역}/*.xml   매퍼 SQL (snake_case 컬럼 → camelCase 필드 자동)
../frontend/src/pages                    React 화면 (프론트 단계)
```
