# 쇼핑몰 (app)

Spring Boot 4.2 + JSP(JSTL), Java 17 이상, Maven(래퍼 `mvnw` 포함, 따로 설치하지 않아도 됨).

## 실행

- 저장소 루트의 `쇼핑몰.bat` 더블클릭, 또는 `app` 폴더에서 `mvnw spring-boot:run`
- IntelliJ: `app` 폴더를 열고 `FashionMallApplication` 실행
- 브라우저에서 http://localhost:8080

## 지금 있는 화면

| 주소 | 화면 |
|---|---|
| `/` | 메인 (브랜드 슬라이드·신상품·BEST 품목 탭·브랜드) |
| `/products?category=OUTER&gender=WOMEN&color=BLACK&price=300000-&material=WOOL&sort=low` | 상품 목록 (카테고리는 하위 포함, 남녀공용은 양쪽, 색상·가격·소재 여러 개, 정렬 5가지) |
| `/products/1000123?photo=Y&similar=Y#review` | 상품 상세 (갤러리·옵션 재고·상세 본문·사이즈 정보·소재·세탁·고시·리뷰 거르기·판매자·배송) |

아직 만들지 않은 화면(장바구니·로그인 등)은 안내 + 화면 시안 링크(`ComingSoonController`).

## 데이터: DB 접근 방식을 정하기 전까지 기초 데이터

- 화면은 `docs/seed/*.json`(기초 데이터)를 읽는다. `pom.xml`이 빌드할 때 클래스패스 `seed/`로 넣는다.
- 영역마다 **저장소 인터페이스**(`ProductRepository` 등)와 **기초 데이터 구현**(`SeedProductRepository` 등)이 있다. MyBatis·JPA 중 하나로 정하면 같은 인터페이스의 DB 구현으로 바꾸고 `Seed*Repository`를 지운다. 서비스·컨트롤러·JSP는 그대로.
- 도메인 클래스(`*/domain/*.java`)는 `docs/erd.dbml`의 테이블을 그대로 옮긴 것(컬럼 = 필드, 논리명 = 주석, DB 기본값 = 필드 초기값).
- 기초 데이터의 이미지 주소는 가짜(cdn.example.com)라 `docs/demo-photos.json`(화면 시안과 같이 씀)의 Unsplash 사진으로 바꿔 보여 준다(`DemoPhotos`).

## 구조

```
com.fashionmall
├─ common      기초 데이터 저장소(seed), 예시 사진(photo), 화면 공용(web: Link·Row·준비 중 화면)
├─ main        메인
├─ product     상품: domain / repository / service / dto / web
├─ brand       입점사·브랜드·배송 정책
├─ member      회원(체형·등급)
├─ community   리뷰
├─ benefit     쿠폰
└─ order       주문 상세(리뷰의 구매 옵션)
src/main/webapp/WEB-INF/views   JSP (layout: 공통 머리말·꼬리말)
src/main/resources/static/css   style.css(화면 시안과 같은 파일) + app.css(쇼핑몰에서 더한 것)
```

## 테스트

`mvnw test`: 상품 목록 검색·상품 상세·리뷰 거르기(기초 데이터 기준 개수).
