# 쇼핑몰 (app)

Spring Boot 4.2 + MyBatis + JSP(JSTL), MySQL 8.0, Java 17 이상, Maven(래퍼 `mvnw` 포함, 따로 설치하지 않아도 됨).

진행 순서(강사 지시): 기능마다 **백엔드(매퍼 SQL → 서비스 → 테스트) 먼저, 그다음 프론트(컨트롤러 → JSP)**.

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
   ```

## 실행·테스트

- 저장소 루트의 `쇼핑몰.bat` 더블클릭, 또는 `app` 폴더에서 `mvnw spring-boot:run` → http://localhost:8080
- `mvnw test`: 테스트 DB `fashion_mall_test`로 실행(`@ActiveProfiles("test")`, `src/test/resources/application-test.properties`)

## 구조

```
com.fashionmall.{영역}            영역: member · brand · product · order · payment · delivery · benefit · community · common
├─ domain     테이블 = 클래스 (docs/erd.dbml에서 옮김: 컬럼 = 필드, 논리명 = 주석, DB 기본값 = 필드 초기값)
├─ mapper     MyBatis 매퍼 인터페이스 (@Mapper)
├─ service    업무 규칙·트랜잭션
└─ web        컨트롤러 (프론트 단계)
src/main/resources/mapper/{영역}/*.xml   매퍼 SQL (snake_case 컬럼 → camelCase 필드 자동)
src/main/webapp/WEB-INF/views            JSP (프론트 단계)
```
