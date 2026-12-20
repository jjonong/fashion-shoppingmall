# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## 프로젝트 상태

**패션 브랜드 입점형 쇼핑몰** 포트폴리오 프로젝트 (**W컨셉 벤치마킹**: 디자이너 브랜드 입점형 편집숍, PC 웹 1920 폭 레퍼런스). 경위: 에이블리(앱 중심, PC 웹 없음) → 무신사(흔하고 PC가 헤더까지 1440px에서 잘림) → 2026-11-23 W컨셉으로 확정(사용자 결정, 1920 화면을 꽉 채우는 레이아웃). 2026-11-20에 인테리어몰 설계를 접고 **처음부터 다시 설계** 중(사용자 결정). DB 설계를 마치고 2026-12-03 **구현 시작**: **Spring Boot + React** (학원 과정 스택, 처음엔 JSP로 알고 시작했다가 2026-12-18 사용자 정정: 강사가 JSP를 싫어하고 프론트는 React), 2026-12-14 강사 지시로 **백엔드 먼저 → 프론트**, DB 접근은 **MyBatis**(사용자 결정), 12-03에 기초 데이터로 먼저 만든 화면은 지우고 다시 시작(아래 **쇼핑몰 구현**). 설계 산출물은 `docs/`, 서버(API)는 `app/`, 화면(React)은 `frontend/`.

- 대상 DB: **MySQL 8.0** (8.0.16 이상: CHECK 제약이 실제로 검사됨, 8.0.13 이상: 함수 기반 인덱스). InnoDB, `utf8mb4` / `utf8mb4_0900_ai_ci`.
- 판매 방식: **브랜드 입점형 (W컨셉식)** (사용자 확정). 상품은 브랜드에 속한다. 지금 단계의 판매자 범위는 **브랜드 기본만**(브랜드 정보·브랜드 관리자 계정·입점 상태·브랜드 찜). 브랜드 유형(입점 디자이너 브랜드·자체 브랜드 등)은 브랜드 묶음에서 정한다. 입점사·브랜드 관리자·정산은 브랜드 영역(2026-12-02).
- 품목: **의류 + 신발 + 가방·잡화** (사용자 확정). 뷰티는 제외(W컨셉에는 있지만 범위 밖, 회원 뷰티 정보도 두지 않음). 품목군마다 사이즈 체계·실측 항목·상품정보제공고시 유형이 다르다.
- **진행 방식** (사용자 요청: "너무 광범위하지 않게, 상세하게"): 회원 → 브랜드 기본 → 상품 순서로, **묶음(TableGroup) 단위로 컬럼까지 확정**하며 하나씩 추가한다. 사용자가 확인하기 전에 다음 묶음 테이블을 미리 넣지 않는다. 주문은 장바구니·주문 기본까지(2026-11-25). 결제·배송·혜택은 나중에 **각각 별도 영역**으로 만들고(주문 영역의 하위 묶음 아님, 사용자 결정), 커뮤니티는 2026-11-30 리뷰부터 시작(Q&A·신고는 나중).
- 구현 단계 진행 방식 (사용자 제안 2026-12-02): 구현하다 부족한 테이블·컬럼이 보이면 그때그때 추가한다. 변경은 여전히 `erd.dbml`에서 하고(컬럼을 제안하고 사용자 확인 후) SQL·기초 데이터·ERD를 다시 만든다. 실제 데이터가 쌓이기 전까지는 테스트 DB를 `schema.sql`·`seed.sql`로 다시 만들고, 지울 수 없는 데이터가 생기면 그때부터 변경분 ALTER(마이그레이션)를 따로 남긴다.
- 작업 방식: 사용자는 **설계를 먼저 확정한 뒤 파일(DDL SQL 등)을 만들기**를 원한다. DDL·기초 데이터 SQL은 2026-12-01 사용자 요청으로 `docs/sql/`에 **dbml에서 자동 생성**(`npm run sql`, 손으로 고치지 않음). 그 밖의 SQL 파일은 요청 없이 만들지 않는다.

### 로드맵 (목록만, 컬럼은 묶음마다 확정)
| 순서 | 묶음 | 후보 테이블 | 상태 |
|---|---|---|---|
| 1 | 회원 · 회원 기본 `member_basic` | `member_account`, `member_login`, `member_social_account`, `member_body`, `member_address`, `member_refund_account`, `member_withdrawal` | 반영 |
| 1-2 | 회원 · 회원 등급 `member_grading` | `member_grade`, `member_grade_benefit`, `member_grade_history` (+ `member_account.grade_code`) | 확정 (2026-11-23 시험 반영 → 2026-12-02 사용자 확정) |
| 2 | 회원 · 약관·동의 `member_terms` | `terms`, `member_terms_agreement`, `member_notification_setting` (+ 주문 기본 `order_terms_agreement`) | 반영 (2026-11-30) |
| 3 | 회원 · 보안·상태 `member_security` | `member_status_history`, `member_login_history`, `member_session`, `member_token`, `member_password_history` (운영자 계정·접속 기록은 운영 영역으로 이동) | 반영 (2026-11-30) |
| 4 | 회원 · 취향 → 회원 기본에 합침 | `member_style`, `style` | 반영 (2026-11-30, 사용자 결정: 묶음을 따로 두지 않고 회원 기본에) |
| 5 | 입점사 `brand_seller` + 브랜드 기본 `brand_basic` + 브랜드 관리자 `brand_account` + 배송 정책 `brand_shipping` | `seller`, `seller_status_history` / `brand`, `brand_status_history`, `brand_like` / `brand_user`, `brand_user_login`, `brand_user_brand`, `brand_user_access_log` / `brand_shipping_policy`, `shipping_extra_zipcode` / 정산 `brand_settle`: `settlement`, `settlement_item`, `seller_commission`, `seller_settle_account` (+ `order_item.commission_rate`)(수수료율·정산 계좌·정산·정산 상세) | 반영 (브랜드 기본 보강·입점사·브랜드 관리자·정산 2026-12-02, A안 입점사 → 브랜드 여러 개) |
| 6-1 | 상품 · 기준 데이터 `product_master` | `product_category`, `product_std_color`, `product_std_material`, `product_std_care` | 반영 (표준 세탁 기호 2026-12-01) |
| 6-2 | 상품 · 상품 기본 `product_basic` | `product`, `product_color`, `product_size`, `product_option`, `product_image`, `product_material`, `product_care`, `product_detail`, `product_inspect_history` | 반영 (세탁 방법 2026-12-01, 상품 검수 2026-12-02) |
| 6-3 | 상품 · 실측 `product_measure` | `product_measure_item`, `product_category_measure_item`, `product_size_measure` (`product_size`는 상품 기본으로 옮김, 옵션 사이즈는 `size_no`) | 반영 |
| 6-4 | 상품 · 정보 고시 `product_notice` | `product_notice` (상품 1:1, 공통 항목 컬럼 + 유형별 항목 NULL 가능 컬럼 + CHECK) | 반영 |
| 6-5 | 상품 · 재고 `product_stock` | `product_option_stock`, `product_stock_history` (+ 반품·교환 신청 상세 `restock_qty`) / 나중에: 가격 이력 | 재고 이력 반영 (2026-11-30) |
| 6-6 | 상품 · 고객 연결 `product_customer` | `product_like`, `product_restock_alert` | 반영 (재입고 알림 2026-12-02) |
| 6-7 | 상품 · 검색 `product_search` | `search_log`, `search_related_keyword` | 반영 (2026-12-03, 화면 시안 점검 중 추가) |
| 7-1 | 주문 · 장바구니 `order_cart` | `cart_item` | 반영 |
| 7-2 | 주문 · 주문 기본 `order_basic` | `orders`, `order_delivery`, `order_delivery_history`, `order_brand`, `order_item`, `order_item_history`, `order_no_counter` | 반영 (상태 이력은 2026-11-27 배송 설계 때, 주문 번호 채번·주문서 키는 2026-11-30 동시 주문 대응으로 추가) |
| 7-3 | 주문 · 취소 신청 `order_cancel` | `order_cancel_request`, `order_cancel_request_item`, `order_cancel_request_history` (+ `payment_cancel.cancel_request_no`) | 반영 (2026-11-30, 처리 이력 2026-12-01) |
| - | 결제 · 배송 · 혜택 (각각 별도 영역) | 결제 수단·PG·현금영수증·카드 혜택 / 출고·송장 / 쿠폰·포인트 | 나중 (선물하기도 나중 묶음) |
| 8-1 | 결제 · 결제 기본 `payment_basic` | `payment`(결제 원장: 승인 +·취소 −), `payment_card`, `payment_vaccount`, `payment_cancel_item`, `payment_cash_receipt` / 나중에: 카드 혜택, 회원 결제 설정 | 확정 (2026-11-26 시험 반영 → 2026-12-02 사용자 확정, 결제 수단 1개·부분 취소 회차별 기록, 결제 취소 정보를 결제에 합침 2026-12-02) |
| 9-1 | 배송 · 출고 기본 `delivery_basic` | `delivery_shipment`, `delivery_shipment_item`, `delivery_tracking`, `delivery_carrier` | 반영 (2026-11-27) |
| 9-2 | 배송 · 반품·교환 `delivery_claim` | `delivery_claim`, `delivery_claim_pickup`, `delivery_claim_item`, `delivery_claim_history` (+ 결제·결제 취소·출고의 `claim_no`, 결제 취소 배송비 환불, 브랜드 반품·교환 배송비) | 반영 (2026-11-27) |
| 10-1 | 커뮤니티 · 리뷰 `community_review` | `product_review`, `product_review_image`, `product_review_reply`, `product_review_helpful` (+ 상품 기본 `product_stat`) | 반영 (2026-11-30) |
| 11-1 | 혜택 · 쿠폰 `benefit_coupon` | `coupon`, `coupon_target`, `member_coupon`, `order_coupon`, `order_item_coupon` | 반영 (2026-11-30) |
| 11-2 | 혜택 · 포인트 `benefit_point` | `member_point`, `member_point_history` (+ `order_item.earn_point`) | 반영 (2026-11-30) |
| 12-1 | 공통 · 공통 코드 `common_code` | `common_code_group`, `common_code` | 반영 (2026-12-01) |

상품 상세페이지 항목 중 상품 영역 밖: 판매자 정보·배송비·교환/반품 기준은 브랜드, 청약철회·환불지연 배상 등 법정 문구는 플랫폼 공통, 리뷰·Q&A는 커뮤니티, 쿠폰·기획전(더블유위크)은 혜택, 카드 혜택가·무이자·장바구니·바로구매·선물하기는 주문·결제, 함께 본 상품·맞춤 추천·스타일링은 추천(나중). 별점·리뷰 수·찜 수는 상품 캐시 컬럼, 할인율·선택 상품 총액은 계산값.

회원 등급은 W컨셉 등급 체계를 벤치마킹해 먼저 만들었다(2026-11-23). 점수 원천(배송완료 금액·활동포인트)과 등급 쿠폰 지급은 주문·포인트·혜택 단계에서 연결한다.

## 설계 문서와 동기화

| 파일 | 역할 |
|---|---|
| `docs/erd.dbml` | **기준 원본(source of truth)**. 상단 주석에 테이블 개수, 하단에 `Ref`·`TableGroup`. https://dbdiagram.io/d 에 붙여넣어 확인 |
| `docs/erd/index.html` | ERD 웹페이지 (GitHub Pages: https://jjonong.github.io/fashion-shoppingmall/erd/). 상단 영역 메뉴(검색창 왼쪽 맨 앞 [화면 시안 ↗] 버튼 → 새 탭으로 `../mockup/index.html`(사용자 요청 2026-12-03: 페이지를 구현하면 `erd-page.js`의 `SITE_LINK` 이름·주소만 바꿔 쇼핑몰 바로가기로 대체, 편집 모드에서는 `edit-server.js`가 `/mockup/`의 html·css만 읽기 전용으로 제공) · [기초 데이터] 버튼 → 테이블별 행 표 `#seed&s=테이블`(영역 → 묶음 → 테이블, 카드는 테이블 명세와 같은 모양, 거르기, 넓은 화면 리모컨은 지금 영역의 테이블만 펼침(상단 고정 탭은 두지 않음, 사용자 결정 2026-12-01: 둘 중 리모컨만), 명세 카드의 "기초 데이터 N행" 링크, 모든 컬럼 표시: 값을 안 넣은 컬럼은 기본값을 흐리게·등록일시는 "입력 시각"·그 외 NULL) · [코드 사전] 버튼 → 공통 코드 사전 화면 `#codes`, GNB: 영역에 올리면 묶음별 열 + 테이블 전체가 보이는 메가 메뉴, 좁은 화면(760px 이하)만 오른쪽 끝 ☰ → 오른쪽 패널, 패널 맨 아래에 기초 데이터·코드 사전·화면 시안 링크, PC에서는 ☰ 없음(사용자 요청 2026-12-01)) + 묶음 화면 테이블 탭 줄 + 왼쪽 여백 고정 리모컨(테이블 바로가기·스크롤 위치 표시, 1840px 이상 화면). 콘텐츠 폭 1440px. 테이블 명세의 시스템 컬럼(created_by·updated_by·created_at·updated_at) 행은 연한 회색(#666/#999). 영역 전체 ERD + 세부 영역별 ERD + 테이블 클릭 시 전체 컬럼·인덱스·관계, 검색, 테이블 드래그 배치(localStorage `erd-layout-v1`). 직접 수정 불가, `npm run erd`로 생성. Pages 소스는 main 브랜치 `/docs` (`docs/.nojekyll`) |
| `docs/common-code.json` | 공통 코드 그룹 목록(그룹 코드·이름, 필요할 때 코드 이름). ERD 페이지 코드 사전이 컬럼 note 값과 합쳐 보여 줌 |
| `docs/seed/*.json` | **기초 데이터 원본** (사용자 요청 2026-12-01: 기준표 + 예시 데이터를 ERD 페이지에서 보고 SQL로도). 영역별 파일(`01_member` … `08_community`), `{ "tables": { 테이블: [행] } }`, 빠진 컬럼은 기본값/NULL(수정일시를 비우면 등록일시와 행 안의 처리 시각 중 가장 늦은 값). 공통 코드 행은 코드 사전에서 자동. 예시: 회원 20명(일반·소셜 연동·탈퇴·이용 정지, 등급 4종 + 코트 리뷰를 쓴 GREEN 회원 10명), 모든 행에 실제 등록자·수정자(회원·브랜드 관리자·운영자·GUEST·SYSTEM), 가상 입점사 4곳(정산 10·11월 5장·정산 상세 23줄, 브랜드 관리자 7명: 대표 관리자 4·담당자 2·퇴사 1, 접속 기록 12건, 브랜드 2개씩 2곳·간이 과세 수입사·자체 브랜드의 플랫폼 운영사, 하루트레이딩 거래 정지 → 재개 이력)·브랜드 6곳·브랜드 찜 16건, 상품 14개(모두 검수 승인, 1개는 반려 후 재요청, 재입고 알림 4건: 전량 회수 후 재입고 발송 2·품절 대기 2), 주문 15건(핵심 3건: 쿠폰·포인트 + 니트 부분 취소 / 가상계좌 + 반품 계좌 환불·현금영수증 / 비회원 간편결제 실패 후 성공, 나머지 12건은 상태·결제 수단별 일반 주문 + 코트 주문 10건), 리뷰 21개(사용자 요청 2026-12-03: 상품 상세 리뷰 거르기를 확인할 수 있게 코트 1000123에 10개 추가 → 11개, 포토 6·jiwoo01과 비슷한 체형 5·포토이면서 비슷한 체형 3·체형 비공개 1, 새 회원이 11월에 주문 → 배송 완료 → 구매 확정(고객 6·자동 4) → 리뷰, 11월 확정 8건은 눈컴퍼니 11월 정산에 포함). 2026-12-01 사용자 요청으로 늘림(처음 735행 → 1,602행, 표가 가로로 길어 행이 적으면 읽기 어려움, 입점사 묶음 후 1,644행, 결제 취소 정보 합침 후 1,642행, 브랜드 관리자 묶음 후 1,683행, 정산 묶음 후 1,722행, 상품 검수·재입고 알림 후 1,767행, 검색 후 1,839행: 방문자 14명 검색 46번 + 연관 검색어 22행, 코트 리뷰 후 2,215행). 금액·재고 이력(번호가 시간 순)·포인트 잔액·상품 집계(찜·리뷰·별점·사이즈 평가)·브랜드 찜 수·도움돼요 수(등록자는 누른 회원, 리뷰 뒤)·정산 합계가 서로 맞음(MySQL 대조 쿼리로 확인) |
| `docs/sql/schema.sql`, `docs/sql/seed.sql` | MySQL 8.0 DDL(테이블·PK·UK·함수 기반 UK·인덱스·CHECK·FK)과 기초 데이터 INSERT. 직접 수정 불가, `npm run sql`(또는 `npm run erd`)로 생성. CHECK는 note 속 `CHECK (...)` 식(SQL로 써야 함) + 코드 컬럼 허용 값 + Y/N, FK는 마지막에 ALTER TABLE, `updated_at`은 ON UPDATE CURRENT_TIMESTAMP. **로컬 MySQL 8.0.46에서 실행 확인 2026-12-03**(`npm run sql:test`: 테이블 97·CHECK 242·FK 140·2,215행 오류 없음, 위반 값·중복 완료 승인·참조 중 브랜드·입점사 삭제·사유 없는 운영자 상태 변경·같은 사업자등록번호·취소 사유 없는 취소 행·취소 정보가 든 승인 행·다른 입점사 브랜드를 담당 지정·사유 없는 다운로드 기록·같은 상품 두 번 정산·다른 입점사 브랜드 정산 줄·공식이 안 맞는 정산 금액·승인일시 없는 검수 승인·사유 없는 반려·검색어와 같은 연관 검색어·음수 검색 결과 수·규칙에 안 맞는 회원·브랜드 관리자 아이디·닉네임(길이·문자·deleted_ 접두사·대소문자만 다른 중복·마스킹 안 한 탈퇴)은 거부됨, 20자 아이디 탈퇴 마스킹은 통과, 저장된 연관 검색어 = 검색 기록에서 배치 규칙으로 다시 계산한 값). 접속은 사용자가 등록한 `mysql_config_editor` 로그인 경로 `fm`(root@localhost, 비밀번호는 암호화 파일에만), 테스트 DB `fashion_mall_test`만 사용 |
| `docs/DB_설계서.pdf` | 설계서 PDF (A4 세로, 아래 **설계서 PDF** 참고). 직접 수정 불가, `npm run pdf`로 생성 |
| `docs/mockup/` | 화면 시안 25개(정적 HTML + `style.css`, 사용자 요청 2026-12-02). **고객 17**: 메인·상품 목록·상품 상세(리뷰 거르기: 포토 리뷰·나와 비슷한 체형 버튼이 체크박스 `:checked`로 실제로 걸러지고 조건별 개수 표시, 비슷한 체형 = 로그인 회원 체형 기준 키·몸무게 ±3 + 체형 공개 리뷰만, 최신순)·장바구니·주문서·주문 완료·주문 상세·브랜드관·로그인(비회원 주문 조회)·회원가입(본인인증 → 약관 → 정보(아이디·이메일·닉네임 중복 확인) → 취향 단계)·주문 내역·반품 신청·리뷰 쓰기·찜/재입고 알림/쿠폰/포인트·회원 정보(배송지·환불 계좌·체형·알림·소셜 연동·등급)·브랜드 목록·검색 결과. **브랜드 관리자 8**(`partner-*.html`, 왼쪽 메뉴 레이아웃, 로그인 계정 표시): 대시보드·상품 관리(검수 상태·옵션 재고·검수 이력, 상품마다 [수정])·상품 등록(고시 유형별 필수 칸 전환, 상세 설명 편집기: 편집(`contenteditable`로 글을 바로 고침)·HTML·미리보기 탭, 저장은 상품 상세의 상세 본문 HTML)·상품 수정(사용자 요청 2026-12-03, 등록과 같은 폼을 기초 데이터 1000123으로 채움: 상품 코드·브랜드 변경 불가, 검수 승인 상품은 저장하면 바로 반영, 판매 상태, 갤러리 이미지 컬러 지정, 옵션은 지우지 않고 판매 중지, 재고 조정 사유)·주문·출고(송장 입력, 고객 정보 열람 = 접속 기록)·반품·교환(승인·재입고 수량)·리뷰 관리·정산(월 탭, 정산 상세 줄, 수수료율 이력). 계정은 데이터가 있는 입점사로: 눈컴퍼니 an_admin, 주문은 모노웍스 ms_admin, 반품은 하루트레이딩 hb_admin. 기초 데이터 그대로, **DB로 만들 수 있는 것만** (사용자 요청 2026-12-03: 메인 슬라이드는 브랜드관 배너 이미지가 있는 브랜드, 등급 적립률·쿠폰·알림 문구도 데이터에서 계산. 배너·기획전·상품 임시 저장·카드 무이자·정산 계좌 변경 요청처럼 표가 없는 기능은 넣지 않음, 시안을 고칠 때도 같은 기준. 검색 결과의 연관 검색어는 2026-12-03 검색 묶음을 추가한 뒤 연관 검색어 표에서 읽음), PC 1920·모노톤, **자바스크립트 없이 HTML·CSS만**(라디오·체크박스 `:checked`, `details`, 앵커), **사진은 Unsplash 핫링크**(사진 표 `docs/demo-photos.json`은 쇼핑몰 app과 같이 씀, 작가 표기, 실제 브랜드 로고 보이는 사진 제외, 핀터레스트는 저작권 때문에 안 씀), 화면마다 쓰는 테이블 목록. **생성 스크립트 `tools/mockup/build.js`**(`node tools/mockup/build.js`, 기초 데이터가 바뀌면 다시 실행). GitHub Pages `/mockup/` |
| `docs/erd-layout.json` | (선택) 웹페이지 "배치 내보내기"로 받은 공유 배치. 두고 `npm run erd`하면 모든 사람에게 같은 배치 |
| `docs/erd.drawio` | draw.io 파일 (전체 + 영역별 페이지). 직접 수정 불가, `npm run drawio`로 생성. 한 방향(원본은 dbml) |
| `docs/archive_interior/` | 직전 인테리어 가구몰 설계 (MySQL, 92개 테이블, PDF·ERD 웹페이지·draw.io 포함). 참고용, 갱신하지 않음 |
| `docs/archive_fashion/` | 예전 패션몰 설계 (Oracle, 멀티 브랜드 편집숍). 참고용 |
| `docs/archive_oracle/` | 인테리어몰 Oracle 버전. 참고용 |

테이블/컬럼을 바꿀 때는 `erd.dbml`을 고치고, 상단 주석의 테이블 개수와 하단 `Ref`/`TableGroup`도 함께 맞춘 뒤 `npm run erd`, `npm run drawio`로 다시 만든다.

**설계서 PDF** `docs/DB_설계서.pdf` (사용자 요청 2026-12-02: 인테리어몰 내용을 지우고 새로 만듦): `npm run pdf`로 생성, 직접 수정 불가. 표지·목차·개요와 범위·전체 구조·공통 설계 원칙·개인정보와 법정 보관·영역별 장(설계 판단 표 + Mermaid 흐름도/상태도 + 세부 영역 ERD)·테이블 명세(시스템 컬럼 회색)·관계 목록·공통 코드 사전. 테이블·명세·ERD·코드 사전은 dbml에서 자동, **영역별 설계 판단 문장은 `build.js`의 `CH`, 흐름도는 `diagrams.js`에 직접 쓴 것이라 설계를 바꾸면 같이 고친다**. 디자인은 모노톤(모서리 0, 그림자 없음, 영역 포인트 색만). 요약본·발표자료(`summary.js`·`slides.js`·`slides.css`, 인테리어 내용)는 쓰지 않음: npm 스크립트에서 뺐고 파일 삭제는 사용자가 직접(2026-12-02 자동 삭제가 안전 검사에 막힘).

## 쇼핑몰 구현 (`app/` 서버 + `frontend/` 화면, 2026-12-03 시작 → 2026-12-14 백엔드부터 다시 → 2026-12-18 화면을 React로)

```
쇼핑몰.bat               # 저장소 루트에서 더블클릭 = 서버(새 창, mvnw spring-boot:run, 8080) + 화면(npm run dev, 5173) → http://localhost:5173
cd app
./mvnw spring-boot:run   # API 서버 (DevTools: 고친 클래스 자동 반영)
./mvnw test              # 테스트 (테스트 DB fashion_mall_test)
cd frontend
npm install              # 처음 한 번
npm run dev              # 화면 http://localhost:5173 (고친 화면 바로 반영, /api는 8080으로 프록시)
npm run build            # 빌드 확인 (dist/, 커밋하지 않음)
cd tools/design-doc
npm run db:dev           # 개발 DB fashion_mall을 schema.sql·seed.sql로 지우고 다시 만듦 (sql:test와 같은 스크립트)
```

- **진행 순서 (강사 지시, 2026-12-14)**: 기능마다 **백엔드 먼저**(매퍼 SQL → 서비스 → 테스트로 실제 DB 결과 확인), **그다음 프론트**(API 컨트롤러 → React 화면). 어느 기능부터 할지는 사용자가 정한다(묶음 진행과 같은 원칙).
- **경위**: 2026-12-03에 DB 접근 방식이 정해지기 전이라 기초 데이터 json을 읽는 저장소로 메인·상품 목록·상품 상세 화면을 먼저 만들었다(커밋 `7def949`). 2026-12-14 사용자 결정으로 그 화면·서비스·임시 저장소는 지우고(도메인 클래스만 남김) 백엔드부터 다시. 옛 코드는 git 기록에서 꺼내 볼 수 있다.
- **React 전환** (2026-12-18, 사용자: 강사가 JSP를 아주 싫어함, 들은 스택은 Spring Boot + React): JSP 화면(가입·로그인·메인·상품 목록·상세)을 지우고 같은 모양으로 React에 다시 만듦. 서비스·매퍼·서비스 테스트는 그대로, 컨트롤러만 JSON API로. 언어는 JavaScript(사용자 선택), 부가 도구는 기본(Vite + React Router + fetch, 상태 관리 라이브러리·axios·TypeScript 없음: 사용자가 배운 적 없음).
- 스택: Spring Boot 4.2.0, Java 17 이상(이 PC는 Corretto 27), Maven 래퍼(`mvnw`), **jar 패키징 + 내장 톰캣**(JSP를 뺀 뒤 war → jar), **MyBatis**(`mybatis-spring-boot-starter` 4.1.0, 매퍼 XML `resources/mapper/{영역}/*.xml`, `map-underscore-to-camel-case`), MySQL Connector/J, Jackson 3(`tools.jackson`, 응답 JSON). Lombok은 쓰지 않음(getter/setter를 그대로).
- **DB 접속**: 개발 DB `fashion_mall`, 테스트 DB `fashion_mall_test`(테스트는 `@ActiveProfiles("test")` + `src/test/resources/application-test.properties`). 둘 다 `schema.sql`·`seed.sql`로 만들어 기초 데이터 2,215행이 들어 있음. 앱은 root가 아닌 전용 계정 `fashion_app`@localhost(두 DB에 SELECT·INSERT·UPDATE·DELETE만, 2026-12-14 이 PC에 만듦), 계정·비밀번호는 **git에 올리지 않는** `app/src/main/resources/application-local.properties`(`spring.config.import`로 읽음). 다른 PC에서는 README대로 계정과 이 파일을 만든다.
- **도메인 클래스는 dbml에서 생성**: `tools/design-doc`에서 `node domain.js <영역 패키지> <테이블> ...`(dbml 컬럼을 바꾼 뒤에는 `node domain.js --all`로 있는 클래스 전부 다시). `com.fashionmall.{영역}.domain`, 테이블 = 클래스(PascalCase), 컬럼 = 필드(camelCase, 주석에 논리명), DB 기본값 = 필드 초기값, 정수 Integer·금액 Long·비율 BigDecimal·일시 LocalDateTime. 필요한 테이블만(지금 41개).
- **구현한 백엔드** (2026-12-14, 사용자가 회원부터 고름): 회원가입(`MemberJoinService.join`: 본인인증 결과 `VerifiedIdentity`(실제 본인인증 연동은 프론트 단계) → 만 14세·같은 CI·탈퇴 30일 재가입 제한 → 지금 시행 중인 가입 필수 약관 → 아이디·이메일·닉네임·비밀번호(8~20자, 영문·숫자·특수문자 2종 이상, 아이디 포함 불가: 앱 정책으로 정함) → 스타일 최대 3개, 한 트랜잭션에 회원·로그인 상태·상태 이력(ACTIVE/CUSTOMER)·등급 이력(GREEN/JOIN, 등록자 SYSTEM)·동의한 약관만 동의 행·알림 설정(마케팅 동의 시 채널 1개 이상, 야간 푸시는 앱 푸시 필요)·선호 스타일·포인트 0), 중복 확인 3종·가입 약관 목록, 로그인(`MemberLoginService.login`: 없는 아이디·탈퇴는 기록 없이 실패, 로그인 상태 행 FOR UPDATE, 5회 실패 시 30분 잠금하며 실패 횟수 0으로, 휴면·정지는 비밀번호가 맞을 때만 알려 줌, 실패도 기록·커밋하려고 예외 대신 결과). 가입 쿠폰·자동 로그인·소셜·비밀번호 재설정·휴면 해제는 아직. 서비스 입력 검사 실패는 `MemberJoinException(칸, 문장)`, 저장 때 PK·UNIQUE 충돌은 키 이름(`uk_member_email` 등)으로 칸을 정함(다시 조회하면 반복 읽기 스냅샷이 새 행을 못 봄).
- **구현한 백엔드 · 상품 목록·상세** (2026-12-18, 사용자가 마이페이지보다 먼저 고름): `ProductMapper`·`BrandMapper`·`ReviewMapper` + `ProductService`·`ReviewService`. **노출 조건은 SQL**: 목록 = 검수 승인 + 판매 중 + 판매 시작일시 지남 + 브랜드 운영 중, 상세 = 검수 승인 + 판매 중 또는 판매 종료(종료는 보여 주고 구매만 막음) + 판매 시작일시 지남. 목록 거르기도 SQL: 카테고리 하위 포함(`WITH RECURSIVE`), 성별(남녀공용은 양쪽), 색상·소재(EXISTS), 가격 범위(한 구간, 양 끝 포함, 주소 `price=최소-최대`, 한쪽만 가능·최소 > 최대면 바꿈, 슬라이더 양 끝 = 가격을 뺀 같은 조건의 최저~최고가 `priceBounds` SQL을 1만 원 단위로), 단독, 정렬 5종(신상품·인기(찜)·낮은/높은 가격·리뷰), 쪽 나누기(한 쪽 최대 100). 상세: 옵션 재고(옵션 판매 중이고 재고 > 0이어야 고름, 처음 고른 사이즈는 재고 있는 첫 사이즈)·사이즈 정보 표·소재·세탁·고시 유형별 항목·판매자·배송 정책·등급 적립률로 적립 예정 포인트. 리뷰는 게시 상태만, 포토·나와 비슷한 체형(키·몸무게 ±3, 체형 공개, `fashionmall.review.similar-range`)·조건별 개수를 SQL로. 쿠폰 표시는 혜택 기능 때. 예시 사진 `common.photo.DemoPhotos`(pom이 `docs/demo-photos.json`을 클래스패스로). MyBatis 주의: `<if test>`에서 한 글자 문자열은 `'Y'`가 아니라 `"Y"`(작은따옴표 한 글자는 문자라 비교가 숫자 변환으로 깨짐), 중첩 resultMap에는 `<id>`를 둬야 행이 합쳐지지 않음.
- **개인정보 암호화** `common.crypto.PersonalDataCrypto`: `_enc` = AES-256-GCM(무작위 IV + 암호문 Base64), `_hash` = HMAC-SHA256 16진수 64자, 휴대폰은 숫자만 저장. 키 `app.crypto.aes-key`·`hmac-key`(Base64 32바이트)는 `application-local.properties`(PC마다 같은 값을 써야 기존 암호문을 읽음), 테스트는 `application-test.properties`의 공개 테스트 키. 비밀번호는 `spring-security-crypto`의 BCrypt만(Spring Security 필터는 쓰지 않음). 현재 시각은 `Clock` 빈(Asia/Seoul).
- **MyBatis 설정**: `local-cache-scope=statement`(1차 캐시를 끔: 같은 트랜잭션에서 같은 조회가 앞 결과를 재사용해 그 사이 바뀐 값을 못 보던 문제를 테스트에서 발견), 별칭은 클래스 이름(`type-aliases-package=com.fashionmall`, 영역이 달라도 클래스 이름이 겹치지 않게). 테스트는 `@SpringBootTest @ActiveProfiles("test") @Transactional`로 테스트 DB에서 실행하고 롤백(기초 데이터 회원의 비밀번호 해시는 가짜라 로그인 테스트는 새로 가입한 회원으로). 지금 테스트 67개(서비스 40(회원 23·상품 11·리뷰 4) + API `MemberApiTest` 22·`ProductApiTest` 5: MockMvc로 JSON(`jsonPath`)·세션 확인).
- 패키지: 영역별 `domain / mapper(@Mapper 인터페이스, SQL은 resources/mapper/{영역}/*.xml) / service / dto(서비스 요청·결과 record) / web(`@RestController`, 주소 `/api/...`)`. 노출 조건(검수 승인·판매 상태·판매 시작일시)·검색 조건은 매퍼 SQL에 둔다.
- **API** (`/api/...`, JSON): `GET /api/me`(로그인 회원, 없으면 member null)·`POST /api/login`·`POST /api/logout`, 가입 `GET /api/join/identity`(통신사·생년월일 범위·보낸 연습용 인증번호)·`POST /api/join/identity/send`·`…/verify`·`GET /api/join/form`(본인인증 결과(휴대폰 가림)·약관·스타일, 본인인증 전이면 403)·`POST /api/join`(오류는 `ApiError(field, message, step)`: 400이면 그 단계를 열고, 409(같은 사람 가입 등)는 1단계부터)·`GET /api/join/check`, 메인 `GET /api/main`, 상품 `GET /api/products`(거르기는 주소 파라미터 그대로, `@InitBinder`로 받는 이름 제한, 틀린 값은 기본값)·`GET /api/products/{코드}?photo=Y&similar=Y`(없으면 404 `ApiError`). 화면 데이터는 `PageData(data, photoCredits)`(꼬리말 사진 작가). 세션 쿠키 `same-site=lax` + POST는 JSON만 받음(다른 사이트의 폼이 대신 보내지 못하게, CSRF 토큰은 아직 없음).
- **JSON으로 보내지 않는 값** (React 전환 때 발견: JSP는 안 그린 칸이 안 보였지만 JSON은 브라우저에서 다 보임): `common.web.JsonMixins`(Boot `@JacksonMixin`, 도메인 클래스는 dbml에서 다시 생성되어 직접 붙이지 않음)로 등록자·수정자(브랜드 관리자·운영자 아이디), 리뷰 작성 회원 아이디·주문 번호·숨김 칸을 뺌. 체형 비공개 리뷰는 `ReviewService`가 체형 값을 비움. 새 도메인 클래스를 응답에 담으면 믹스인 목록에 추가.
- **화면 (React, `frontend/`)**: Vite + React 19 + React Router 7, JavaScript. `src/api.js`(fetch 도우미, 실패면 서버 문장을 담은 오류), `AppContext.jsx`(로그인 회원 `/api/me`·꼬리말 작가·탭 제목), `components/`(Header·Footer·ProductCard), `pages/`(Main·ProductList·ProductDetail·Login·JoinIdentity·JoinForm·ComingSoon(아직 없는 메뉴 → 화면 시안 링크)·NotFound). CSS는 화면 시안 `style.css`를 `src/styles/`에 그대로 + `app.css`(추가분), 마크업·클래스 이름은 시안 그대로. JSP 때 라디오 `:checked`로 하던 선택 표시는 React 상태 + `on` 클래스. 사용자 글은 JSX가 알아서 이스케이프, 상품 상세 본문만 서버가 허용 태그로 거른 HTML을 `dangerouslySetInnerHTML`.
  - 가입(`/join` → `/join/form`): 연습용 본인인증(PASS 등은 계약이 필요해 본인확인기관 화면 순서대로 이름·생년월일(1900-01-01~오늘, 날짜 칸 min·max)·성별·통신사(SKT/KT/LG U+/알뜰폰 3종, 저장하지 않음)·휴대폰 3·4·4칸(숫자만, 칸이 차면 다음 칸) 입력 → 인증번호(문자 발송은 유료라 화면에 보여 줌, 세션 `joinSms`, 받은 사람 정보 5개가 그대로일 때만·3분·5번 틀리면 다시 받기) → 맞으면 세션 `joinIdentity`(CI는 SHA-256 `DEMO-…`, 만 14세·같은 CI·탈퇴 30일을 여기서 먼저 확인)) → 2~4단계 한 화면(약관·정보·취향, 한 번에 가입): 이메일 아이디 칸 @ 도메인 칸 + 고르기(@를 치면 도메인 칸으로), 비밀번호 규칙·일치를 입력하는 동안 표시(규칙은 `MemberRules.passwordProblem`과 같게)하고 틀리면 취향·가입 완료로 못 감, 필수 약관이 빠지면 다음 단계로 못 감, 단계 표시(지금 검정·끝남 회색 + ✓), 마케팅 동의 ↔ 수신 채널 연동(야간 푸시는 앱 푸시 필요), 취향 최대 3개(`MemberRules.MAX_STYLES`)·개수 표시, 아이디·닉네임 중복 확인, **이메일 인증번호**(2026-12-20: [인증번호 받기]가 형식·중복을 확인하고 연습용 인증번호를 화면에 보여 줌(메일 서버가 없어서), 세션 `joinEmailCode`·10분·5번 틀리면 다시 받기, 맞으면 세션 `joinEmail`(`VerifiedEmail`)에 두고 가입 요청 이메일이 그 주소(대소문자 무시)와 같아야 `MemberJoinService`가 가입시킴, 주소를 바꾸면 다시 인증, 다른 사람으로 다시 본인인증하면 이메일 인증도 처음부터), 가입하면 로그인 화면(환영 문장·아이디 채움). 체형 정보는 회원 체형 백엔드 뒤에.
  - 로그인: 세션 `loginMember`, 성공하면 세션 아이디 교체, 틀린 비밀번호·없는 아이디는 같은 문장, 잠금·휴면·정지 안내, `?redirect=`는 사이트 안 경로만, 로그아웃 POST. 자동 로그인·소셜·비회원 주문 조회·아이디 찾기·비밀번호 재설정은 아직(백엔드 먼저).
  - 메인 = 신상품 10개, 상품 목록 `/products?…`(주소가 바뀌면 같은 조건으로 API를 다시 부름, 색상·가격·소재는 골라서 [적용], 가격은 빠른 선택(~5만·5~10만·10~30만·30만~, 작은 글자 한 줄) + 양쪽 손잡이 슬라이더(1,000원 단위, 끝까지 끌면 제한 없음) + 최소·최대 입력 칸(숫자만, 쉼표 표시) `components/PriceFilter.jsx`: 사용자 요청 2026-12-18, 왼쪽 카테고리는 서버가 전체 트리 `CategoryNode`를 보내고 이름 = 이동·옆 ＋/− = 이동 없이 하위 펼침, 지금 카테고리의 상위는 처음부터 펼침: 사용자가 마우스오버 펼침 대신 고름 2026-12-18), 상품 상세 `/products/{코드}`(갤러리·컬러·사이즈·수량은 화면 안에서, 수량은 늘 보이는 − / ＋ 버튼과 입력 칸(브라우저 기본 화살표는 칸을 눌러야 보여서), 10개와 고른 옵션 재고 중 작은 수까지(직접 입력해도, 옵션을 바꾸면 새 재고에 맞춤, 끝에 닿으면 버튼 막힘), 가격 칸은 폭 고정이라 수량이 바뀌어도 선택 박스가 움직이지 않음(사용자 요청 2026-12-18). 선택 박스는 장바구니 때 W컨셉처럼 옵션을 고를 때마다 줄이 생기는 방식(여러 옵션·줄마다 수량·삭제)으로 바꿀 예정, 고른 컬러에서 품절인 사이즈는 줄 긋고 장바구니·바로 구매 막음, 리뷰 거르기는 주소 `?photo=Y&similar=Y`로 서버가 거르고 스크롤·고른 옵션 유지, 로그인 전이면 비슷한 체형 → 로그인, 체형이 없으면 → 회원 정보). 찜·도움돼요는 숫자만, 쿠폰은 혜택 기능 때, 장바구니·바로 구매·브랜드관은 준비 중 화면. 꼬리말에 Unsplash 작가 표기.
- **화면 확인**: Claude Code에서는 `tools/design-doc`의 puppeteer-core + 로컬 Chrome(헤드리스)으로 실행 중인 화면(5173)을 직접 눌러 보고 스크린샷을 찍는다(2026-12-18 React 전환 후 가입 → 로그인 → 목록 거르기 → 상세 → 로그아웃 확인, Chrome 확장은 연결 안 됨). 주의: 최신 Chrome은 `window.scrollTo`가 값을 돌려줘서 `useEffect(() => window.scrollTo(0, 0))`처럼 쓰면 화면 전체가 깨짐(중괄호로 감쌀 것).
- **반응형** (사용자 2026-12-19: "반응형 처리는 당연히 되어야지". 화면 시안은 PC 1920 고정 그대로, 쇼핑몰 화면만): `src/styles/responsive.css`가 `style.css`(시안과 같은 파일, 고치지 않음)를 덮어씀, viewport `width=device-width`. 1521px 이상은 시안과 똑같이 콘텐츠 1440, 그 아래는 콘텐츠가 화면 폭에 맞게(양옆 40px). 1280 이하: 상품 칸 수·여백 줄임. 1024 이하(태블릿): 헤더 두 줄(1줄 로고 + 검색·로그인·MY·장바구니, 2줄 메뉴는 옆으로 밀기, 회원가입·찜·닉네임은 숨김, 검색창은 [검색]을 누르면 헤더 아래로), 상품 목록 거르기는 [필터 N] 버튼으로 여는 전체 화면 패널(주소가 바뀌면 닫힘, 열린 동안 뒤 화면 스크롤 막음), 상품 3칸, 상세는 사진·정보 나란히(정보 칸 340). 768 이하(모바일): 상품 2칸, 상세는 사진 → 썸네일 한 줄 → 정보 위아래로, 사이즈 표는 옆으로 밀기(`.tb-scroll`), 입력 칸 글자 16px(폰이 확대하지 않게), 본인인증 휴대폰·이메일 칸은 두 줄로. 헤더 높이는 `--hd-h`(상세 탭 sticky 위치). 새 화면을 만들 때도 이 네 구간을 확인하고, 헤드리스 Chrome으로 1920·1280·1024·390 폭에서 가로 넘침(`scrollWidth`)이 없는지 본다.
- **브랜드 이름·로고** (사용자 2026-12-20, 원본 `image/logo/`): 쇼핑몰 서비스 이름은 **H MALL**(금색 #C39F5D + 검정 H 모노그램, 세리프 글자). 헤더 = 가로형 `logo02.svg` → `frontend/src/assets/logo.svg`(높이 34px, 1024 이하 26px), 꼬리말 = 헤더 가로형 로고를 회색 #CCCCCC 한 색으로(#DDDDDD·#999999·#A0A0A0을 거쳐 맞춤) 바꾼 `assets/logo-footer.svg`(30px, 사용자 요청 2026-12-20: 세로형 logo01은 안 씀), 파비콘 = `favicon.svg` → `frontend/public/favicon.svg` + 아이폰 홈 화면용 `apple-touch-icon.png`(180, 모서리는 기기가 깎으므로 사각형). 탭 제목 `○○ · H MALL`, 상세 "H MALL에서만 판매". 운영 회사 이름은 기초 데이터 플랫폼 운영사 그대로 (주)패션몰(서비스 이름과 회사 이름이 다름). 화면 시안·ERD 페이지는 아직 FASHION MALL 글자. **포인트 색** (사용자 2026-12-20: 로고 금색을 페이지 포인트로) `src/styles/point.css`(app.css 다음): 모노톤은 그대로 두고 `--point` #C39F5D(로고 금색: 선·막대·가격 슬라이더·밑줄·입력 칸 초점·별 ★ `.star`)와 `--point-ink` #9A7838(흰 바탕 글자: 할인율·단독 태그·지금 카테고리·가입 단계 번호, 로고 금색 글자는 대비 2.5:1이라 어둡게). 검정 버튼·고른 칸(검정 채움)은 그대로(금색 위 흰 글자는 대비가 낮음). 새 화면에서도 강조는 이 두 변수로.
- 화면 규칙: 사진은 `docs/demo-photos.json`(기초 데이터 이미지 주소가 가짜라 Unsplash로 대체, 작가 표기, 서버가 주소를 만들어 줌), 거르기·정렬·쪽은 주소 파라미터로 서버가 처리, 시안 CSS·마크업 그대로, 모노톤.
- 이 작업 환경(Claude Code)은 `NoDefaultCurrentDirectoryInExePath=1`이라 cmd에서 `mvnw.cmd`를 이름만으로 못 찾음 → 배치 파일은 `.mvnw.cmd`로 부름.

## 설계서 생성 도구 (`tools/design-doc/`)

```
cd tools/design-doc
npm install            # 최초 1회 (PUPPETEER_SKIP_DOWNLOAD=true 권장: 브라우저는 로컬 Chrome 사용)
npm run check          # docs/erd.dbml 문법 검증 (dbdiagram.io와 같은 파서) + 모든 테이블 끝 네 시스템 컬럼 검사 → OK tables= refs= groups=
npm run erd            # 검증 후 docs/erd/index.html (ERD 웹페이지) + docs/sql/ 재생성
npm run sql            # 검증 후 docs/sql/schema.sql (DDL) + seed.sql (기초 데이터 INSERT). 기초 데이터 PK·FK·NOT NULL·코드 값 검사
npm run sql:test       # sql 생성 후 로컬 MySQL 테스트 DB fashion_mall_test를 지우고 다시 만들어 두 파일을 실제로 실행 (로그인 경로 fm 필요)
npm run db:dev         # 같은 방식으로 쇼핑몰 개발 DB fashion_mall을 다시 만듦 (실제 데이터가 쌓이기 전까지)
npm run drawio         # 검증 후 docs/erd.drawio (draw.io 파일) 재생성
npm run pdf            # 검증 후 docs/DB_설계서.pdf (설계서) 재생성. node build.js <dbml> <pdf> <폴더>면 도식 미리보기 PNG
npm run all            # 설계서 PDF + ERD 웹페이지 + SQL + draw.io 모두
npm run edit           # 로컬 편집 모드 (http://localhost:3000, 저장소 루트 편집.bat 더블클릭과 같음)
```

**로컬 편집 모드** (`edit-server.js`, 사용자 요청 2026-11-24: 페이지에서 직접 설계 수정): 사용자는 프로젝트를 USB에 두고 집·학원 PC(둘 다 Node·git 있음)에서 쓴다. 편집 화면은 ERD 페이지와 같고 `--edit`로 만든 버전에만 버튼이 있다(공개 페이지에는 없음, `window.ERD_EDIT`). **빠른 입력 표**(사용자 요청: 지금은 논리명·키 설정에 집중, 나머지는 선택): 컬럼·테이블·묶음 추가는 한 줄에 컬럼 하나, 논리명·물리명만 필수이고 키(PK/FK/PK+FK/UK)는 고르기만 한다. 타입을 비우면 PK varchar(20), FK는 부모 PK 타입, 그 외 varchar(50). 물리명이 다른 테이블의 단일 PK와 같으면 FK로 자동 선택. Enter 다음 줄, Ctrl+Enter 저장. 저장 응답은 편집 화면만 바로 만들고 공개 페이지·draw.io는 뒤에서 만든다. 할 수 있는 것: 컬럼 추가·수정(이름 바꾸면 같은 테이블 인덱스·인덱스 이름·Ref도 같이)·삭제·**순서 바꾸기**(명세 표에서 손잡이 ⠿를 끌어 다른 컬럼 위/아래에 놓음, `created_by`~`updated_at` 시간·감사 컬럼은 맨 끝 고정), PK 변경(복합 PK 포함, 체크 순서대로), FK 추가(타입 일치·부모는 단일 PK/UNIQUE, N:1/1:1, ON DELETE, FK 인덱스 자동)·삭제, 인덱스 추가(`ix_`/`uk_`, 이름 자동)·삭제, 테이블 추가(단일/복합 PK + `created_by`·`updated_by`·`created_at`·`updated_at` 자동)·삭제, 묶음 추가(영역 접두사 필수, 첫 테이블과 함께, 설명은 `lib.js` `groupDesc`에 기록). 서버가 매 요청마다 `erd.dbml`을 새로 읽어 줄 단위로 고치고(주석·서식 보존), snake_case·`[논리명]`·예약어·중복을 검사하고, PK·참조 중인 컬럼/테이블 삭제, FK로 이어진 컬럼 타입 변경, 참조받는 PK 변경은 거부한다. 파서 검증에 실패하면 저장하지 않고, 저장하면 공개 페이지·draw.io·편집 화면을 다시 만든다. 커밋·푸시는 하지 않는다. 사용자가 편집 모드로 고친 뒤 검토를 요청하면 설계 규칙(같은 물리명은 같은 논리명, 상단 주석 영역별 개수, 섹션 주석, CLAUDE.md 확정 설계·로드맵 동기화)에 맞는지 확인하고 정리한다.

- **ERD 관계선은 직각, 겹침 없음** (사용자 요청 2026-12-02: "선이 겹치면 안돼"): Graphviz(좌→우만)가 테이블 위치를 정하고 `lib.ortho()`가 곡선을 가로·세로 선분으로 다시 그림. 세로 선분은 열 사이 통로에만, **선분마다 자기 레인**(통로 안 순서는 교차가 가장 적게 인접 교환), 한 컬럼에 선이 여러 개면 `erDot`이 그 행을 높이고(`PORT_GAP` 7pt × 선 수) 선마다 다른 높이로 붙임(상대편 높이 순), 복합 FK는 그 테이블의 다른 FK가 쓰지 않는 컬럼으로 연결, 회색 기준표가 다른 부모를 가진 자식만 가리키면 자식 오른쪽에 배치(모든 선이 조건을 만족할 때만), 참조만 하는 열은 상대편 높이 순으로 다시 쌓음, 자기 참조는 테이블 오른쪽 ㄷ자, 끝 모양은 가로로 직접 그림. 검사 `lib.orthoCheck`(겹침·교차·테이블 통과): 세부 영역 ERD 전체 겹침 0·테이블 통과 0·교차 4(상품 기본 2·고객 연결 1·리뷰 1, 행 순서상 피할 수 없는 교차). 웹페이지에서 테이블을 끌면 직각 선을 다시 계산(`erd.js` `redrawEdge`). draw.io는 자체 ER 직각 연결선.
- 파일 구성: `lib.js`(DBML 로드, Graphviz ERD, 공통), `erd-page.js`(ERD 웹페이지, 화면은 `web/erd.css`·`web/erd.js` 인라인), `edit-server.js`(로컬 편집 모드), `drawio.js`, `codes.js`(코드 사전: 페이지·SQL 공용), `seed.js`(기초 데이터 읽기·검사·INSERT 순서), `sql.js`(DDL·INSERT 생성), `build.js`(설계서 PDF, 화면 `style.css`)·`diagrams.js`(설계서 Mermaid 도식). Chrome 경로가 다르면 `CHROME_PATH`.
- 영역 목록·이름·색은 `lib.js`의 `AREAS` 한 곳에서 관리한다: `member_` 회원(2026-11-30 사용자 요청으로 고객 → 회원), `brand_` 브랜드, `product_` 상품, `order_` 주문, `payment_` 결제, `delivery_` 배송, `benefit_` 혜택, `community_` 커뮤니티(둘 다 2026-11-30 추가), `common_` 공통(공통 코드, 2026-12-01), `admin_` 운영. 감사 컬럼(`created_by` 등) → `admin_user` 선은 운영 영역 밖 ERD에서 그리지 않는다(`lib.isAdminAudit`). 영역 구분은 `TableGroup` 이름 접두사 기준. 세부 영역 설명은 `lib.js`의 `groupDesc`(묶음을 추가하면 같이 쓴다). 테이블이 아직 없는 영역은 ERD 웹페이지·draw.io에서 건너뛴다.
- Windows 환경에서 `python`은 스토어 스텁이라 실행되지 않는다. 스크립트는 `node`로.

## 설계 규칙 (DBML 전반에 일관되게 적용)

- **이름**: 테이블·컬럼·인덱스 모두 **소문자 snake_case**. 인덱스 이름 접두사 `uk_`(unique), `ux_`(함수 기반 unique), `ix_`(일반). PK 제약 이름은 MySQL에서 항상 `PRIMARY`.
- **논리명(한글 이름)**: 모든 테이블·컬럼의 note 맨 앞에 `[논리명]`을 둔다 (예: `note: '[회원 상태] ACTIVE/DORMANT/...'`). 생성 도구가 `lib.logicalOf`로 읽어 표시한다. 컬럼 논리명은 **같은 테이블 안에서 다른 컬럼과 헷갈리지 않게** 짓는다. 테이블이 주어(회원·운영자)를 알려 주므로 공통 속성은 `이름`·`이메일`·`상태`처럼 짧게 두고, 주어는 설명(note) 앞에 적는다(사용자 확정, 2026-11-23: 운영자 테이블 추가 때 `회원 이름` 식 규칙과 충돌해서 변경). **단, 이름 컬럼은 예외**로 모든 테이블에서 물리명 `{대상}_name`, 논리명 `{대상} 이름`으로 주어를 붙인다(사용자 확정, 2026-11-24: 카테고리·표준 색상·표준 소재가 모두 `[이름]`이라 구분이 안 됨. 예: `member_name` 회원 이름, `category_name` 카테고리 이름, `brand_name_ko` 브랜드 한글명). 상태·이메일·설명 같은 다른 공통 속성은 짧게 유지. **물리명이 같은 컬럼은 모든 테이블에서 논리명도 같게** 한다(사용자 확정: `member_id`는 어디서나 `회원 아이디`, `grade_code`는 `회원 등급 코드`). 테이블마다 다른 역할(예: 배송지 소유 회원)은 설명(note) 앞부분에 적는다. 이름만 같고 뜻이 다르면 물리명을 다르게 짓는다(예: 환불 계좌의 `holder_verified_at`). 표시는 논리명 우선, 물리명은 뒤에 작게.
- **예약어 회피**: `member`는 MySQL 8.0.17+ 예약어라 회원 테이블은 **`member_account`** (PK `member_id`). `order`도 예약어(주문은 나중에 `orders`). 새 이름을 만들 때 MySQL 예약어인지 확인한다.
- **PK: AUTO_INCREMENT(DBML `increment`)를 쓰지 않는다** (사용자 확정, 예외 없음). 바뀌지 않는 UNIQUE 값이 있으면 그것이 PK다. 회원은 **아이디 `member_id varchar(20)`**가 PK이고, 다른 테이블의 FK `member_id`도 `varchar(20)`. 자식 테이블은 **부모 키 + 번호(앱이 부모별 MAX+1로 부여) 또는 코드**의 복합 PK(예: `member_address` = (member_id, address_no), `member_social_account` = (member_id, provider)). 1:1 확장 테이블(`member_body` 등)은 부모 PK를 그대로 PK로, 매핑 테이블은 복합 PK. 새 테이블을 설계할 때도 이 규칙을 따른다.
- **타입**: 금액 `bigint`, 카운트 `int`, 작은 수 `smallint`/`tinyint`, 비율·평점 `decimal(p,s)`, 문자열 `varchar(n)`(글자 수), 본문 `text`(상세페이지·약관은 `mediumtext`), 시각 `datetime`(TIMESTAMP 2038년 제한·시간대 변환 회피).
- **상태값**: `varchar` + CHECK (허용 값은 컬럼 `note`에 `A/B/C` 형식, 대문자). **Y/N**은 `char(1)` + CHECK.
- **코드성 컬럼 이름 규칙** (사용자 확정, 비슷한 성격은 같은 표기):
  | 성격 | 물리명 | 논리명 | 값 |
  |---|---|---|---|
  | 생애주기 상태 | `status` | 상태 | 대문자 코드, 시작은 `ACTIVE`. 상태마다 시각 컬럼 짝(`SUSPENDED`↔`suspended_until`, `WITHDRAWN`↔`withdrawn_at`, `RETIRED`↔`retired_at`) |
  | 분류(정해진 보기 중 하나, 기준표 없음) | `○○_type` | ○○ 유형 | 대문자 코드 + CHECK (예: `withdraw_reason_type`, `benefit_type`, `change_type`, `action_type`) |
  | 기준표·표준 코드 참조 | `○○_code` | ○○ 코드 | FK 또는 외부 표준 코드 (예: `grade_code`, `role_code`, `bank_code`) |
  | 여부 | `is_○○` / `can_○○` | ○○ 여부 | Y/N |
  | 사용 여부(기준 데이터 켜고 끄기) | `is_active` | 사용 여부 | Y/N |
  성별·소셜 제공자·가입 경로처럼 값 자체가 속성인 컬럼은 자연스러운 이름(`gender`, `provider`, `join_channel`)을 쓴다.
  분류·상태·수단 컬럼의 값 목록은 **공통 코드**(코드 그룹 + 코드)에 코드 사전으로 모은다(2026-12-01). 컬럼 note 끝에 `공통 코드 {그룹}`을 적고, 값 검사는 CHECK가 그대로 맡는다.
- **시스템 컬럼**: **모든 테이블 맨 끝에 `created_by`·`updated_by`·`created_at`·`updated_at` 네 개** (사용자 확정, 예외 없음. 등록자·수정자도 모든 테이블에, 2026-12-01 사용자 요청 "빠지는 것 없이"). **등록자·수정자는 실제로 한 주체를 `varchar(30) NOT NULL`로** (사용자 결정 2026-12-01): 회원이면 회원 아이디, 브랜드 관리자는 `B:아이디`, 운영자는 `A:아이디`(접두사로 회원 아이디와 구분, 각 계정 테이블을 만들 때 규칙 확정), 비회원 주문은 `GUEST`, 배치·PG·택배사 웹훅 같은 자동 처리는 `SYSTEM`. 여러 주체를 담는 값이라 FK 없음, 수정자는 등록만 하고 고치지 않았으면 등록자와 같음(이력도). `npm run check`가 끝 네 컬럼과 NOT NULL을 검사. `created_at`·`updated_at` 모두 `datetime NOT NULL DEFAULT CURRENT_TIMESTAMP`이고 `updated_at`은 DDL에서 `ON UPDATE CURRENT_TIMESTAMP`(DBML로는 표현 불가). **수정일시도 NOT NULL** (사용자 결정 2026-12-01: 수정자가 NOT NULL이라 짝을 맞춤): 등록할 때는 등록일시와 같고 고칠 때마다 갱신. 논리명은 모든 테이블에서 `등록일시`/`수정일시`(`created_by`/`updated_by`는 `등록자`/`수정자`, `is_active`는 `사용 여부`)로 같게 하고, 테이블별 의미(예: 회원 가입일시, 탈퇴 신청일시)는 설명에 적는다.
- **변경 빈도 분리**: 로그인할 때마다 바뀌는 값처럼 자주 바뀌는 값은 1:1 테이블로 분리해서, 본 테이블의 `updated_at`이 의미 없이 바뀌지 않게 한다(예: `member_login`).
- **FK 컬럼에는 인덱스**를 둔다 (복합 UK의 선두 컬럼이면 겸용).
- **UNIQUE (MySQL 특성)**: 이메일은 대소문자 무시 콜레이션이라 일반 UNIQUE로 충분. 회원당 기본 배송지 1개는 함수 기반 `ux_member_address_default ((CASE WHEN is_default='Y' THEN member_id END))`. MySQL UNIQUE는 NULL 포함 행을 중복으로 보지 않는다.
- **CHECK + FK 주의 (DDL 작성 시)**: MySQL은 참조 동작(`ON DELETE CASCADE`/`SET NULL`)이 있는 FK 컬럼을 CHECK에서 쓸 수 없다. CHECK에 들어가는 FK는 참조 동작 없이 만든다.
- **다형 참조**: `target_type + target_id` 대신 대상별 nullable FK 컬럼 + CHECK.
- **테이블 순서** (사용자 요청 2026-11-25, dbml·ERD 페이지 표시 순서): 묶음 안에서 중심 테이블 → 1:1 확장(상세·로그인 상태 등) 바로 밑 → 1:N 자식은 참조 사슬 순(컬러 → 옵션) → 기준표·매핑은 뒤. 연관도 높은 테이블을 붙여 둔다. **예외: 주문 기본**은 영수증 금액이 쌓이는 줄기를 먼저 → 주문 → 주문 브랜드 → 주문 상세 → 주문 배송지(1:1 부가 정보는 뒤, 사용자 결정 2026-11-25). 영역 안 묶음도 핵심 묶음을 먼저(상품 기본 → 기준 데이터 → 실측). **예외: 브랜드 영역은 입점사 → 브랜드 기본 → 배송 정책** (사용자 요청 2026-12-02: 입점사가 브랜드의 상위라 위계 순서로).
- **컬럼 순서** (사용자 요청): 식별(PK) → 로그인(비밀번호 등) → 인적사항 → 연락처 → 선택 정보 → 인증·상태 → 시각(`created_at`, `updated_at`).
- **개인정보**: 비밀번호는 bcrypt 단방향 해시(`password_hash`, 솔트 포함, 복원 불가 → 재설정만). 이메일은 **평문**(법적 암호화 대상 아님, UNIQUE·대소문자 무시·아이디 찾기 때문, 관리자 화면 마스킹). 휴대폰 번호는 법적 의무는 아니지만 추가 보호로 `_enc`(AES-256, 실제 번호가 필요할 때 복호화) + 검색용 `_hash`. 검색·비교용 `_hash`는 **HMAC-SHA256(서버 비밀 키)**(번호처럼 경우의 수가 적은 값은 단순 SHA-256이면 전부 대입해 풀림). CI·토큰은 해시만. 물리명은 `_enc`/`_hash`로 저장 방식을 드러내고, **논리명은 용도 중심**으로 쓴다(사용자 요청: `회원 휴대폰 번호 검색값`, `회원 중복 가입 확인값(CI)`). 단 복호화할 수 있는 `_enc` 컬럼은 논리명 끝에 `(암호화)`를 붙여 검색값과 구분하고, 비밀번호 해시(bcrypt, 일방향 암호화)는 `(해시)`를 붙인다(사용자 요청 2026-11-25, 예: `주문자 휴대폰 번호(암호화)`, `비밀번호(해시)`). 비밀번호 해시는 `varchar(255)`(bcrypt 60자지만 argon2 등 교체 대비). 탈퇴는 soft delete + 마스킹(`withdrawn_{아이디}@deleted.local`, 이름(`member_name`) `탈퇴회원`, 닉네임 `deleted_{아이디}`, 비밀번호 해시·휴대폰·`ci_hash`·프로필 NULL). 아이디(PK)는 남겨서 재사용을 막는다.
- **탈퇴 회원 정보 관리** (사용자 확정): 탈퇴하면 개인정보는 바로 파기하고, 법이 보관을 요구하는 기록만 기간 동안 남긴다.
  - 법정 보관: 주문·결제·배송(계약·청약철회·대금결제·재화 공급) 5년, 소비자 불만·분쟁 3년, 표시·광고 6개월(전자상거래법), 로그인 기록 3개월(통신비밀보호법). 그래서 주문 테이블에는 주문 당시 이름·연락처·주소를 스냅샷으로 복사해 두고 5년 후 파기한다.
  - 탈퇴 시점 처리: `member_account` 행 유지 + 마스킹 / `member_login`·`member_body`·`member_address`·`member_refund_account`·`product_like`(찜, 상품 집계의 찜 수 캐시도 감소)·`product_restock_alert`(재입고 알림)·`search_log`(검색 기록)·`brand_like`(브랜드 찜, 브랜드의 찜 수 캐시도 감소)·`cart_item`·`member_session`·`member_token`·`member_password_history`·`member_style`·`member_terms_agreement`·`member_notification_setting`·`member_coupon`(주문 쿠폰 사용이 참조하는 쿠폰은 남김)·`member_point`(남은 포인트 소멸, 약관 명시) 행 삭제(포인트 내역은 주문 연결분이라 회원 행과 함께 남김) / `member_status_history`는 유지, `member_login_history`는 3개월 법정 기간까지 유지 후 배치 삭제 / `member_social_account`는 제공자 연동 해제 API 호출(리프레시 토큰 사용, 애플은 의무) 후 삭제 / `member_withdrawal` 행 생성(사유 통계 유지, 의견 1년 후 NULL, `ci_hash`는 약관상 30일 재가입 제한 확인용으로 옮겨 두고 30일 후 NULL).
  - 리뷰·게시글: 작성자를 탈퇴회원으로 표시하고 내용은 유지(약관에 명시). 상품 리뷰의 작성 당시 체형 스냅샷은 NULL, 리뷰 도움돼요 행은 삭제(도움돼요 수 캐시 감소).
  - 관리자가 마스킹을 풀어 개인정보를 보면 조회 기록을 남긴다(`admin_access_log`).
- **캐시 컬럼**: 찜·리뷰 수, 평점 등은 note에 `캐시`로 표시하고 원본과 같은 트랜잭션에서 갱신.
- **이력 테이블 패턴**: 상태·가격·재고 변경은 이력 테이블에 남기고, 처리 주체는 처리 주체 유형 `actor_type` + 등록자 `created_by`(자동 처리면 SYSTEM). 이력은 고치지 않아 수정자는 등록자와 같다. 처리일시는 `created_at`(별도 `changed_at` 없음, 효력 시점이 다르면 `applied_at`처럼 따로).
- **감사 컬럼은 `created_by`/`updated_by`만** 쓴다(사용자 확정: `changed_by` 같은 별도 이름 금지).

## 확정된 설계 (묶음별)

### 1. 회원 · 회원 기본 (`member_basic`)
- `member_account`: 구매 고객 계정만 (운영자 계정은 `admin_user`, 브랜드 관리자 계정은 브랜드 영역 `brand_user`). PK는 **회원 아이디**(가입 시 입력, 영문 소문자 시작·영문 소문자/숫자 4~20자, 변경·재사용 불가), 이메일은 별도 UNIQUE. **아이디·닉네임 규칙은 DB CHECK로도 검사** (사용자 요청 2026-12-03, 닉네임 중복 확인을 보다가 발견: 탈퇴 마스킹 `deleted_{아이디}`가 최대 28자인데 닉네임이 varchar(20)이라 13자 이상 아이디의 탈퇴가 실패, 고객이 deleted_로 시작하는 닉네임을 쓰면 탈퇴 마스킹과 UNIQUE 충돌): 아이디 `REGEXP_LIKE(member_id, '^[a-z][a-z0-9]{3,19}$', 'c')`(브랜드 관리자 아이디도 같은 방식, 밑줄 허용), 닉네임 varchar(30) + 탈퇴면 정확히 `deleted_{아이디}` / 아니면 2~12자 한글·영문·숫자·_ 이고 deleted_로 시작하지 않음. 닉네임·아이디·이메일 중복 확인은 PK·UNIQUE(대소문자 무시 콜레이션)로 조회, 저장 때 DB가 한 번 더 막음. **가입 시 휴대폰 본인인증 필수**: 이름·휴대폰·생년월일·성별·CI는 인증 결과로 채움(직접 입력 아님, NOT NULL, 만 14세 미만 가입 불가). 프로필 사진·소개글은 선택. **가입은 자체 가입(아이디·비밀번호)만, 소셜은 가입 후 연동** (사용자 결정 2026-12-01: 소셜을 연동 기능으로 두면 비밀번호도 있어야 함): 비밀번호(해시)는 탈퇴 전까지 필수(CHECK `status = 'WITHDRAWN' OR password_hash IS NOT NULL`, 탈퇴 시 NULL로 파기: NOT NULL로 두면 탈퇴 시 개인정보 파기 규칙과 충돌, 휴대폰·CI와 같은 방식), 처음에 W컨셉처럼 두었던 가입 수단 `join_method`(EMAIL/소셜 6종)는 뺌. 가입 경로(`join_channel` PC_WEB/MOBILE_WEB/APP_IOS/APP_ANDROID). 탈퇴 시 프로필 사진·소개글도 NULL. 탈퇴 상태·일시만 회원 테이블에 두고 사유·의견은 `member_withdrawal`로 분리(사용자 결정). 상태 ACTIVE/DORMANT/SUSPENDED/WITHDRAWN. 휴면은 `last_login_at` 11개월에 안내 → 1년 미접속 DORMANT(분리보관 없음). 닉네임 변경 후 30일 재변경 불가. **이메일 인증** (사용자 요청 2026-11-30 → **2026-12-20 가입할 때 인증으로 바꿈**, 사용자 결정): 처음에는 가입은 휴대폰 본인인증만으로 끝내고 이메일은 가입 뒤 링크(회원 인증 토큰 `EMAIL_VERIFY`)로 따로 인증하며 미인증이면 재설정은 휴대폰·광고 메일 안 보냄으로 했으나, 인증 안 된 이메일이 남의 주소를 먼저 차지하는 문제(이메일 UNIQUE)가 있어 **가입 화면에서 이메일로 받은 인증번호를 맞혀야 가입**되게 바꿈. 그래서 탈퇴 전 회원은 모두 `email_verified_at` 이메일 인증일시가 있고 미인증 회원 규칙은 없음. `EMAIL_VERIFY` 토큰 유형은 지금 쓰지 않음(정리할지 사용자 확인 대기). 이메일 변경 확인 때 갱신.
- `member_login` (1:1, 가입 시 함께 생성): 로그인할 때마다 바뀌는 값을 분리(사용자 결정). 마지막 로그인일시, 연속 실패 횟수, 잠금 해제일시(**5회 실패 잠금은 상태가 아니라 `locked_until`**, 시간이 지나면 자동 해제), 휴면 예정 안내일시(중복 발송 방지·30일 경과 확인, 재로그인 시 NULL). 휴면 배치는 `member_login.last_login_at` 인덱스 + `member_account.status` 조인. 비밀번호·상태·정지 기한은 `member_account`에 남김.
- `member_social_account` [소셜 로그인 계정] (이름 변경: member_social → 무엇인지 드러나게, 논리명 소셜 계정 연동 → 소셜 로그인 계정 2026-11-30 사용자 결정: 연동한 뒤 소셜 로그인의 열쇠, 소셜로 바로 가입은 2026-12-01에 뺌). 소셜 로그인은 (provider, provider_user_id)로 회원을 찾음, 소셜 이메일이 기존 회원과 같아도 자동으로 합치지 않음(기존 계정으로 로그인 후 연동). PK (member_id, provider)로 회원당 제공자별 1개. 연동 해제용 리프레시 토큰(`refresh_token_enc`, 암호화) 보관, 모든 회원이 비밀번호가 있어 연동은 언제든 해제 가능. 제공자 KAKAO/NAVER/FACEBOOK/INSTAGRAM/GOOGLE/APPLE (W컨셉 소셜 로그인 기준), 같은 소셜 계정은 한 회원에게만(UK provider, provider_user_id).
- `member_body` (1:1): 키·몸무게·평소 상의/하의 사이즈·신발 사이즈(mm) (W컨셉 사이즈 정보 기준, 발볼은 회원 정보로 받지 않고 신발 리뷰의 착용감 항목으로 상품 단계에서). 사이즈 추천과 "나와 비슷한 체형" 리뷰 필터. `is_review_public`은 리뷰 작성 시 체형 공개 체크박스 **기본값**이고, 리뷰 테이블(상품 단계)에 작성 당시 체형과 공개 여부를 복사해 저장한다.
- `member_address`: PK (member_id, address_no), 배송지 번호는 회원별 1부터 앱이 부여. 회원당 여러 개(**최대 20개**, 앱 검증), 기본 배송지 1개(함수 기반 unique), 배송 요청사항은 주문 시 기본값으로 복사.
- `member_refund_account` (1:1): 환불 계좌. 은행 코드(금융결제원 3자리)·계좌번호(`account_no_enc` AES-256, 법정 암호화 대상)·예금주·예금주 확인일시(`holder_verified_at`). 탈퇴 시 행 삭제.
- `member_withdrawal` (1:1): 탈퇴 정보. 탈퇴한 회원만 행이 생김. 탈퇴 사유 유형(`withdraw_reason_type`, 보기 중 선택·필수, LOW_USAGE/NO_PRODUCT/PRICE/DELIVERY/SERVICE/PRIVACY/REJOIN/ETC, 사유별 통계 인덱스)·탈퇴 시 직접 쓴 의견(`withdraw_free_text`, 자유 입력·선택, 개인정보가 섞일 수 있어 탈퇴 1년 후 NULL)·신청일시.
- W컨셉 고객 정보 중 나중 묶음으로 미룬 것: 사이즈 정보 추천 동의(약관), 새 기기 로그인 인증·알림·신뢰기기(보안), 등급·쿠폰·포인트·상품권(주문·혜택), 찜·장바구니·비회원 주문조회(상품·주문).

### 1-2. 회원 · 회원 등급 (`member_grading`, 2026-12-02 확정)
- W컨셉 등급 체계 벤치마킹(W FRIEND/BEST/VIP/SIGNATURE), 이름은 자체 **GREEN/BLUE/GOLD/BLACK** (사용자 결정). 기준: 최근 6개월 누적 회원등급점수 0 / 20만 / 60만 / 150만 점 이상, 구매 적립 0.5 / 1 / 1.5 / 2%. 회원등급점수 = 배송완료 금액 + 활동포인트, 매월 1일 재산정. 예외 승급(제휴 카드 결제 시 자동 승급 등) 있음.
- `member_grade`: 기준표. 코드와 화면 이름 분리(리브랜딩 대비)..
- `member_grade_benefit`: 등급별 혜택 목록(쿠폰/포인트/무료 교환/제휴/전담 고객센터/이벤트). 혜택이 자주 바뀌어 Y/N 컬럼 대신 행으로. 실제 쿠폰 지급은 혜택 단계에서 연결.
- `member_grade_history`: PK (member_id, history_no). 가입·월 산정·예외 승급·관리자 조정마다 1행(**변경 유형** `change_type` 코드 + **변경 사유** `reason` 자유 입력, 운영자 권한 이력의 `action_type` + `reason`과 같은 구조로 나란히 배치), 산정 당시 구매 금액 점수·활동포인트·합계와 산정 기간.
- `member_account.grade_code`: 현재 등급(신규 GREEN), 월 1회 갱신.
- 나중: 활동 미션(출석·하트·앱 푸시·리뷰 포인트, 하루 한도·적립 시점)은 포인트 단계, 결제 프로모션은 주문·결제 단계, 마케팅 수신동의 이벤트는 약관 묶음.

### 3. 회원 · 보안·상태 (`member_security`, 2026-11-30)
- 사용자 요청 2026-11-30 "보안·상태 먼저 해줘" (로그인 기록 3개월 법정 보관이 빠져 있던 것이 계기). 모두 PK (member_id, 번호), 회원 FK cascade(회원 행은 탈퇴해도 남음).
- `member_status_history` [회원 상태 이력]: 이전 상태·상태·정지 종료일시 스냅샷·처리 주체 유형 CUSTOMER/ADMIN/SYSTEM·변경 사유(운영자 처리면 필수)·`created_by`. 주문 상세 상태 이력과 같은 이력 패턴.
- `member_login_history` [로그인 기록]: 성공·실패 시도 1행, 로그인 번호 int(회원 로그인 상태 행 잠금 안에서 MAX+1). 로그인 수단(PASSWORD/소셜 6종/AUTO_LOGIN)·로그인 결과 유형(SUCCESS/WRONG_PASSWORD/LOCKED/DORMANT/SUSPENDED)·로그인 경로·접속 IP(varchar(45))·접속 환경(User-Agent). 3개월 후 배치 삭제(`created_at` 인덱스), 같은 IP 여러 계정 확인 인덱스. 없는 아이디 시도는 회원이 없어 남기지 않음.
- `member_session` [회원 세션]: 자동 로그인 기기 1대 = 1행. 리프레시 토큰 검색값(SHA-256, UK, 사용할 때마다 교체)·로그인 경로·기기 이름·접속 IP·마지막 사용일시·만료일시·폐기일시. 비밀번호 변경·이용 정지 시 전체 폐기, 다른 기기 로그아웃. 액세스 토큰은 DB에 두지 않음.
- `member_token` [회원 인증 토큰]: 일회용 링크 토큰. 토큰 유형 EMAIL_VERIFY/PASSWORD_RESET/EMAIL_CHANGE/DORMANT_RELEASE, 토큰 검색값(SHA-256, UK), 변경할 이메일(이메일 변경만, CHECK), 만료일시(30분/24시간)·사용일시.
- `member_password_history` [비밀번호 이력]: 바뀌기 전 비밀번호 해시, 최근 3개 재사용 금지, 그보다 오래된 행은 같은 트랜잭션에서 삭제.
- 토큰처럼 무작위 값은 SHA-256 해시로 충분(HMAC은 휴대폰 번호처럼 경우의 수가 적은 값). 나중: 새 기기 로그인 인증·알림·신뢰기기(회원 기본에서 미룬 것, 로그인 기록·세션 위에 붙임).

### 4. 회원 · 취향 (회원 기본 `member_basic`에 포함, 2026-11-30)
- 사용자 요청 2026-11-30: 회원가입 때 취향을 담기. 별도 묶음은 두지 않고 회원 기본에 합침(사용자 결정). 회원 컬럼 하나(단일 선택)와 비교해 **여러 개 고르기 → 매핑 테이블 유지**(사용자 결정). 회원 기본 안 순서는 배송지 다음 회원 선호 스타일, 기준표 스타일은 맨 뒤.
- `member_style` [회원 선호 스타일]: PK (member_id, style_code), 최대 3개(앱), 가입 때 선택 또는 건너뛰고 마이페이지에서 변경(지우고 다시 넣음). 맞춤 추천 피드 기본값. 탈퇴 시 삭제.
- `style` [스타일]: 기준표(스타일 코드·스타일 이름 UK·대표 이미지 주소·정렬·사용 여부·관리자 감사 컬럼). 나중에 상품 스타일 태그(추천)도 이 표를 참조. 관심 카테고리·관심 브랜드는 범위 밖(브랜드 찜·상품 찜으로 대신).

### 5. 브랜드 · 입점사 (`brand_seller`) + 브랜드 기본 (`brand_basic`)
- 구조: W컨셉(플랫폼) → 입점사 → 입점 브랜드 → 브랜드별 상품. 상품은 한 브랜드에, 브랜드는 한 입점사에 속한다.
- **입점사 A안** (사용자 결정 2026-12-02): 사업자(계약·정산 주체)를 브랜드와 분리해 **입점사 → 브랜드 여러 개**. 입점사가 사업자 정보(판매자 정보 고시)·계약·정산 계좌·브랜드 관리자 계정을 갖는다(한 회사가 여러 브랜드 운영, 세금계산서·정산은 사업자 단위). 브랜드 영역 진행 순서: ① 브랜드 기본 보강(입점사·브랜드 상태 이력·브랜드 찜) → ② 브랜드 관리자(계정·로그인 상태·접속 기록) → ③ 정산(수수료율·정산 계좌·정산·정산 상세). 묶음마다 컬럼 확인 후 반영.
- 정산 방향은 아래 5-3 (2026-12-02 사용자가 업계 일반값으로 초안 요청 후 확정).
- `brand`: PK **브랜드 아이디** `brand_id varchar(30)`(영문 소문자·숫자·하이픈, 변경·재사용 불가, 브랜드관 URL). 브랜드 한글명 `brand_name_ko`·브랜드 영문명 `brand_name_en`(UK, 대표 표기)·입점사 아이디 `seller_id`(FK)·브랜드 유형(DESIGNER/OWN/IMPORT)·로고·브랜드관 배너 이미지(선택, 2026-12-02)·소개·**상품 정보 고시 기본값** A/S 책임자 이름·A/S 전화번호·품질보증기준(상품 고시와 같은 물리명, 상품 등록 때 복사)·상태(ACTIVE/PAUSED/CLOSED ↔ `closed_at`)·**찜 수 캐시** `like_count`.
- **찜 수는 브랜드 컬럼에** (사용자 결정 2026-12-02: 브랜드 집계 1:1 표로 분리했다가 "너무 비효율적"이라 되돌림): 찜 수만 바꾸는 갱신은 `updated_at = updated_at`을 함께 지정해 수정일시를 그대로 두고 수정자도 바꾸지 않음(고객의 찜이 브랜드 정보 수정으로 기록되지 않게). 잠금 대기는 한 행 갱신이라 짧고 브랜드 찜은 상품 찜보다 드묾. 상품 집계(캐시 7개, 찜·리뷰마다 갱신, 브랜드 관리자가 자주 고치는 상품 행)는 분리 유지.
- `brand_status_history` [브랜드 상태 이력]: PK (brand_id, history_no), 이전 상태·상태·처리 주체 유형 BRAND/ADMIN/SYSTEM·변경 사유(운영자면 CHECK 필수)·`created_by`. 회원 상태 이력과 같은 패턴.
- `brand_like` [브랜드 찜] (논리명 브랜드 좋아요 → 브랜드 찜, 사용자 제안 2026-12-02: 같은 하트 동작이고, `like_count`가 상품 집계에서 `찜 수`라 같은 물리명 = 같은 논리명 규칙): PK (member_id, brand_id), 회원별 최근 순 인덱스, 브랜드 FK 인덱스(새 상품 소식 대상). 해제는 행 삭제 + 브랜드 찜 수 −1, 탈퇴 시 삭제, 퇴점 브랜드도 행 유지(상품 찜과 같은 방식).
- `seller` [입점사]: PK 입점사 아이디 `seller_id varchar(30)`. 입점사 이름(상호)·대표자 이름·사업자등록번호 `biz_reg_no char(10)`(UK, 공개 정보라 평문)·통신판매업 신고번호(면제면 NULL)·과세 유형 GENERAL/SIMPLE/EXEMPT(정산 세금계산서)·사업장 주소(`biz_zipcode`·`biz_address1`·`biz_address2`, 반품 주소와 별개)·고객센터 전화번호·이메일(판매자 정보 고시, 평문)·계약 시작일·상태 ACTIVE/SUSPENDED/TERMINATED ↔ `terminated_at`(CHECK 짝). 자체 브랜드는 플랫폼 운영사가 입점사. 거래 정지·해지면 소속 브랜드를 같은 트랜잭션에서 일시 중지·퇴점(브랜드 상태 이력에 SYSTEM). 정산 계좌는 정산 묶음, 담당자 연락처는 브랜드 관리자 계정.
- `seller_status_history` [입점사 상태 이력] (사용자 요청 2026-12-02): PK (seller_id, history_no), 브랜드 상태 이력과 같은 모양, 처리 주체 유형 ADMIN/SYSTEM(입점사 상태는 운영자만, 사유 CHECK 필수).

### 5-1. 브랜드 · 브랜드 관리자 (`brand_account`, 2026-12-02)
- 사용자 확인 2026-12-02. 입점사 직원 계정이라 **입점사에 속함**(A안), 회원 계정과 분리. 등록자·수정자에는 `B:아이디`. 묶음 순서는 입점사 → 브랜드 기본 → 브랜드 관리자 → 배송 정책.
- `brand_user` [브랜드 관리자]: PK 브랜드 관리자 아이디 `brand_user_id varchar(20)`(로그인 아이디, 변경·재사용 불가). 입점사 아이디(FK, 바꾸지 않음)·비밀번호(해시)·브랜드 관리자 이름·이메일(UK)·휴대폰 번호(암호화)·검색값(`brand_user_phone_enc`/`_hash`: 회원 `phone_enc`와 논리명이 달라 물리명도 다르게)·권한 유형 MASTER/STAFF(대표 관리자: 입점사의 모든 브랜드·계정 관리·정산 / 담당자: 담당 브랜드만, 대표 관리자는 운영자가 계약 때, 담당자는 대표 관리자가 만듦)·상태 ACTIVE/SUSPENDED/RETIRED ↔ `retired_at`(퇴사 때 비밀번호·휴대폰 NULL, 이름·이메일은 처리 이력 표시용으로 유지, 행은 지우지 않음)·비밀번호 변경일시(90일 안내, 운영 정책). 외부에서 고객 개인정보를 보는 개인정보처리시스템 접속이라 로그인 때 휴대폰 인증번호 2차 인증(앱). 입점사 계약 해지면 같은 트랜잭션에서 퇴사, 거래 정지는 로그인 유지(정산 조회·진행 중 주문 처리).
- `brand_user_login` [브랜드 관리자 로그인 상태] 1:1: 회원 로그인 상태와 같은 이유·같은 물리명(마지막 로그인일시·연속 실패 횟수·잠금 해제일시). 접속 기록 번호를 매길 때 이 행을 잠금.
- `brand_user_brand` [브랜드 관리자 담당 브랜드]: PK (brand_user_id, brand_id), 담당자만 행(대표 관리자는 전체라 없음, 앱). **입점사 아이디를 관리자 FK (brand_user_id, seller_id)·브랜드 FK (brand_id, seller_id) 양쪽에** 넣어 다른 입점사 브랜드를 지정할 수 없게 DB가 보장(FK 대상 `uk_brand_user_seller`·`uk_brand_seller`, 출고 상세의 브랜드와 같은 방식).
- `brand_user_access_log` [브랜드 관리자 접속 기록]: PK (brand_user_id, log_no int). 개인정보 안전성 확보조치 기준 접속기록(계정·접속일시·접속지·처리한 정보주체·수행 업무). 수행 업무 유형 `access_type` LOGIN/LOGIN_FAIL/VIEW/DOWNLOAD/UPDATE(물리명 `action_type`은 주문 취소 처리 이력의 처리 유형이라 다르게), 주문 번호(처리한 정보주체, FK)·수행 내용(다운로드는 사유 필수 CHECK)·접속 IP·접속 환경. 정보주체 5만 명 이상이라 2년 보관 후 배치 삭제, 월 1회 이상 점검. 회원 로그인 기록(통신비밀보호법 3개월)과 따로.

### 5-3. 브랜드 · 정산 (`brand_settle`, 2026-12-02)
- 사용자 결정: **구매 확정 기준**(W컨셉은 배송 완료 기준이라는 블로그 자료가 있으나 정산 뒤 반품이면 더 꼬임), 월 1회(매월 1일 배치가 지난달 확정분 집계 → 대표 관리자 확인·확정 → 지급 예정일 기본 다음 달 10일, 대규모유통업법 위수탁 40일 기한), 수수료 = 할인 전 상품 금액 × 수수료율(원 미만 버림) + 부가세 10%, 브랜드 부담 할인만 차감(플랫폼 쿠폰·포인트는 플랫폼 부담), 배송비·반품·교환 배송비는 브랜드 몫. 자체 브랜드의 플랫폼 운영사는 정산하지 않음(수수료율 0 행만). W컨셉 공개 자료: 월 1회, 수수료 국감 발언 26.9%(15%부터 협의).
- `settlement` [정산]: PK (seller_id, settle_ym char(6) 정산 월). 금액 합계(상품 금액·브랜드 부담 금액·수수료·수수료 부가세·배송비·조정 금액 → 정산 금액, 공식 CHECK, 주문과 같은 물리명 `product_amount`·`brand_burden_amount`·`shipping_fee` 재사용), 상태 CALCULATED/CONFIRMED/PAID/HELD ↔ 정산 확정일시 `settle_confirmed_at`(물리명 `confirmed_at`은 구매확정일시라 다르게)·지급일시 `payout_at`(`paid_at`은 주문 결제일시)·보류 사유, 지급 예정일, 지급 계좌 스냅샷(지급 완료면 CHECK 필수), 세금계산서 승인번호(수수료분). 정산 금액이 0 미만이면 지급 없이 다음 달 조정으로(앱).
- `settlement_item` [정산 상세]: PK (seller_id, settle_ym, settle_item_no int). 정산 상세 유형 SALE/REFUND/SHIPPING/CLAIM_FEE/ADJUST(판매 +/정산 후 환불 −/배송비/반품·교환 배송비/조정). 대상별 nullable FK + CHECK: 주문 상세 (order_no, item_no, brand_id)·주문 브랜드 (order_no, brand_id)·반품·교환 신청 (order_no, claim_no, brand_id)·결제 취소 행 `cancel_payment_no`, 브랜드는 (brand_id, seller_id) → `uk_brand_seller`라 대상이 이 입점사 브랜드인지 DB가 보장. 수량·수수료율(주문 상세에서 복사)·금액 컬럼(정산과 같음)·변경 사유(조정 필수). **중복 정산 방지** `ux_settlement_item_once`: 판매는 주문 상세마다, 배송비는 주문 브랜드마다 한 번(함수 기반 UNIQUE, CONCAT). 배송비는 주문 브랜드 상품이 모두 끝났을 때(환불한 배송비 제외), 반품·교환 배송비는 신청 완료 달.
- `seller_commission` [입점사 수수료율]: PK (seller_id, applied_from 적용 시작일), 수수료율 decimal(5,2) %, 변경 사유. 고치지 않고 행 추가. **`order_item.commission_rate` [수수료율]**: 주문일에 적용 중인 수수료율을 복사해 고정(규칙은 기준표, 결과는 주문).
- `seller_settle_account` [입점사 정산 계좌] 1:1: 은행 코드·정산 계좌번호(암호화)·정산 계좌 예금주·예금주 확인일시(회원 환불 계좌와 뜻이 달라 `settle_` 접두사 물리명), 확인 전이면 보류.
- 나중: 정산 상태 이력, 세금계산서 표, 브랜드·카테고리별 수수료율.

### 5-2. 브랜드 · 배송 정책 (`brand_shipping`)
- 사용자 결정 2026-11-25: **브랜드당 정책 1개**(brand 1:1), 제주·도서산간 판단은 **플랫폼 공통 우편번호 표**. 반품·교환 배송비는 2026-11-27 반품·교환 묶음과 함께 추가.
- `brand_shipping_policy` [브랜드 배송 정책]: PK `brand_id`. 기본 배송비 `base_shipping_fee`(0이면 항상 무료), 무료 배송 기준 금액 `free_shipping_min_amount`(NULL이면 기준 없음), 제주 추가 배송비 `jeju_extra_fee`, 도서산간 추가 배송비 `remote_extra_fee`, 반품 배송비 `return_shipping_fee`(편도, 고객 귀책), 교환 배송비 `exchange_shipping_fee`(왕복, 고객 귀책), 반품 주소 `return_zipcode`·`return_address1`·`return_address2`(브랜드 물류센터). 계산: 기본(브랜드 상품 합계가 기준 이상이면 0) + 지역 추가(**무료 배송이어도 부과**, 업계 관행).
- `shipping_extra_zipcode` [추가 배송비 지역 우편번호]: PK `zipcode`(배송지 우편번호와 같은 물리명·논리명), 지역 유형 JEJU/REMOTE, 지역 이름. 운영자 관리 기준표, 목록에 없으면 추가비 없음.
- **규칙은 브랜드, 결과는 주문**: 주문 때 계산한 배송비는 `order_brand.shipping_fee`(지역 추가 포함, 고정)와 그중 지역분 `extra_shipping_fee`, `orders.shipping_fee`는 그 합계 캐시. 정책이 바뀌어도 과거 주문은 그대로(상품 판매가 ↔ 주문 상세 판매가 스냅샷과 같은 원리).
- **출고 시점 컬럼은 두지 않음** (사용자 결정 2026-12-02: 기본 출고 소요일·당일 출고 마감 시각을 검토했다가 복잡해지기만 한다고 뺌). 출고 안내는 상품 상세 본문 글, 예약 상품은 출고의 발송 예정일.

### 6-1. 상품 · 기준 데이터 (`product_master`)
- 표시 순서: 만든 순서는 기준 데이터가 먼저지만 dbml·ERD 페이지에서는 **상품 기본 → 기준 데이터 → 실측** 순(사용자 결정 2026-11-25: 핵심인 상품을 먼저 보이게).
- **여성/남성 구분은 A안** (사용자 결정, 2026-11-24): 카테고리 트리는 하나, 성별은 상품 컬럼(`product.gender`, 6-2에서 추가). 남녀공용 상품이 양쪽 메뉴에 나옴.
- `product_category`: PK 카테고리 코드 `category_code varchar(30)`(앱이 정함, 변경 불가), 상위 코드 자기 참조, 단계 1~3(상위에서 계산되는 값을 조회용으로 저장, 카테고리 이동 시 하위까지 갱신), 정렬 순서. **품목 유형** `item_type`(CLOTHING/SHOES/BAG/ACC, 실측 결정)과 **고시 유형 기본값** `default_notice_type`(CLOTHING/SHOES/BAG/FASHION_ACC/JEWELRY_WATCH)을 따로 둠. 고시 유형은 카테고리에 기본값만 두고(상품 등록 시 고시 폼 자동 선택) 실제 유형은 상품 고시(6-4)에 저장(사용자 결정 A안, 2026-11-24: 액세서리 중 귀금속처럼 카테고리로 안 갈리는 상품 대응). UK (parent_code, name).
- `product_std_color`: 필터용 표준 색상(코드·이름·`hex_code`). 브랜드 색 이름은 6-2 `product_color`가 이 표를 참조(브랜드가 붙인 컬러명은 표준 `color_name`과 다른 물리명, 예: `brand_color_name` 브랜드 색상 이름).
- `product_std_material`: 표준 소재(코드·이름 UK·정렬·사용 여부). **소재 B안** (사용자 결정, 2026-11-24): 소재를 데이터로 구조화해 필터·혼용률 표에 쓰고, 상품별 부위·비율은 6-2 `product_material`. 법정 고시 소재 문구는 6-4에 브랜드 문구 그대로 저장(`product_material`로 초안 생성).
- `product_std_care` [표준 세탁 기호] (사용자 요청 2026-12-01, 소재 B안과 같은 구조): 세탁 기호 기준표. **ISO 3758:2023 기호 41개**(GINETEX 기호 목록으로 확인, 2026-12-01 보정: 물세탁 13·표백 3·건조기 3·자연 건조 8·다림질 5·드라이클리닝 5·웨트클리닝 4, 코드 목록은 dbml note). 세탁 분류 유형 `care_group_type` WASH/BLEACH/TUMBLE_DRY/NATURAL_DRY/IRON/DRYCLEAN/WETCLEAN: 라벨에 건조기 금지 + 그늘 뉘어 말리기, 드라이클리닝 + 웨트클리닝을 함께 달 수 있어 처음 5분류에서 7분류로 나눔(분류당 1개 규칙 유지). 이름 UK·아이콘 주소(ISO 기호 그림은 GINETEX 상표, 실서비스는 사용 허락 확인)·정렬·사용 여부·관리자 감사 컬럼. 복합 FK 대상 `uk_product_std_care_group (care_code, care_group_type)`. 국내 표준은 KS K 0021(ISO 3758 변형, 원문 유료라 미대조), 가정용 섬유제품 안전기준은 KS K 0021에 따라 한글 또는 기호 표시를 허용.

### 6-2. 상품 · 상품 기본 (`product_basic`)
- 구조: 상품 1행 + 컬러 N + 옵션(컬러 × 사이즈) N. 예: 울 코트(상품 1000123) → 컬러 2(블랙·크림 베이지) × 사이즈 3 = 옵션 6행, 재고는 옵션마다.
- `product`: PK **상품 코드** `product_code varchar(20)`(숫자만, 앱 발급 채번, 브랜드 접두사 없음, 변경 불가, 상품 URL). 브랜드 1개 + **말단(3단계) 카테고리 1개**(앱 검증, 여러 카테고리 노출은 범위 밖). 품목 유형은 카테고리에서 따라오고(복사 안 함), 고시 유형은 6-4 상품 고시. 성별 `gender` WOMEN/MEN/UNISEX(A안), 브랜드 품번 `style_no`(선택, 브랜드 안 UK), 정가·판매가(CHECK 판매가 ≤ 정가, 할인율은 계산값), 단독 여부, **목록 이미지** `list_image_url`(선택, 사용자 결정 2026-11-24: 목록과 상세 갤러리 이미지를 다르게 쓰는 브랜드용, NULL이면 갤러리 대표 MAIN. 목록 조회를 조인 없이), 상태 ACTIVE/PAUSED/ENDED ↔ `ended_at`(품절은 상태가 아니라 옵션 재고), **판매 시작일시** `sale_started_at`(NOT NULL, 등록일시와 별개: 검수 후 공개·예약 오픈 대응, 노출 조건 `inspect_status = 'APPROVED' AND status = 'ACTIVE' AND sale_started_at <= NOW()`, 신상품 정렬 기준, 사용자 결정 2026-11-24: 출시일시에서 변경), 캐시(찜 수·리뷰 수·평균 별점)는 2026-11-30 **상품 집계** `product_stat`(1:1)로 분리. `created_by`/`updated_by`는 FK 없이(브랜드 관리자·운영자 테이블 생기면 연결).
- `product_detail` (1:1): 상세 본문 `detail_html mediumtext`(NOT NULL)에 브랜드가 만든 **긴 상세 이미지(`<img>`)와 글**을 함께 담는다(사용자 결정 2026-11-24: 상세 이미지를 행으로 나누지 않음, 이미지는 썸네일·갤러리 `product_image`와 상세 HTML 두 곳뿐). 목록 조회에서 큰 본문을 분리.
- `product_color`: PK (product_code, color_no). 브랜드 색상 이름 `brand_color_name`(예: 크림 베이지) + 표준 색상 코드(필터). 정렬 맨 앞이 대표 컬러.
- `product_option`: PK (product_code, option_no). **SKU라는 용어 대신 옵션**(사용자 요청). 컬러 번호(복합 FK → product_color) + 사이즈 번호(복합 FK → 6-3 `product_size`, 사용자 결정 2026-11-25: 실측이 사이즈마다 있어 사이즈를 분리), 추가 금액, 재고는 옵션 재고(1:1, 재고 묶음)로 분리, 상태 ACTIVE/PAUSED. UK (product_code, color_no, size_no).
- `product_image` [상품 갤러리 이미지]: PK (product_code, image_no). 상세페이지 최상단 갤러리(썸네일 포함). 컬러 번호 선택(NULL이면 공통, 복합 FK), 유형 MAIN/SUB, URL, 정렬.
- `product_material`: PK (product_code, part_type, material_code). 소재는 **상품 단위**(컬러별 아님). 부위 OUTER/LINING/FILLING/UPPER/SOLE, 혼용률 `ratio decimal(5,2)`(신발·가방은 NULL 가능, 부위별 합계 100%는 앱 검증). 법정 고시 소재 문구는 6-4에 브랜드 문구 그대로.
- `product_care` [상품 세탁 방법] (2026-12-01): PK (product_code, care_group_type) = **분류마다 기호 1개를 DB가 보장** (사용자 결정 2026-12-01), 표준 세탁 기호 복합 FK (care_code, care_group_type)로 기호와 분류가 어긋나지 않게(출고 상세의 브랜드 아이디와 같은 방식). 상품 단위, 정렬 컬럼 없음(분류 순서로 표시). 상세페이지 아이콘·세탁 필터용, 법정 고시 문구는 6-4 취급 시 주의사항에 브랜드 문구 그대로(이 표로 초안).
- 복합 FK(옵션·이미지 → 컬러)는 ERD에서 `color_no` 선으로 그린다(`lib.load`가 마지막 컬럼을 대표로). 편집 모드에서 복합 FK 삭제는 채팅으로.

- **상품 검수** (사용자 확인 2026-12-02): `product.inspect_status` [검수 상태] PENDING/APPROVED/REJECTED(판매 상태와 별개, 승인 전에는 노출 안 됨) ↔ `inspect_approved_at` [검수 승인일시](CHECK 짝), 운영자 검수 대기 목록 `ix_product_inspect`. **처음 등록할 때만 검수**, 승인 뒤 수정은 바로 반영(운영자 사후 점검, 수정마다 재검수하면 브랜드 운영이 느려짐). `product_inspect_history` [상품 검수 이력]: PK (product_code, history_no), 처리 유형 `action_type` REQUEST/APPROVE/REJECT(공통 코드 INSPECT_ACTION_TYPE, 주문 취소 처리 이력과 같은 물리명·논리명 처리 유형), 처리 주체 유형 BRAND/ADMIN(요청 = 브랜드 CHECK), 변경 사유(반려 필수). 반품 상품 검수(실물 재판매 판정)와는 다른 기능이고, 반품 쪽은 반품·교환 신청 상세의 재입고 수량만(등급은 두지 않음).

### 6-3. 상품 · 실측 (`product_measure`)
- `product_size`는 처음에 이 묶음(당시 이름 사이즈·실측 `product_sizing`)에서 만들었지만 **상품 기본 묶음 소속** (사용자 결정 2026-11-25: 옵션 = 컬러 × 사이즈라 상품의 뼈대). 묶음 이름도 **실측** `product_measure`로 변경(사용자 결정 2026-11-25). 실측 묶음은 실측 항목 기준표·카테고리 실측 항목·상품 실측 3개.
- 상세페이지 사이즈 정보 표 = 상품 사이즈(행) × 실측 항목(열). 단위는 모두 cm(신발 사이즈 mm는 사이즈 이름).
- `product_measure_item` [실측 항목]: 기준표(PK 코드 TOTAL_LENGTH/SHOULDER/CHEST/…/BAG_WIDTH 등, 이름 UK, 품목 유형, 측정 방법 안내, 정렬·사용 여부, 관리자 감사 컬럼).
- `product_category_measure_item` [카테고리 실측 항목]: PK (category_code, measure_item_code) + 정렬(표 열 순서). 어느 단계 카테고리에든 지정, 상품의 말단 카테고리에서 위로 올라가 가장 가까운 매핑을 씀(앱).
- `product_size` [상품 사이즈]: PK (product_code, size_no). `size_label`(S/M/230/FREE, 상품 안 UK)·정렬(S→M→L). **모델 정보(키·착용 사이즈)는 두지 않음** (사용자 결정 2026-11-25: 모델이 여러 명일 수 있고, 보통 상세 이미지 맨 아래에 함께 표기 → 상세 본문 HTML).
- `product_size_measure` [상품 실측]: PK (product_code, size_no, measure_item_code), `measure_value decimal(5,1)` cm. 카테고리 항목만(앱 검증). 컬러와 상관없이 사이즈마다.
- 범위 밖: 국가별 사이즈 환산표(상세 HTML), "정사이즈/작게 나옴"(리뷰 집계, 커뮤니티 단계).

### 6-4. 상품 · 정보 고시 (`product_notice`)
- 전자상거래법 상품정보제공 고시. **A안: 한 테이블** (사용자 결정 2026-11-25). 고시 유형 5개(의류/구두·신발/가방/패션잡화/귀금속·시계)의 항목 절반 이상이 공통이라 공통 항목은 NOT NULL 컬럼, 유형별 항목(종류·색상·중량·제조연월·주요 사양·보증서)은 NULL 가능 컬럼 + 유형별 CHECK로 필수 강제(B안 항목 기준표 + 값 행은 DB가 누락을 못 잡아 제외). 화면 라벨 차이(신발 "제품 주소재" 등)는 앱.
- `product_notice`: PK `product_code`. `notice_type`(카테고리 `default_notice_type`에서 시작, 예외 상품은 변경), 종류 `item_kind`(가방·잡화 필수), 소재 `material_text`(브랜드 문구 그대로, 초안은 `product_material`), 색상 `color_text`(의류·신발·가방 필수), 치수 `size_text`, 중량 `weight_text`, 제조자 이름·수입자 이름(수입품만), 제조국 `made_in`, 취급 시 주의사항 `care_text`(의류는 세탁 방법), 제조연월 `manufactured_ym`(의류 필수, 문구), 주요 사양 `spec_text`·보증서 제공 여부 `is_warranty_card`(귀금속·시계 필수), 품질보증기준, A/S 책임자 이름·전화번호(사업장 번호라 평문). 감사 컬럼은 상품처럼 FK 없이.
- **고시 원문 대조 완료** (사용자 요청 2026-12-02): 공정거래위원회고시 제2022-15호(2022-08-03 일부개정, 2023-01-01 시행, 법령정보센터 연혁상 최신) 원문 PDF의 별표 (1) 의류 (2) 구두/신발 (3) 가방 (4) 패션잡화 (19) 귀금속/보석/시계류와 대조. 가방 표만 2022년본 PDF에서 글자가 추출되지 않아 2012 제정 원문(종류·소재·색상·크기)으로 확인. 항목·필수 CHECK는 맞음(패션잡화·귀금속에는 색상 항목 없음, 다섯 품목에 KC 인증 항목 없음). 세부 표기 규칙은 컬럼 note에 보정: 의류 소재 혼용률 %·기능성 성적서, 신발 운동화 겉감·안감 구분·해외 사이즈 국내 병행·굽높이는 여성화만, 귀금속 원산지·가공지, 제조연월 대체 표기(가장 빠른 날짜·범위·주문일 기준, 일반원칙 4), 품질보증기준 문구(일반원칙 5), 제공할 수 없는 항목은 사유를 문구로(일반원칙 3). **남은 결정**: 병행수입이면 제조자 대신 병행수입 여부로 대체 가능 → 제조자 문구에 적음(병행수입 여부 컬럼은 두지 않음, 사용자 결정 2026-12-02: 그 정도까지 다루지 않음). 나중: A/S·품질보증기준 브랜드 기본값(브랜드 정책 묶음에서 복사), 고시 변경 이력(표시·광고 기록 6개월 보관, 이력 묶음에서 검토).

### 6-5. 상품 · 재고 (`product_stock`, 2026-11-30)
- 사용자 결정 2026-11-30: **재고는 결제 요청 시 차감**(주문 생성·결제 대기 시점, 가상계좌 입금 대기 중 초과 판매 방지), **반품·교환 회수 상품은 브랜드 검수 후 재입고**, 이번 묶음은 재고 이력만(가격 이력·상품 품절 여부 캐시·재입고 알림은 나중).
- `product_option_stock` [옵션 재고] (사용자 요청 2026-11-30 "바꿔줘"): 옵션 1:1(PK 옵션과 같음, 옵션 생성 시 함께), 재고 수량을 옵션에서 분리. 이유: 변경 빈도 분리 규칙 + 잠금(차감 쓰기 잠금이 옵션 행에 걸리면 옵션을 FK로 참조하는 장바구니 담기·주문 상세 저장이 부모 행 읽기 잠금을 못 얻어 기다림). 이력 FK는 옵션 재고를 참조.
- 재고 수량 = **판매 가능 재고 하나**(실물 재고·할당 분리·창고는 브랜드 시스템 몫). CHECK (stock_qty >= 0). 차감은 조건부 UPDATE(`stock_qty >= 주문 수량`일 때만, 바뀐 행 0이면 품절로 주문 실패), 여러 옵션은 옵션 순서대로 차감(교착 방지). 장바구니는 차감하지 않음.
- 복원: 카드 결제 실패·가상계좌 입금 기한 초과(배치, 주문 취소와 함께)·결제 취소(부분 취소 포함, 결제 취소 상세의 취소 수량). 교환 승인 시 교환 옵션 차감.
- `product_stock_history` [상품 재고 이력]: PK (product_code, option_no, history_no), 이력 번호 int(옵션 재고 행이 같은 트랜잭션에서 잠겨 MAX+1 안전). 변경 유형 INBOUND/ADJUST/ORDER/ORDER_RESTORE/CLAIM_RESTOCK/EXCHANGE, 변경 수량(±, 유형별 부호 CHECK), 변경 후 재고 수량, 연결 대상(주문 상세 / 반품·교환 신청 상세 / 결제 취소 상세 복합 FK, NULL 가능 + CHECK, 참조 동작 없음), 처리 주체 유형·변경 사유(재고 조정 필수)·`created_by`. 주문 상세 상태 이력과 같은 이력 패턴.
- `delivery_claim_item.restock_qty` [재입고 수량]: 승인 수량 중 브랜드가 검수 후 다시 팔 수 있다고 판단한 수량(불량·오염 제외), CHECK ≤ 승인 수량.

### 6-6. 상품 · 고객 연결 (`product_customer`)
- 찜은 장바구니(옵션·수량, 주문으로 이어짐)와 달리 상품에 대한 고객 반응이라 **상품 영역** (사용자 확인 2026-11-25). 브랜드 찜은 브랜드 영역 `brand_like`(2026-12-02 반영).
- `product_like` [상품 찜]: PK (member_id, product_code), 상품 단위(컬러·사이즈 선택 전), 회원만. **찜 당시 판매가** `liked_price`(찜한 뒤 가격 인하 표시·알림). 찜 해제는 행 삭제, 같은 트랜잭션에서 `product_stat.like_count` ±1. 인덱스: 회원별 최근 찜 순 `(member_id, created_at)`, 상품별(FK·알림 대상). 판매 종료 상품도 행 유지(목록에 판매 종료 표시). 폴더·비회원 찜은 두지 않음.
- `product_restock_alert` [재입고 알림 신청] (사용자 확인 2026-12-02): PK (member_id, product_code, option_no), 알림 발송일시(NULL이면 대기). 품절 옵션에만 신청(앱), 재고가 0에서 다시 생기면 배치가 한 번 발송(다시 받으려면 재신청으로 발송일시를 비움), 정보성이라 광고 수신 동의와 무관, 발송 90일 뒤 삭제, 탈퇴 시 삭제. 옵션 FK 인덱스 (product_code, option_no, notified_at)로 대기 신청 조회.

### 6-7. 상품 · 검색 (`product_search`, 2026-12-03)
- 화면 시안 점검(사용자 요청 2026-12-03: 시안은 DB로 만들 수 있는 것만) 중 검색 결과의 연관 검색어를 뺐다가, 사용자가 B안(검색 기록으로 자동 집계 + 운영자 보정)을 골라 추가. 표가 2개라 새 영역 대신 상품 영역 묶음(나중에 추천을 만들면 검색·추천 영역으로 뺄 수 있음).
- `search_log` [검색 기록]: 검색 1번 = 1행, 회원·비회원 모두. PK (방문자 키 `visitor_key` char(36) = 브라우저 쿠키 UUID, 로그인해도 유지 / 검색 번호 방문자별 MAX+1, 겹치면 재시도). 회원 아이디(NULL이면 비회원, FK cascade)·검색어(정규화: 공백 정리·영문 소문자)·검색 결과 수(0이면 결과 없는 검색어)·검색 입력 유형 TYPED/RELATED/POPULAR(공통 코드 SEARCH_INPUT_TYPE)·검색 경로(공통 코드 CHANNEL). 등록자는 회원 아이디 또는 GUEST. 행동 기록이라 개인정보로 보고 90일 뒤 배치 삭제(등록일시 인덱스), 탈퇴 시 삭제, 접속 IP는 받지 않음.
- `search_related_keyword` [연관 검색어]: PK (검색어, 연관 검색어), CHECK 둘이 다름. 함께 검색 수 `co_search_count` = 최근 30일 같은 방문자가 검색어 다음 30분 안에 연관 검색어를 검색한 방문자 수(매일 새벽 배치가 다시 계산, 연관 검색어 클릭으로 이어진 검색은 세지 않음: 보여 준 순위를 스스로 굳히지 않게). 운영자 지정 여부 `is_pinned`(Y면 배치가 지우지 않고 맨 앞), 사용 여부 `is_active`(N이면 숨김, 행을 남겨 배치가 되살리지 않음). 노출: 운영자 지정 먼저, 함께 검색 수 5 이상 많은 순 최대 10개(기준은 앱 설정). 인기 검색어는 표 없이 검색 기록 집계.

### 7. 주문 (`order_cart`, `order_basic`)
- 근거: `docs/화면 캡처_주문.png`(장바구니·주문/결제 화면 항목 메모). 주문 + 파생 엔티티 장바구니만, 결제·배송·혜택은 별도 영역에서 FK 연결.
- **비회원 주문 받음** (사용자 결정 2026-11-25): `orders.member_id` NULL이면 비회원. `guest_password_hash`(bcrypt, 주문 번호 + 비밀번호로 조회), CHECK (member_id 또는 비밀번호 중 하나 필수)라 member_id FK는 참조 동작 없이. 비회원은 휴대폰 인증(`orderer_verified_at`). 비회원 개인정보 수집 동의는 약관 묶음.
- `cart_item` [장바구니 상품]: PK (member_id, product_code, option_no), 수량. 회원만 DB, 비회원은 브라우저 저장 후 로그인 시 합침. 가격·할인·배송비·브랜드별 합계·총계는 저장하지 않고 화면에서 현재가로 계산.
- `orders` [주문]: PK 주문 번호 `order_no varchar(20)`(앱 채번). 주문 1건 = 결제 1번. 주문 유형 NORMAL/GIFT(선물하기는 자리만, 흐름은 나중 묶음), 주문 경로, 주문자 스냅샷(이름·휴대폰 `_enc`/`_hash`·이메일), 상품 금액·할인 금액·배송비·결제 금액(CHECK 결제 = 상품 − 할인 + 배송비), 상태 PAYMENT_WAITING/PAID/CANCELLED(결제 단계만, 무통장 입금 대기 때문) ↔ `paid_at`/`cancelled_at`. 주문일시는 `created_at`.
- **동시 주문 대응** (사용자 요청 2026-11-30 "추가해줘"): 주문 번호는 결제 요청("결제하기") 때 주문 생성과 함께 발급, 주문일자 8자리 + 일련번호 6자리. 일련번호는 `order_no_counter` [주문 번호 채번](PK 채번 일자, 마지막 번호)에서 `INSERT ... ON DUPLICATE KEY UPDATE last_no = LAST_INSERT_ID(last_no + 1)` 한 문장으로 받고 주문 트랜잭션과 분리해 바로 커밋(MySQL에 시퀀스 없음, MAX+1은 동시 주문에서 겹침, 번호 건너뜀 허용). 시퀀스 검토(2026-12-01): MySQL 8.0에 CREATE SEQUENCE가 없어 채번 표 유지(사용자 결정), Oracle·MariaDB로 옮기면 주문일자 + 시퀀스 값(전체 일련번호)으로 바꿀 수 있음. 중복 제출(더블클릭·재전송)은 `orders.order_sheet_key` [주문서 키](주문서를 열 때 서버가 발급한 UUID, UNIQUE)로 막음. **결제창 이탈**: 가상계좌 발급 전인 결제 대기 주문은 주문 생성 30분 뒤 배치가 결제 실패·주문 취소·재고 복원(`ix_orders_status`). 재고 동시 차감은 재고 묶음, PG 결과 중복은 성공 결제 함수 기반 UNIQUE·PG 거래 번호 UNIQUE.
- `order_delivery` [주문 배송지] 1:1: 받는 분·연락처·주소·요청사항 스냅샷(`member_address`와 같은 물리명·논리명). "주문자와 동일"은 화면 기능. `order_delivery_history` [주문 배송지 변경 이력] (사용자 요청 2026-11-30, 회원 배송지에 넣은 변경 이력 컬럼을 주문 쪽 테이블로 옮김: 회원 배송지는 주문에 스냅샷으로 복사되어 바꿔도 지난 주문에 영향이 없고, 분쟁이 생기는 건 주문 후 배송지 변경): PK (order_no, history_no), 바뀌기 전 배송지 값(주문 배송지와 같은 물리명·논리명)·처리 주체 유형 CUSTOMER/BRAND/ADMIN·변경 사유(관리자 처리면 필수)·`created_by`. 변경은 송장 입력된 출고가 없을 때만, 지역 추가 배송비가 달라지면 막음(앱).
- `order_brand` [주문 브랜드]: PK (order_no, brand_id). **브랜드 영문명 스냅샷** `brand_name_en`(사용자 결정 2026-12-02: 브랜드가 이름을 바꾸거나 퇴점해도 지난 주문은 산 당시 이름, 주문 상세의 상품 이름 스냅샷과 같은 원리). 브랜드 정보가 아니라 **이 주문 안의 브랜드별 묶음**(주문 상세 ↔ 상품과 같은 관계). 브랜드별 상품 금액·배송비(브랜드 배송 정책으로 계산한 결과를 고정, 지역 추가분 `extra_shipping_fee` 따로), 주문의 배송비는 그 합계 캐시. 배송 영역의 출고·송장이 이 단위에 붙을 예정.
- `order_item` [주문 상세]: PK (order_no, item_no). (논리명은 주문 상품 → **주문 상세**로 변경, 사용자 결정 2026-11-25: 영수증의 상품 한 줄이라는 익숙한 이름. 물리명 `order_item` 유지) 주문 브랜드 복합 FK, 옵션 복합 FK + 스냅샷(상품 이름·브랜드 색상 이름·사이즈·정가·판매가·추가 금액), 수량, 할인 금액(쿠폰 배분, 부분 취소 환불 근거), 상태 ORDERED/PREPARING/SHIPPING/DELIVERED/CONFIRMED/CANCELLED/RETURNED(세부는 배송 영역에서 확정), 구매확정일시.
- **포인트는 쿠폰 할인과 따로** `point_amount`(주문·주문 상세, 사용자 확인 2026-11-25): 금액 내역(상품 − 쿠폰 − 포인트 + 배송비 = 결제 금액)은 주문 데이터. 주문 내역에 따로 표시, 부분 취소 시 쿠폰은 소멸·재발급 규칙·포인트는 포인트로 환원. 비회원은 0(CHECK). 결제 영역은 실제 낸 돈(`pay_amount`의 수단·PG·현금영수증)만, 포인트 잔액·내역은 혜택 영역.
- 회원 주문서 차이(사용자 정리): 주문자 정보 입력 없음(회원 정보에서 자동 복사, 스냅샷은 유지), 배송지는 `member_address` 목록 선택(결과는 똑같이 `order_delivery` 스냅샷), 포인트 사용, "결제 수단 다음에도 적용"은 결제 영역에서 회원 결제 설정(`member_payment_setting`, 나중)으로.
- 같은 물리명 `product_amount`/`discount_amount`/`point_amount`/`shipping_fee`는 주문·주문 브랜드·주문 상세에서 논리명이 같고, 범위(전체/브랜드/상품)는 설명에.
- **취소 신청** `order_cancel` (사용자 요청 2026-11-30 "1번은 만들어보자", 구매 수량 제한은 보류, 배송지 변경 기록은 같은 날 주문 배송지 변경 이력으로 추가): 결제 완료 후 출고 전 취소. `order_cancel_request` [주문 취소 신청] PK (order_no, cancel_request_no), 신청 1건 = 주문 브랜드 1개(복합 FK + `uk_order_cancel_request_brand`). 신청 주체 유형 CUSTOMER/BRAND/ADMIN, 취소 사유 유형(결제 취소과 같은 값, RETURN 제외)·취소 사유, 브랜드 승인 필요 여부(고객 신청이고 상품 준비중이 있으면 Y), 상태 REQUESTED/COMPLETED/REJECTED/WITHDRAWN ↔ 종료일시 `closed_at`(완료·거부·철회 중 하나로만 끝나 한 컬럼, 사용자 결정 2026-11-30), 거부 사유. 주문 접수 상품만이면 바로 취소 완료, 상품 준비중이 있으면 브랜드가 승인(→ 결제 취소 생성, 환불·재고 복원)하거나 거부(이미 출고 → 반품 안내). 처리 기한(1영업일) 넘으면 운영자 화면 표시, 자동 승인 없음. 신청 중 상품은 송장 입력 불가(앱). 주문 상세 상태는 추가하지 않음(반품·교환과 같은 원칙). `order_cancel_request_item` [주문 취소 신청 상세] PK (order_no, cancel_request_no, item_no)(주문 상세만으로 PK를 두지 않음, 사용자 결정 2026-12-01: 거부·철회 후 재신청·수량을 나눠 취소하면 같은 주문 상세가 여러 신청에 담김, 반품·교환 신청 상세·결제 취소 상세와 같은 모양), 브랜드 아이디를 신청 FK·주문 상세 FK 양쪽에, 수량(승인·거부는 신청 단위). `order_cancel_request_history` [주문 취소 처리 이력] (사용자 요청 2026-12-01: 분쟁 대비로 거부 시점·주체·사유를 명확히, 취소 후 진행도 기록. 처음에는 이력 없이 갔던 결정을 바꿈): PK (order_no, cancel_request_no, history_no), **처리 유형** `action_type` REQUEST/COMPLETE/REJECT/WITHDRAW/REFUND_COMPLETE/REFUND_FAIL/STOCK_RESTORE로 상태 변경과 사후 처리를 한 타임라인으로(사용자 결정), 이전 상태·상태·처리 주체 유형 CUSTOMER/BRAND/ADMIN/SYSTEM·변경 사유(거부·환불 실패 CHECK 필수, 신청의 거부 사유는 고객에게 보이는 문장)·취소 번호(환불·재고 행만 결제 취소 FK, CHECK라 참조 동작 없음)·`created_by`. 환불·재고의 원본은 결제 취소·상품 재고 이력, 이 표는 같은 트랜잭션에서 함께 기록. 결제 전 취소(결제 실패·이탈·입금 기한 초과)는 신청 없이 주문 상태만.
- 화면 항목 중 주문 밖: 함께 구매하면 좋을 상품(추천), 오늘 출발 예정 안내(브랜드 출고 기준), 본인인증(가입 시 완료).

### 결제 · 결제 기본 (`payment_basic`, 2026-11-26 시험 반영 → 2026-12-02 확정, 결제 원장 2026-12-01)
- **주문 1건 = 결제 수단 1개** (사용자 결정 2026-11-26): 카드 여러 장·카드 + 휴대폰 같은 복합 결제는 받지 않는다. 포인트는 주문의 `point_amount`로 처리. **예외: 교환 배송비** (사용자 결정 2026-11-27): 결제 유형 `payment_type` ORDER/CLAIM_FEE + `claim_no`(반품·교환 신청 FK, CHECK라 참조 동작 없음)로 같은 결제 표에 따로 결제하고, `ux_payment_success`는 주문 결제(ORDER)에만 적용.
- **결제 원장** (사용자 결정 2026-12-01: 주문별 SUM으로 결제 금액·남은 금액을 맞추고 승인·취소를 한 표에): 결제 표 1행 = 돈이 오간 거래 1건. 거래 유형 `tx_type` PAY/CANCEL(승인/취소), 거래 금액 `amount`는 승인 +·취소 −. 주문별 완료 행 SUM = 남은 결제 금액(주문 결제 금액 − 환불액), 완료된 주문 결제 승인 금액 = 주문의 결제 금액. 이전 구조(결제 + 결제 취소 내역 별도 표, PK (order_no, cancel_no))는 대체. 결제 취소 내역에 있던 금액·상태·PG 취소 거래 번호·취소일시는 원장 행으로, 취소에만 있는 항목도 원장 취소 행에 둔다. **결제 취소 정보 합침** (사용자 결정 2026-12-02 B안, 강사 의견 "취소 정보를 따로 두면 조인해서 보기 불편"): 처음에는 1:1 `payment_cancel` [결제 취소 정보]로 나눴다가 결제 표에 합침(86 → 85개). 취소에만 쓰는 컬럼은 승인 행에서 NULL이고 CHECK로 보장(취소 행이면 취소 사유 유형·환불 방법 필수, 승인 행이면 취소 신청 번호·취소 사유·환불 계좌 NULL). 같은 칸 재사용: `claim_no`는 배송비 결제의 대상 신청 / 반품 환불 취소 행의 반품 신청, `bank_code`는 승인 행 계좌이체 은행 / 취소 행 환불 은행. 카드·가상계좌 정보는 1:1 유지.
- **배송비 환불** (2026-11-27): 결제 취소 상세에 `shipping_refund_amount` [배송비 환불 금액](브랜드 전체 취소, 판매자 귀책 반품). 취소 금액 = (판매가 + 추가 금액) × 수량 − 할인 − 포인트 + 배송비 환불 − 배송비 차감 − 쿠폰 차감. 반품 환불이면 결제 취소 행의 `claim_no`(CHECK 취소 사유 유형 RETURN ↔ 신청 번호).
- **부분 취소 받음** (사용자 요청 2026-11-26 "만들어줘"): 부분 취소(A·B·C 중 A만, 수량 일부, 한 브랜드만)는 여러 번 생길 수 있고 회차마다 PG 취소 거래 번호·환불액(배송비 차감·포인트 환원 반영)이 달라 회차마다 원장 취소 행 1개. 반품 환불도 같은 방식.
- `payment` [결제]: PK (order_no, payment_no), 승인 시도·취소 요청마다 1행(실패 후 재시도, 주문별 MAX+1. 주문 1:1로 덮어쓰는 안은 사용자가 거절 2026-11-26: 실무 수준으로 실패 시도도 DB에 남김). 거래 유형·결제 유형(ORDER/CLAIM_FEE)·원결제 번호 `orig_payment_no`(취소 행만, 자기 참조 FK, CHECK). 완료된 주문 결제 승인은 주문당 1개(`ux_payment_success`, 취소 행·배송비 결제 제외). 결제 수단 `pay_method`, 간편결제 종류, PG사(취소 행은 원결제와 같게), PG 거래 번호(승인 결제 키 / 취소 PG 취소 거래 번호, UK with PG사), 거래 금액(CHECK 승인 > 0, 취소 ≤ 0, 0이면 포인트만 환원), 누적 취소 금액 캐시(승인 행만, 동시 취소 한도는 승인 행 잠금), **상태 WAITING/COMPLETED/FAILED**(대기/완료/실패, 승인·취소 공통. 2026-11-26의 PAID/PARTIAL_CANCELLED/CANCELLED는 원장으로 바꾸며 뺌: 부분 취소·취소는 취소 행과 누적 취소 금액으로 판단) ↔ `completed_at`(승인은 결제일시, 취소는 취소일시)/`failed_at`, 실패 사유 `fail_reason`(PG 승인·취소 실패 공통, 예전 `cancel_fail_reason` 통합), `created_by`(운영자 처리 취소). 수단별 정보는 **1:1 테이블로 분리** (사용자 요청 2026-11-26: 결제 테이블이 NULL 컬럼으로 지저분해서, 승인 행만): `payment_card` [결제 카드 정보](카드사 코드·카드 번호(마스킹)·할부 개월 수·카드 승인번호, 카드로 낸 간편결제 포함), `payment_vaccount` [결제 가상계좌 정보](은행 코드·가상계좌 번호·입금 기한, 입금 기한 배치 인덱스). PK는 결제와 같은 (order_no, payment_no), 모두 PG 응답으로 받는 값(카드 정보는 고객이 PG 결제창에서만 입력). 카드 결제면 카드 정보 행 필수는 앱 검증. **카드 승인번호 인덱스** `ix_payment_card_approval` (사용자 요청 2026-11-26): 고객이 주문 번호 없이 카드 명세서의 승인번호만으로 문의하는 경우와 카드사 분쟁(차지백) 대조용. 5년 보관이라 행이 많아 전체 검색을 피함. 승인번호는 카드사·날짜가 다르면 겹칠 수 있어 UNIQUE가 아닌 일반 인덱스(겹치면 카드사 코드·결제일시로 구분). 실시간 계좌이체는 은행 코드 하나뿐이라 결제의 `bank_code`에 남김(사용자 결정, 나중에 분리 요청 가능). 가상계좌는 입금 웹훅이 와야 승인 행 완료, 기한 초과는 배치로 실패 + 주문 취소.
- **결제 취소 행의 취소 정보** (2026-12-02까지는 1:1 결제 취소 정보 `payment_cancel`): 취소 사유 유형 6개(단순 변심/품절/배송 지연/반품/관리자 처리/기타)로 확정, 필요하면 나중에 추가(사용자 결정 2026-11-26), 취소 사유(고객이 왜 취소했나). 포인트 환원·배송비 환불·배송비 차감 금액은 결제 취소 상세에만(사용자 결정 2026-11-30). **환불 방법·환불 계좌** (사용자 결정 2026-11-30): `refund_method` [환불 방법] PG_CANCEL/ACCOUNT_TRANSFER(가상계좌, 결제한 달이 지난 휴대폰 결제, 비회원은 계좌 환불) + 환불 계좌 스냅샷(`bank_code`·`account_no_enc`·`account_holder`·`holder_verified_at`, 회원 환불 계좌와 같은 물리명·논리명, CHECK 계좌 환불이면 필수). 회원은 회원 환불 계좌에서 복사, 비회원은 취소할 때 입력, 5년 보관 후 파기. 출처는 `cancel_request_no`(주문 취소 신청) 또는 `claim_no`(반품) 중 정확히 하나(CHECK, 2026-11-30).
- `payment_cancel_item` [결제 취소 상세]: 결제 취소의 상세 줄(논리명은 주문 상세와 같은 이유로 결제 취소 상품 → 결제 취소 상세, 사용자 확인 2026-11-26). PK (order_no, payment_no, item_no) → 결제(취소 행) FK + 주문 상세 복합 FK. 취소 수량·상품 몫 취소 금액(양수, 합계 = 취소 행 거래 금액의 절댓값)·포인트 환원 금액·쿠폰 차감 금액(쿠폰 조건이 깨진 부분 취소, 2026-12-01)·**배송비 차감 금액**(사용자 결정 2026-11-26: 배송비는 브랜드별이라 상품 줄에 배분해 두고 주문 상세의 브랜드로 모아 브랜드별 차감액을 구함, 회차 합계는 상세에서 SUM). 주문 상세는 수량을 모두 취소하면 CANCELLED(앱). 다른 표가 취소 행을 가리킬 때는 `cancel_payment_no` [취소 결제 번호](현금영수증·상품 재고 이력·주문 취소 처리 이력·주문 쿠폰 사용).
- `payment_cash_receipt` [현금영수증] (사용자 요청 2026-11-26): 현금성 결제(실시간 계좌이체·가상계좌·간편결제 페이 머니) 공통이라 계좌이체 컬럼이 아니라 별도 테이블. PK (order_no, receipt_no), 결제 복합 FK + 취소 발급이면 결제 취소 행 복합 FK(`cancel_payment_no` 취소 결제 번호, CHECK에 쓰여 참조 동작 없음). 발급 유형 ISSUE/CANCEL(부분 취소마다 취소 발급 행), 용도 유형 INCOME_DEDUCTION/EXPENSE_PROOF, 발급 번호 유형 PHONE/BIZ_NO/CARD/SELF + 발급 번호 `id_no_enc`(AES-256, 자진발급이면 NULL). **번호를 입력하지 않으면 자진발급, 발급 번호는 탈퇴해도 5년 보관 후 파기** (사용자 결정 2026-11-26), 발급 금액 = 공급가액 + 부가세(CHECK), 상태 REQUESTED/ISSUED/FAILED ↔ `issued_at`, 발급 실패 사유 `receipt_fail_reason`, PG 현금영수증 키(UK), 국세청 승인번호, 조회 주소. 실시간 계좌이체 환불은 PG가 원래 계좌로(환불 계좌 불필요), 가상계좌만 환불 계좌 필요.
- 결제 FK는 모두 참조 동작 없음(5년 보관). PG사 기준표는 만들지 않고 코드만(사용자 결정 2026-11-26: 브랜드 정산 단계에서 수수료와 함께 검토). 나중: 카드 혜택(즉시 할인·무이자), 회원 결제 설정, 0원 결제 규칙, PG 웹훅 수신 기록, 에스크로.

### 배송 · 출고 기본 (`delivery_basic`, 2026-11-27)
- 근거: 카페24·가비아 클릭엔 관리자 화면 캡처(저장소 `image/`). 범위는 **출고 + 반품·교환**(사용자 결정 2026-11-27): 출고 전 취소는 결제 취소으로 처리해 배송 영역 밖, 반품·교환은 다음 묶음 `delivery_claim`.
- **분할 출고 허용, 합포장 없음** (사용자 결정): 출고 PK (order_no, shipment_no), 출고 번호는 주문별 1부터이고 브랜드는 PK가 아닌 주문 브랜드 복합 FK 컬럼 (사용자 요청 2026-11-27: 출고 상세 PK가 길어서 브랜드를 PK에서 뺌), 다른 주문을 한 상자로 묶지 않는다(주문마다 배송비를 따로 받아 합포장하면 환불·정산을 다시 맞춰야 함). **배송 보류 상태 없음** (사용자 결정: 멈출 때는 송장을 입력하지 않고 출고 준비로 둠, 사유는 주문 상세 상태 이력).
- `delivery_shipment` [출고]: 송장 1개 = 출고 1행. 상태 READY/INVOICED/SHIPPING/DELIVERED(출고 준비/송장 입력(배송 대기)/배송중/배송 완료) ↔ `invoiced_at`/`shipped_at`/`delivered_at`. 송장 입력은 브랜드 관리자, 배송중·완료는 추적 이벤트(집하·배송 완료). CHECK 출고 준비가 아니면 택배사·송장 번호 필수(그래서 택배사 FK 참조 동작 없음). 송장 번호는 UNIQUE가 아닌 조회 인덱스 (택배사, 송장 번호, 등록일시) (사용자 결정 2026-11-27: 택배사가 송장 번호를 재사용해 5년 보관 중 겹칠 수 있음, 진행 중 출고끼리 중복은 앱 검증, 웹훅은 가장 최근 출고에 연결). 출고 번호와 송장 번호를 분리한 이유: 송장은 출고 준비 뒤에 붙고 수정·재발행될 수 있음. 발송 예정일(예약 상품 안내). 감사 컬럼은 FK 없이.
- `delivery_shipment_item` [출고 상세]: PK (order_no, item_no, shipment_no) (사용자 요청: 주문 번호 → 주문 상세 번호 순서가 먼저 보이게, 주문 상세 FK 인덱스 겸용, 출고 FK는 별도 인덱스), 수량. **브랜드 아이디는 PK가 아닌 컬럼**으로 두고 출고 FK (주문 번호, 출고 번호, 브랜드)·주문 상세 FK (주문 번호, 주문 상세 번호, 브랜드)에 모두 넣어 출고 브랜드 = 주문 상세 브랜드를 DB가 보장 (사용자 결정 2026-11-27, FK 대상으로 `uk_delivery_shipment_brand`·`uk_order_item_brand` 추가). 주문 상세 1줄이 여러 출고에 나뉨, 출고 수량 합계 ≤ 주문 수량 - 취소 수량(앱).
- `delivery_tracking` [배송 추적 이력]: 배송 추적 이력 테이블 둠(사용자 결정). PK (order_no, shipment_no, tracking_no). 택배사 웹훅 이벤트 1행(집하/이동중/배송 출발/배송 완료/배송 실패), 처리 위치·택배사 메시지·이벤트 일시(수신 시각은 `created_at`). 중복 수신 방지 UK.
- `delivery_carrier` [택배사]: 기준표(코드·이름·송장 조회 주소 형식·정렬·사용 여부).
- 주문 상세 상태는 출고 결과의 요약(배송 대기는 출고에서만 구분). **자동 구매 확정: 배송 완료 7일 후** (사용자 결정).
- `order_item_history` [주문 상세 상태 이력] (사용자 요청: 되돌리기 대응, 주문 기본 묶음): PK (order_no, item_no, history_no), 이전 상태·상태·**처리 주체 유형** `actor_type` CUSTOMER/BRAND/ADMIN/SYSTEM·변경 사유(되돌리기·운영자 처리면 필수)·`created_by`.

### 배송 · 반품·교환 (`delivery_claim`, 2026-11-27)
- 근거: 클릭엔 관리자 반품관리·교환관리 화면(교환 신청/수거완료/재배송중/완료). 사용자 결정: **교환 배송비는 결제 유형을 추가해 따로 결제**, **교환은 같은 상품의 다른 옵션만**(다른 상품은 반품 후 재주문).
- 기본안(이번에 정함): 신청 1건 = 주문 브랜드 1개(회수지가 브랜드 물류센터), 교환 재배송은 출고 재사용(`delivery_shipment.claim_no`, NULL이면 일반 출고), 주문 상세 상태에 반품·교환 진행 상태를 추가하지 않음(진행은 신청 상태, 반품 승인 수량이 다 차면 RETURNED, 진행 중 신청이 있으면 자동 구매 확정 건너뜀, 교환은 재배송 배송 완료 7일 후).
- **반품·교환은 한 테이블** (사용자 확인 2026-11-27): 회수·신청 상세·이력·상태 흐름이 같고 교환만의 차이는 교환 옵션·재배송중뿐이라 신청 유형으로 구분. 교환 불가(품절) 시 반품 전환도 신청 유형만 바꿈(이력에 사유). 관리자 화면(반품관리/교환관리)은 `ix_delivery_claim_brand (brand_id, claim_type, status, created_at)`로 나눔.
- `delivery_claim` [반품·교환 신청]: PK (order_no, claim_no), 주문 브랜드 복합 FK + `uk_delivery_claim_brand`. 신청 유형 RETURN/EXCHANGE, 신청 사유 유형 8개, 귀책 유형 CUSTOMER/SELLER(사유에서 기본값, 브랜드가 검수 후 변경), 반품·교환 배송비 스냅샷, 배송비 결제 방식 REFUND_DEDUCT/PAYMENT/NONE, 상태 REQUESTED/COLLECTING/COLLECTED/RESHIPPING/COMPLETED/REJECTED/WITHDRAWN ↔ `approved_at`/`collected_at` + 종료일시 `closed_at`(완료·거부·철회를 한 컬럼으로, 사용자 결정 2026-11-30)(신청 = `created_at`, 재배송중은 출고 시각), 거부 사유.
- `delivery_claim_pickup` [반품·교환 회수 정보] 1:1: 회수 방법 PICKUP/SELF_SEND, 회수지 스냅샷(연락처 `_enc`), 회수 택배사·송장(UNIQUE 아닌 조회 인덱스).
- `delivery_claim_item` [반품·교환 신청 상세]: PK (order_no, claim_no, item_no), 브랜드 아이디를 신청 FK·주문 상세 FK 양쪽에(출고 상세와 같은 방식), 수량·**승인 수량**(검수 후, 일부 승인 가능, 환불·재배송 기준), 교환 옵션(`product_code` + `exchange_option_no` → 옵션 복합 FK, 같은 상품은 앱 검증).
- `delivery_claim_history` [반품·교환 처리 이력]: 주문 상세 상태 이력과 같은 구조(이전 상태·상태·처리 주체 유형·변경 사유·`created_by`).
- 나중: 반품 증빙 사진, 비회원 가상계좌 환불 계좌, 쿠폰 재발급(혜택 영역).

### 회원 · 약관·동의 (`member_terms`, 2026-11-30)
- 사용자 요청 2026-11-30 "약관도 넣자". 약관은 버전 행으로 쌓고(개정하면 새 버전, 시행 7일/불리하면 30일 전 공지), 동의는 고치지 않는 기록으로 쌓는다(언제 어느 버전에 동의·철회했는지 증명).
- `terms` [약관]: PK (terms_type, version). 약관 유형 8개(이용약관·개인정보 수집·만 14세·마케팅·사이즈 정보 추천 / 주문: 구매 조건·판매자 개인정보 제공·비회원 개인정보), 동의 시점 유형 JOIN/ORDER/GUEST_ORDER, 필수 여부, 약관 본문 mediumtext, 공지일시·시행일시. 필수 약관 개정은 시행 후 첫 로그인 때 재동의.
- `member_terms_agreement` [회원 약관 동의]: PK (member_id, agreement_no), 약관 복합 FK, 동의 여부 Y/N(철회), 접속 IP. 유형별 가장 최근 행이 현재 상태.
- `member_notification_setting` [회원 알림 설정] 1:1: 문자·이메일·앱 푸시 광고 수신, 야간(21~8시) 광고 푸시 별도 동의(정보통신망법, CHECK 푸시 동의 필요), 마케팅 수신 동의일시(2년 재확인 배치)·안내일시, 찜 알림(가격 인하·재입고, 정보성). 거래 알림은 동의와 무관.
- `order_terms_agreement` [주문 약관 동의] (주문 기본 묶음): PK (order_no, terms_type), 회원·비회원 공통이라 주문에 붙이고 5년 보관. 입점형이라 판매자(브랜드) 개인정보 제공 동의를 주문마다 받음.

### 혜택 · 쿠폰·포인트 (`benefit_coupon`, `benefit_point`, 2026-11-30)
- 사용자 요청 2026-11-30 "혜택 만들어주고". 쿠폰·포인트는 결제가 아니라 **주문 + 혜택 영역** (사용자와 확인 2026-11-30: 쿠폰은 상품 줄마다 배분해야 부분 취소·정산이 되고, 결제는 시도가 여러 번이며 0원 결제면 행이 없음. 예외는 카드사 즉시 할인 = 결제 영역 카드 혜택, 나중). 사용·차감은 결제 요청 때 재고 차감과 같은 트랜잭션, 결제 실패·이탈·입금 기한 초과에 복원.
- `coupon` [쿠폰]: PK coupon_code. 쿠폰 유형 PRODUCT/CART/SHIPPING, 브랜드 쿠폰이면 brand_id, 할인 방식 유형 RATE/AMOUNT + 할인 값·최대 할인 금액·최소 주문 금액, 비용 부담 유형 PLATFORM/BRAND/SHARED + 브랜드 부담 비율(정산), 발급 방식 유형 DOWNLOAD/AUTO/CODE/ADMIN + 자동 발급 유형 JOIN/BIRTHDAY/GRADE/REVIEW, 등급 쿠폰 grade_code, 쿠폰 번호(UK), 선착순 총 발급 수량 + 발급 수 캐시(조건부 UPDATE, 재고와 같은 방식), 회원당 발급 수, 발급 기간, 사용 가능 일수 또는 사용 종료일시(CHECK 하나), 상태 ACTIVE/PAUSED(종료 상태·종료일시는 두지 않고 조기 종료는 발급 종료일시를 당김, 사용자 결정 2026-11-30). 한 주문에 상품 쿠폰(줄마다 1) + 장바구니 1 + 배송비 1(앱).
- `coupon_target` [쿠폰 적용 대상]: 카테고리(하위 포함)/상품 nullable FK + CHECK 정확히 하나(다형 참조 규칙, 대상 유형 컬럼은 중복이라 없앰, 사용자 결정 2026-11-30), 제외 여부(제외 우선). 행 없으면 전체.
- `member_coupon` [회원 쿠폰]: PK (member_id, member_coupon_no), 탈퇴 시 주문에 쓴 적 있는 쿠폰은 남김(사용자 결정 2026-11-30 A안: 주문 쿠폰 사용 FK 유지), 만료일시(발급 때 고정), 상태 ACTIVE/USED/EXPIRED/REVOKED ↔ used_at/revoked_at(만료는 만료일시 자체라 짝 시각 없음).
- `order_coupon` [주문 쿠폰 사용]: PK (order_no, use_no), 회원 쿠폰 복합 FK, 할인 금액, 브랜드 부담 금액, 복원일시(행은 남김). 주문의 할인 금액은 그 합계 캐시. 전체 취소면 기한이 남았을 때 복원. **부분 취소 쿠폰 회수** (사용자 결정 2026-12-01, 이전 '부분 취소는 쿠폰 유지'를 바꿈): 취소 상품 몫 할인은 결제 취소 상세 취소 금액에서 이미 빠지고, 남은 금액이 장바구니·배송비 쿠폰의 최소 주문 금액 아래로 떨어지면 남은 상품 몫 할인을 그 회차 환불에서 차감(결제 취소 상세 `coupon_deduct_amount` [쿠폰 차감 금액]) + 회원 쿠폰은 기한이 남았으면 복원(할인도 쿠폰도 잃지 않게). 회수한 회차는 주문 쿠폰 사용의 `cancel_payment_no` [취소 결제 번호](결제 취소 행 복합 FK). 차감이 그 회차 환불액보다 크면 부분 취소를 받지 않고 전체 취소 안내(사용자 결정, 역청구 없음). 브랜드 정산은 회수한 할인의 브랜드 부담분을 되돌림.
- `order_item_coupon` [주문 상세 쿠폰 배분]: PK (order_no, item_no, use_no), 할인 금액·브랜드 부담 금액. 장바구니·배송비 쿠폰은 금액 비율로 나눔(끝수는 큰 줄). 주문 상세의 할인 금액은 그 합계 캐시.
- `member_point` [회원 포인트] 1:1 잔액(조건부 UPDATE), `member_point_history` [포인트 내역]: PK (member_id, history_no int), 변경 유형 8개(구매·리뷰·이벤트 적립/사용/사용 취소/적립 회수/소멸/운영자 조정), 변경 포인트 ±, 변경 후 포인트 잔액, 적립 행의 남은 포인트·만료일시(적립 후 1년, 만료 빠른 적립분부터 사용), 주문·주문 상세 FK(nullable + CHECK), 변경 사유·`created_by`.
- `order_item.earn_point` [적립 예정 포인트]: 주문 당시 등급 적립률로 계산해 고정, 구매 확정 때 지급(반품이면 회수).
- 나중: 카드사 즉시 할인·무이자(결제), 등급 혜택 ↔ 쿠폰 자동 발급 연결 세부, 쿠폰 사용 조건 중복 규칙 표, 0원 결제 규칙.

### 커뮤니티 · 리뷰 (`community_review`, 2026-11-30)
- 사용자 결정 2026-11-30: 커뮤니티 영역을 새로 만들고(리뷰·Q&A·스타일 게시글이 작성자·숨김·신고 규칙을 공유) 리뷰부터. 상품 집계 분리를 함께.
- `product_review` [상품 리뷰]: PK (order_no, item_no) = **주문 상세 1줄에 리뷰 1개**(구매자만·한 번만을 DB가 보장), 회원 주문만. 작성 회원, 상품 코드(주문 상세에서 복사, 상품별 목록 인덱스용), 별점 1~5, 리뷰 내용, 사이즈 평가 유형 SMALL/TRUE_TO_SIZE/LARGE(의류·신발), 발볼 평가 유형 NARROW/NORMAL/WIDE(신발, 회원 체형에서 미룬 발볼), 작성 당시 체형 스냅샷(회원 체형과 같은 물리명·논리명, 탈퇴 시 NULL)·체형 공개 여부, 포토 리뷰 여부·도움돼요 수(캐시), 상태 ACTIVE/HIDDEN/DELETED ↔ `hidden_at`/`deleted_at`, 숨김 사유(CHECK). 작성 기한 배송 완료 후 90일(앱).
- **리뷰 거르기** (사용자 질문 2026-12-03 "백을 건드려야 작동하나"): 실제 화면은 서버 조회로 거르고 표 변경은 없음. 포토 리뷰만 = `is_photo_review = 'Y'`(`ix_product_review_photo`), 나와 비슷한 체형 = 보는 회원의 회원 체형 기준 키·몸무게 ±3(앱 설정) + 체형 공개 리뷰만(`is_body_public = 'N'`이면 필터에서도 빠짐), 두 조건은 함께 걸 수 있음. 회원 체형이 없으면 버튼을 누를 때 체형 입력으로 안내(앱).
- `product_review_image` [리뷰 사진] 최대 5장, `product_review_reply` [리뷰 브랜드 답글] 1:1(브랜드 관리자 `created_by`/`updated_by`), `product_review_helpful` [리뷰 도움돼요] PK (order_no, item_no, member_id), 자기 리뷰 불가(앱).
- `product_stat` [상품 집계] (상품 기본 묶음, 상품 상세 다음): 상품 1:1, 찜 수·리뷰 수·**별점 합계**(± 연산으로 평균 재계산)·평균 별점·사이즈 평가 수(작아요/정사이즈/커요). 상품 행에서 캐시를 뺀 이유는 옵션 재고 분리와 같음(찜·리뷰 저장의 FK 부모 읽기 잠금, 상품 수정일시). 게시 상태 리뷰만 집계.
- 나중: 리뷰 포인트·쿠폰(혜택), 상품 Q&A, 신고·블라인드 사유, 리뷰 정렬용 인덱스(도움순·별점순).

### 공통 · 공통 코드 (`common_code`, 2026-12-01)
- 사용자 요청 2026-12-01: 데이터 표준화의 코드 사전(코드 유형 ID·코드 유형명·코드·코드명·정렬 순서·사용 여부)처럼 모든 코드를 담은 코드 테이블. 한 표로 두면 코드 그룹 이름이 행마다 반복돼 **코드 그룹 + 코드 두 표로 나눔**(사용자 결정). 새 영역 공통 `common_`.
- `common_code_group` [공통 코드 그룹]: PK 코드 그룹 코드 `group_code`(영문 대문자), 코드 그룹 이름 UK, 설명(쓰는 테이블·컬럼), 사용 여부, 관리자 감사 컬럼.
- `common_code` [공통 코드]: PK (group_code, code), 코드 이름(그룹 안 UK), 정렬 순서, 사용 여부(N이면 새로 고를 수 없고 저장된 데이터의 이름 표시는 계속), 관리자 감사 컬럼.
- **기존 컬럼은 varchar + CHECK 유지, FK 없음**: FK를 걸려면 모든 테이블에 코드 그룹 컬럼을 더해야 함. 코드를 추가하면 CHECK도 함께 고침. **코드 값은 지금 영문 코드 그대로**(PAID 등, 숫자 01·02로 바꾸지 않음). 은행은 금융결제원 3자리, 카드사는 PG 코드.
- **그룹 규칙**: 물리명이 같은 컬럼은 한 그룹(값 전체를 담고 테이블마다 CHECK로 좁힘, 예: 처리 주체 유형, 주문 취소 신청은 취소 사유 유형에서 RETURN 제외), 상태·변경 유형·발급 유형처럼 테이블마다 값이 다르면 테이블 이름을 붙임(`ORDER_STATUS`, `STOCK_CHANGE_TYPE`), 이력의 이전 상태·상태는 원래 테이블 상태 그룹, 가입·로그인·주문 경로는 값이 같아 `CHANNEL` 하나. 성별은 회원(F/M)과 상품(WOMEN/MEN/UNISEX)이 달라 둘. 제외: Y/N 여부, 기준표 FK 코드(카테고리·표준 색상·표준 소재·표준 세탁 기호·실측 항목·택배사·회원 등급·스타일).
- 코드 컬럼 note 끝에 `공통 코드 {그룹}` 표시(그룹 75개, 2026-12-03 검색 입력 유형 추가, 2026-12-02 입점사 상태·과세 유형·브랜드 관리자 권한 유형·상태·수행 업무 유형·정산 상태·정산 상세 유형·상품 검수 상태·상품 검수 처리 유형 추가, 가입 수단 그룹은 2026-12-01 자체 가입 전환으로 뺌). **그룹 목록은 `docs/common-code.json`** (그룹 코드·그룹 이름, note에 코드 이름이 없거나 순서를 바꿀 그룹만 `names`, 은행·카드사처럼 외부 표준이면 `external`). 코드 값은 컬럼 note의 값 목록에서 읽어 `npm run erd`가 json과 대조(어긋나면 멈춤).
- **ERD 페이지 코드 사전** (사용자 요청 2026-12-01: 그룹 목록을 테이블 설명에 넣었더니 지저분함 → 공통 영역 화면에서 빼서 따로): 상단 검색창 왼쪽 [코드 사전] 버튼 → `#codes` 화면. **책의 코드 사전 표와 같은 모양** (사용자 요청 2026-12-01: 그룹별 칩 모양이 헷갈림): 코드 1개 = 1줄, 열은 코드 그룹 코드 / 코드 그룹 이름 / 코드 / 코드 이름 / 정렬 순서 / 사용 여부(= 공통 코드 행 그대로). 같은 그룹의 코드 그룹 코드·이름 칸은 하나로 합침(rowspan, 사용자 요청 2026-12-01: 첫 줄만 굵으면 제목처럼 보여 헷갈림), 그룹 경계 선 + 그룹마다 배경을 번갈아, 이름 아래 코드 수. 거르기는 그룹 단위(맞는 코드 줄 강조). 쓰는 컬럼은 코드 그룹 이름에 마우스를 올리면 보임. 거르기 입력. 컬럼 명세 설명의 `공통 코드 X` 글은 `코드 · 그룹 이름` 링크로 바꿔 보여 주고 `#codes&c=그룹`으로 이동. 공통 영역에는 두 테이블의 ERD·명세만(테이블은 유지, 사용자 결정 2026-12-01: 코드 테이블이 요구 사항이고 관리자가 이름·순서·숨김을 배포 없이 바꿈). 이 json + note 값이 공통 코드 행 데이터의 원본(시트 탭·INSERT SQL은 사용자 확인 후).

### 나중에 재검토
- **운영 영역 (운영자 기본 `admin_basic`)**: 2026-11-24 사용자 요청으로 ERD에서 뺐다("아직 거기까지 다루고 싶지 않다"). 사용자가 다시 꺼내기 전에는 제안하지 않는다. 빼기 전 설계(`admin_user`·`admin_login`·`admin_role`·`admin_role_history`·`admin_access_log`, 개인정보 안전성 확보조치 기준 반영)는 커밋 `8692840`~`ad4d30d`에 있다. 등록자·수정자는 여러 주체(회원·브랜드 관리자·운영자·SYSTEM)를 담아 운영자 테이블을 만들어도 FK로 잇지 않는다(운영자 아이디는 `A:` 접두사).
- **Involved Party 패턴** (사람·회사를 상위 `party`로 묶고 고객·운영자·브랜드 관리자를 역할로): 사용자가 나중에 다시 검토하기로 함. 고객·운영자 계정은 보안상 분리 유지가 기본안이고, 적용한다면 브랜드(사업자·정산 주체) 쪽이 유력. 도입 시 자연키가 없어 ULID 같은 앱 생성 키가 필요(AUTO_INCREMENT 금지 규칙과 함께 검토).

## 저장소 메모

- 루트의 `2026-*.txt`, `conversation-*.txt`는 Claude Code 대화 기록 export다. 커밋하지 않는다.
- 커밋 메시지와 문서는 한국어로 작성한다.
- 수정된 내용은 자동으로 커밋하고 푸시한다.
