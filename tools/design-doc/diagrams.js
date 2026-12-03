// 설계서(build.js) Mermaid 흐름도·상태도 원본. 패션 브랜드 입점형 쇼핑몰
// 상태 값·흐름은 docs/erd.dbml의 컬럼 note와 CLAUDE.md 확정 설계를 따른다. 컬럼이 바뀌면 함께 고친다
module.exports = {
  // 전체 흐름: 회원 → 장바구니 → 주문 → 결제 → 출고 → 구매 확정 → 리뷰
  main: `flowchart TD
  M["회원 가입<br/>휴대폰 본인인증"] --> C["장바구니<br/>옵션 · 수량"]
  C --> O["결제하기<br/>주문 생성 · 재고 차감 · 쿠폰 · 포인트 사용"]
  O --> P["결제 승인<br/>카드 · 가상계좌 입금"]
  P --> S["브랜드 출고<br/>송장 입력 · 배송 추적"]
  S --> D["배송 완료"]
  D --> F["구매 확정<br/>7일 후 자동 · 포인트 지급"]
  F --> R["리뷰<br/>주문 상세 1줄에 1개"]
  P -.-> X["취소 신청<br/>출고 전"]
  D -.-> Y["반품 · 교환<br/>회수 · 검수"]`,

  memberStatus: `stateDiagram-v2
  direction LR
  [*] --> ACTIVE: 가입 (본인인증)
  ACTIVE --> DORMANT: 1년 미접속 배치 (11개월에 안내)
  DORMANT --> ACTIVE: 휴면 해제 인증
  ACTIVE --> SUSPENDED: 운영자 이용 정지
  SUSPENDED --> ACTIVE: 정지 기한 만료
  ACTIVE --> WITHDRAWN: 탈퇴
  DORMANT --> WITHDRAWN: 탈퇴
  WITHDRAWN --> [*]`,

  login: `flowchart TD
  A["로그인 시도<br/>아이디 · 비밀번호 또는 소셜"] --> B{"회원 있음?"}
  B -- 없음 --> N["기록하지 않음"]
  B -- 있음 --> C{"잠금 해제일시<br/>지났나?"}
  C -- 잠김 --> F1["LOCKED"]
  C -- 지남 --> E{"비밀번호<br/>bcrypt 일치?"}
  E -- 불일치 --> G["연속 실패 + 1<br/>5회면 잠금 해제일시 설정"] --> F4["WRONG_PASSWORD"]
  E -- 일치 --> D{"회원 상태"}
  D -- 휴면 --> F2["DORMANT<br/>휴면 해제 안내"]
  D -- 정지 --> F3["SUSPENDED"]
  D -- 정상 --> H["실패 횟수 초기화<br/>마지막 로그인일시 · 자동 로그인 세션"] --> OK["SUCCESS"]
  F1 & F2 & F3 & F4 & OK -.-> L[("로그인 기록<br/>3개월 보관")]`,

  withdraw: `flowchart LR
  W(["탈퇴"]) --> A["회원 행 유지 + 마스킹<br/>이메일 · 이름 · 닉네임 대체값<br/>비밀번호 · 휴대폰 · CI · 프로필 NULL"]
  W --> B["행 삭제<br/>로그인 상태 · 체형 · 배송지 · 환불 계좌<br/>상품 찜 · 브랜드 찜 · 재입고 알림 · 장바구니 · 검색 기록 · 세션 · 토큰 · 선호 스타일<br/>약관 동의 · 알림 설정 · 미사용 쿠폰 · 포인트"]
  W --> S["소셜 연동 해제 API 호출 후 삭제"]
  W --> T["탈퇴 정보 행 생성<br/>사유 통계 · 의견(1년 후 NULL)<br/>CI 검색값(30일 재가입 제한 후 NULL)"]
  W --> K["법정 보관 기록은 유지<br/>주문 · 결제 · 배송 스냅샷 5년<br/>로그인 기록 3개월 · 상태 이력"]
  W --> R["리뷰는 유지, 작성자 탈퇴회원 표시<br/>작성 당시 체형 NULL · 도움돼요 삭제"]`,

  product: `flowchart LR
  P["상품<br/>울 코트 1000123<br/>브랜드 · 말단 카테고리 · 성별 · 판매가"]
  P --> C1["컬러 1<br/>블랙"]
  P --> C2["컬러 2<br/>크림 베이지"]
  P --> Z["사이즈<br/>S · M · L"]
  C1 & C2 --> O["옵션 = 컬러 × 사이즈<br/>6행 · 추가 금액 · 판매 상태"]
  Z --> O
  O --> K["옵션 재고 (1:1)<br/>판매 가능 수량"]
  K --> H["상품 재고 이력<br/>입고 · 조정 · 주문 · 복원 · 재입고 · 교환"]
  Z --> MS["상품 실측<br/>사이즈 × 실측 항목 (cm)"]
  P --> E["1:1 확장<br/>상세 본문 · 정보 고시 · 상품 집계"]`,

  stock: `flowchart LR
  A["결제하기"] -->|"조건부 UPDATE<br/>재고 ≥ 주문 수량일 때만"| B["차감 ORDER"]
  B --> C{"결제 결과"}
  C -- 성공 --> D["유지"]
  C -- "실패 · 이탈 30분<br/>입금 기한 초과" --> E["복원 ORDER_RESTORE"]
  D --> F["결제 취소<br/>(부분 취소 포함)"] --> E
  D --> G["반품 회수 · 브랜드 검수"] --> H["재입고 수량만큼<br/>CLAIM_RESTOCK"]
  D --> I["교환 승인"] --> J["교환 옵션 차감<br/>EXCHANGE"]`,

  orderCreate: `sequenceDiagram
  autonumber
  participant U as 고객
  participant A as 쇼핑몰 서버
  participant N as 주문 번호 채번
  participant DB as 주문 트랜잭션
  participant PG as PG사
  U->>A: 주문서 열기
  A-->>U: 주문서 키(UUID) 발급
  U->>A: 결제하기 (주문서 키)
  A->>N: 오늘 일련번호 +1 (따로 바로 커밋)
  N-->>A: 20261202 000123
  A->>DB: 주문 · 주문 브랜드 · 주문 상세 · 배송지 저장
  Note over DB: 주문서 키 UNIQUE로 중복 제출 거부<br/>옵션 재고 차감 · 쿠폰 사용 · 포인트 차감
  A->>PG: 결제창 (주문 번호 · 결제 금액)
  PG-->>A: 승인 결과
  A->>DB: 결제 원장 승인 행 · 주문 결제 완료`,

  orderItemStatus: `stateDiagram-v2
  direction LR
  [*] --> ORDERED: 결제 완료
  ORDERED --> PREPARING: 브랜드 상품 준비
  PREPARING --> SHIPPING: 출고 집하
  SHIPPING --> DELIVERED: 배송 완료
  DELIVERED --> CONFIRMED: 구매 확정 (7일 후 자동)
  ORDERED --> CANCELLED: 취소 (바로)
  PREPARING --> CANCELLED: 취소 (브랜드 승인)
  DELIVERED --> RETURNED: 반품 승인 수량이 다 참
  CONFIRMED --> [*]`,

  cancel: `flowchart TD
  R(["고객 취소 신청<br/>주문 브랜드 1개 단위"]) --> Q{"상품 준비중이<br/>있나?"}
  Q -- 없음 --> C["바로 취소 완료"]
  Q -- 있음 --> B{"브랜드 처리"}
  B -- 승인 --> C
  B -- "거부 (이미 출고)" --> J["거부 사유 안내<br/>→ 반품으로"]
  C --> P["결제 원장 취소 행 (사유 · 환불 방법)<br/>결제 취소 상세 (주문 상세 × 수량)"]
  P --> S["재고 복원 · 포인트 환원<br/>쿠폰 복원 또는 회수"]
  P -.-> H[("취소 처리 이력<br/>신청 · 완료 · 거부 · 환불 완료/실패 · 재고 복원")]`,

  shipment: `stateDiagram-v2
  direction LR
  [*] --> READY: 출고 생성
  READY --> INVOICED: 송장 입력 (브랜드 관리자)
  INVOICED --> SHIPPING: 집하 이벤트 (택배사 웹훅)
  SHIPPING --> DELIVERED: 배송 완료 이벤트
  DELIVERED --> [*]`,

  claim: `stateDiagram-v2
  direction LR
  [*] --> REQUESTED: 반품 · 교환 신청
  REQUESTED --> COLLECTING: 브랜드 승인 · 회수 접수
  REQUESTED --> REJECTED: 거부
  REQUESTED --> WITHDRAWN: 고객 철회
  COLLECTING --> COLLECTED: 회수 완료 · 검수
  COLLECTED --> COMPLETED: 반품 환불 (결제 취소)
  COLLECTED --> RESHIPPING: 교환 재배송 출고
  RESHIPPING --> COMPLETED: 재배송 배송 완료
  COMPLETED --> [*]`,

  coupon: `flowchart LR
  A["쿠폰<br/>상품 · 장바구니 · 배송비<br/>플랫폼 · 브랜드 부담"] -->|"내려받기 · 자동 · 번호 · 지급<br/>선착순은 조건부 UPDATE"| B["회원 쿠폰<br/>만료일시 고정"]
  B -->|"결제하기"| C["주문 쿠폰 사용<br/>할인 금액 · 브랜드 부담 금액"]
  C --> D["주문 상세 쿠폰 배분<br/>금액 비율, 끝수는 큰 줄"]
  D --> E{"취소"}
  E -- 전체 취소 --> F["회원 쿠폰 복원<br/>(기한 남았으면)"]
  E -- "부분 취소로<br/>최소 주문 금액 미달" --> G["남은 상품 몫 할인을<br/>그 회차 환불에서 차감 + 쿠폰 복원"]`,

  point: `flowchart LR
  E1["구매 적립 +3,000<br/>남은 3,000 · 만료 2027-03"] --> U["사용 −4,000"]
  E2["리뷰 적립 +2,000<br/>남은 2,000 · 만료 2027-06"] --> U
  U --> R1["만료 빠른 적립분부터<br/>3,000 → 0, 2,000 → 1,000"]
  R1 --> B["회원 포인트 잔액<br/>조건부 UPDATE"]`,
};
